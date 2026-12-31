package vn.edu.competency;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class FrameworkQueries {

    record Criterion(String name, int points, int maxPoints, boolean needsReview) {} // needsReview: điểm bị hạ khi đổi khung
    record Area(String code, String name, String icon, String group, List<Criterion> criteria) {}
    record Level(String name, int minPoints) {}
    record Framework(String version, LocalDate publishedOn, List<Area> areas, List<Level> levels) {}
    record Task(long id, String criterion, String area, String description, int points, String status, LocalDate dueDate,
                String evidenceUrl, String reviewNote) {}
    /** Đánh giá từng tiêu chí; points null là chưa đánh giá, khác với 0 điểm. */
    record Grade(long criterionId, String area, String criterion, int maxPoints, Integer points, String scoredBy, Instant scoredAt) {}
    /** Việc đã được duyệt: ai duyệt, lúc nào. */
    record Done(String criterion, String description, String evidenceUrl, String reviewedBy, Instant reviewedAt) {}

    /** Dữ liệu của đúng một người, theo khung đang áp dụng. */
    record Overview(int score, String version, LocalDate publishedOn, List<Area> areas, List<Level> levels, List<Task> tasks,
                    List<Grade> grades, List<Done> done) {}
    record Version(long id, String label, LocalDate publishedOn) {}
    private record Row(String code, String areaName, String icon, String groupCode, String criterion, int points, int maxPoints, boolean needsReview) {}

    /** Mã khung đang áp dụng của một nhóm: bản ban hành mới nhất. Tham số là số nên ghép thẳng vào SQL được. */
    static String currentOf(long groupId) {
        return "(SELECT id FROM framework_version WHERE published_at IS NOT NULL AND group_id = " + groupId
                + " ORDER BY published_at DESC, id DESC LIMIT 1)";
    }

    private final JdbcClient db;

    FrameworkQueries(JdbcClient db) {
        this.db = db;
    }

    /** Khung đã ban hành mới nhất của một nhóm, kèm điểm của đúng người dùng được truyền vào (null: không kèm điểm). */
    Framework current(long groupId, Long userId) {
        return load(publishedVersions(groupId).getFirst(), userId);
    }

    long groupOf(long userId) {
        return db.sql("SELECT group_id FROM app_user WHERE id = ?").param(userId).query(Long.class).single();
    }

    /** Mới nhất đứng đầu. */
    List<Version> publishedVersions(long groupId) {
        return db.sql("""
                SELECT id, label, (published_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS published_on
                FROM framework_version
                WHERE published_at IS NOT NULL AND group_id = ? ORDER BY published_at DESC, id DESC""")
                .param(groupId)
                .query(Version.class)
                .list();
    }

    /** Theo khung của nhóm người đó đang đứng. */
    Overview overview(long userId) {
        var f = current(groupOf(userId), userId);
        int score = f.areas().stream().flatMap(a -> a.criteria().stream()).mapToInt(Criterion::points).sum();
        return new Overview(score, f.version(), f.publishedOn(), f.areas(), f.levels(), openTasks(userId), grades(userId), done(userId));
    }

    List<Grade> grades(long userId) {
        return db.sql("""
                SELECT c.id AS criterion_id, a.code AS area, c.name AS criterion, c.max_points, s.points,
                       u.full_name AS scored_by, s.scored_at
                FROM area a
                JOIN criterion c ON c.area_id = a.id
                LEFT JOIN score s ON s.criterion_id = c.id AND s.user_id = ?
                LEFT JOIN app_user u ON u.id = s.scored_by
                WHERE a.version_id = %s
                ORDER BY a.position, c.position""".formatted(currentOf(groupOf(userId))))
                .param(userId).query(Grade.class).list();
    }

    /** Cả việc theo các bản khung cũ; mới nhất đứng đầu. */
    private List<Done> done(long userId) {
        return db.sql("""
                SELECT c.name AS criterion, t.description, t.evidence_url, u.full_name AS reviewed_by, t.reviewed_at
                FROM task t
                JOIN criterion c ON c.id = t.criterion_id
                LEFT JOIN app_user u ON u.id = t.reviewed_by
                WHERE t.user_id = ? AND t.status = 'DONE'
                ORDER BY t.reviewed_at DESC NULLS LAST, t.id DESC LIMIT 50""")
                .param(userId).query(Done.class).list();
    }

    /** Một bản đã ban hành bất kỳ, không kèm điểm. */
    java.util.Optional<Framework> published(long versionId) {
        return db.sql("""
                SELECT id, label, (published_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS published_on
                FROM framework_version WHERE published_at IS NOT NULL AND id = ?""")
                .param(versionId).query(Version.class).optional().map(v -> load(v, null));
    }

    Framework load(Version version, Long userId) {

        var rows = db.sql("""
                SELECT a.code, a.name AS area_name, a.icon, a.group_code, c.name AS criterion,
                       coalesce(s.points, 0) AS points, c.max_points,
                       coalesce(s.needs_review, false) AS needs_review
                FROM area a
                JOIN criterion c ON c.area_id = a.id
                LEFT JOIN score s ON s.criterion_id = c.id AND s.user_id = :user
                WHERE a.version_id = :version
                ORDER BY a.position, c.position""")
                .param("user", userId == null ? -1 : userId)
                .param("version", version.id())
                .query(Row.class)
                .list();

        var areas = new LinkedHashMap<String, Area>();
        for (var r : rows) {
            areas.computeIfAbsent(r.code(), code -> new Area(code, r.areaName(), r.icon(), r.groupCode(), new ArrayList<>()))
                    .criteria().add(new Criterion(r.criterion(), r.points(), r.maxPoints(), r.needsReview()));
        }

        var levels = db.sql("SELECT name, min_points FROM score_level WHERE version_id = ? ORDER BY min_points")
                .param(version.id())
                .query(Level.class)
                .list();

        return new Framework(version.label(), version.publishedOn(), List.copyOf(areas.values()), levels);
    }

    /** Điểm được cộng không vượt phần còn thiếu của tiêu chí (mức tối đa có thể đã giảm ở bản khung mới). */
    List<Task> openTasks(long userId) {
        return db.sql("""
                SELECT t.id, c.name AS criterion, a.name AS area, t.description,
                       least(t.points, c.max_points - coalesce(s.points, 0)) AS points, t.status, t.due_date,
                       t.evidence_url, t.review_note
                FROM task t
                LEFT JOIN score s ON s.user_id = t.user_id AND s.criterion_id = t.criterion_id
                JOIN criterion c ON c.id = t.criterion_id
                JOIN area a ON a.id = c.area_id
                WHERE t.user_id = ? AND t.status <> 'DONE' AND a.version_id = %s
                ORDER BY (t.status = 'WAITING'), t.due_date NULLS LAST, t.id""".formatted(currentOf(groupOf(userId))))
                .param(userId)
                .query(Task.class)
                .list();
    }
}
