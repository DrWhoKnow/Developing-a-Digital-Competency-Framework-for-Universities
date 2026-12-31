package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Bản nháp của khung: tạo từ bản đang áp dụng, sửa, rồi ban hành thành bản mới. */
@Repository
class Drafts {

    record Item(Long originId, String name, int maxPoints) {} // originId trống: tiêu chí mới
    record DraftArea(String code, String name, String icon, String group, List<Item> criteria) {}
    record Draft(String version, int revision, List<DraftArea> areas, List<FrameworkQueries.Level> levels) {}
    record Change(String kind, String area, String name, String oldName, Integer oldPoints, Integer points) {}
    /** loweredScores: số điểm bị hạ vì vượt mức tối đa mới; droppedTasks, lostScoreUsers: việc đang mở và số người có điểm ở tiêu chí bị xóa. */
    record Review(int revision, List<Change> changes, int loweredScores, int droppedTasks, int lostScoreUsers) {}

    private record Head(long id, String label, int revision, long groupId) {}
    private record Named(String name, String skillKey) {}
    private record AreaHead(String code, String name, String icon, String group) {}
    private record Row(String code, String areaName, String icon, String groupCode, Long originId, String criterion, Integer maxPoints) {}

    private static final String HEAD = "SELECT id, label, revision, group_id FROM framework_version WHERE published_at IS NULL AND group_id = ?";

    private final JdbcClient db;

    Drafts(JdbcClient db) {
        this.db = db;
    }

    Optional<Draft> find(long groupId) {
        return head(groupId).map(this::load);
    }

    private Optional<Head> head(long groupId) {
        return db.sql(HEAD).param(groupId).query(Head.class).optional();
    }

    /** Đã có bản nháp thì trả lại bản đó, không tạo thêm. */
    @Transactional
    Draft open(long groupId) {
        String current = currentOf(groupId);
        var label = db.sql("SELECT label FROM framework_version WHERE id = " + current).query(String.class).single();
        int created = db.sql("INSERT INTO framework_version (group_id, label) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(groupId, nextLabel(label)).update();
        var head = head(groupId).orElseThrow();
        if (created == 1) {
            db.sql("""
                    INSERT INTO area (version_id, code, name, icon, group_code, position)
                    SELECT :draft, code, name, icon, group_code, position FROM area WHERE version_id = """ + " " + current)
                    .param("draft", head.id()).update();
            db.sql("""
                    INSERT INTO criterion (area_id, name, max_points, position, origin_id, skill_key)
                    SELECT n.id, c.name, c.max_points, c.position, c.id, c.skill_key
                    FROM criterion c JOIN area a ON a.id = c.area_id
                    JOIN area n ON n.version_id = :draft AND n.code = a.code
                    WHERE a.version_id = """ + " " + current)
                    .param("draft", head.id()).update();
            db.sql("""
                    INSERT INTO score_level (version_id, min_points, name)
                    SELECT :draft, min_points, name FROM score_level WHERE version_id = """ + " " + current)
                    .param("draft", head.id()).update();
        }
        return load(head);
    }

    @Transactional
    Draft save(long groupId, int revision, List<DraftArea> areas, List<FrameworkQueries.Level> levels) {
        var head = lock(groupId, revision);
        var codes = checkAreas(head, areas);
        checkItems(head, areas);
        checkLevels(levels);

        var used = new HashSet<String>(); // mã tiêu chí đã dùng trong bản nháp này
        var keys = new HashMap<Long, String>();
        for (var area : areas) {
            for (var item : area.criteria()) {
                if (item.originId() != null) {
                    var key = db.sql("SELECT skill_key FROM criterion WHERE id = ?").param(item.originId()).query(String.class).single();
                    keys.put(item.originId(), key);
                    used.add(key);
                }
            }
        }
        // Tiêu chí mới đã có trong bản nháp thì giữ mã, để tiêu chí chung với nhóm khác không bị tách sau mỗi lần lưu.
        var fresh = new HashMap<String, String>();
        db.sql("""
                SELECT lower(c.name) AS name, c.skill_key FROM criterion c JOIN area a ON a.id = c.area_id
                WHERE a.version_id = ? AND c.origin_id IS NULL""").param(head.id()).query(Named.class).list()
                .forEach(n -> fresh.put(n.name(), n.skillKey()));
        db.sql("DELETE FROM criterion WHERE area_id IN (SELECT id FROM area WHERE version_id = ?)").param(head.id()).update();
        db.sql("DELETE FROM area WHERE version_id = ?").param(head.id()).update();
        for (int a = 0; a < areas.size(); a++) {
            var area = areas.get(a);
            db.sql("INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES (?, ?, ?, ?, ?, ?)")
                    .params(head.id(), codes.get(a), area.name().strip(), area.icon(), area.group(), a + 1).update();
            int position = 1;
            for (var item : area.criteria()) {
                var key = item.originId() != null ? keys.get(item.originId()) : fresh.get(item.name().strip().toLowerCase());
                if (item.originId() == null && (key == null || !used.add(key))) {
                    key = sharedKey(groupId, item.name().strip(), used);
                }
                db.sql("""
                        INSERT INTO criterion (area_id, name, max_points, position, origin_id, skill_key)
                        SELECT id, :name, :points, :position, :origin, :key FROM area WHERE version_id = :draft AND code = :code""")
                        .param("name", item.name().strip()).param("points", item.maxPoints()).param("position", position++)
                        .param("origin", item.originId(), Types.BIGINT).param("key", key)
                        .param("draft", head.id()).param("code", codes.get(a))
                        .update();
            }
        }
        db.sql("DELETE FROM score_level WHERE version_id = ?").param(head.id()).update();
        for (var level : levels) {
            db.sql("INSERT INTO score_level (version_id, min_points, name) VALUES (?, ?, ?)")
                    .params(head.id(), level.minPoints(), level.name().strip()).update();
        }
        db.sql("UPDATE framework_version SET revision = revision + 1 WHERE id = ?").param(head.id()).update();
        return load(new Head(head.id(), head.label(), head.revision() + 1, groupId));
    }

    @Transactional
    void discard(long groupId, int revision) {
        long id = lock(groupId, revision).id();
        // Đề xuất đã đưa vào bản nháp này quay lại chờ áp dụng.
        db.sql("UPDATE proposal_group SET applied_version_id = NULL WHERE applied_version_id = ?").param(id).update();
        db.sql("DELETE FROM criterion WHERE area_id IN (SELECT id FROM area WHERE version_id = ?)").param(id).update();
        db.sql("DELETE FROM area WHERE version_id = ?").param(id).update();
        db.sql("DELETE FROM score_level WHERE version_id = ?").param(id).update();
        db.sql("DELETE FROM framework_version WHERE id = ?").param(id).update();
    }

    /** Khác gì so với bản đang áp dụng, và ảnh hưởng tới ai. */
    Review review(long groupId) {
        var head = head(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Không còn bản nháp"));
        return review(head);
    }

    // Tiêu chí mới trùng tên với tiêu chí của nhóm khác là tiêu chí chung: nhận cùng mã.
    private String sharedKey(long groupId, String name, Set<String> used) {
        var key = db.sql("""
                SELECT c.skill_key FROM criterion c JOIN area a ON a.id = c.area_id
                JOIN framework_version v ON v.id = a.version_id
                WHERE v.group_id <> ? AND lower(c.name) = lower(?)
                ORDER BY v.published_at DESC NULLS LAST LIMIT 1""").params(groupId, name).query(String.class).optional()
                .filter(k -> !used.contains(k)).orElseGet(() -> UUID.randomUUID().toString());
        used.add(key);
        return key;
    }

    private Review review(Head head) {
        String current = currentOf(head.groupId());
        var changes = db.sql("""
                WITH old AS (SELECT c.id, c.name, c.max_points, c.position, a.name AS area, a.code, a.position AS area_position
                             FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = %s),
                     new AS (SELECT c.origin_id, c.name, c.max_points, c.position, a.name AS area, a.code, a.position AS area_position
                             FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = :draft)
                SELECT CASE WHEN o.id IS NULL THEN 'ADD' WHEN n.name IS NULL THEN 'DELETE' ELSE 'EDIT' END AS kind,
                       coalesce(n.area, o.area) AS area, coalesce(n.name, o.name) AS name, o.name AS old_name,
                       o.max_points AS old_points, n.max_points AS points
                FROM old o FULL JOIN new n ON n.origin_id = o.id
                WHERE o.id IS NULL OR n.name IS NULL OR o.name <> n.name OR o.max_points <> n.max_points OR o.code <> n.code
                ORDER BY coalesce(n.area_position, o.area_position), coalesce(n.position, o.position), n.name IS NULL""".formatted(current))
                .param("draft", head.id()).query(Change.class).list();
        int lowered = db.sql("""
                SELECT count(*) FROM score s JOIN criterion n ON n.origin_id = s.criterion_id
                JOIN area a ON a.id = n.area_id JOIN app_user u ON u.id = s.user_id
                WHERE a.version_id = ? AND u.group_id = ? AND s.points > n.max_points""").params(head.id(), head.groupId()).query(Integer.class).single();
        int dropped = db.sql("""
                SELECT count(*) FROM task t JOIN criterion c ON c.id = t.criterion_id JOIN area a ON a.id = c.area_id
                WHERE t.status <> 'DONE' AND a.version_id = %s AND NOT EXISTS (
                    SELECT 1 FROM criterion n JOIN area na ON na.id = n.area_id
                    WHERE na.version_id = ? AND n.origin_id = c.id)""".formatted(current))
                .param(head.id()).query(Integer.class).single();
        int lost = db.sql("""
                SELECT count(DISTINCT s.user_id) FROM score s JOIN criterion c ON c.id = s.criterion_id JOIN area a ON a.id = c.area_id
                JOIN app_user u ON u.id = s.user_id
                WHERE s.points > 0 AND a.version_id = %s AND u.group_id = %d AND NOT EXISTS (
                    SELECT 1 FROM criterion n JOIN area na ON na.id = n.area_id
                    WHERE na.version_id = ? AND n.origin_id = c.id)""".formatted(current, head.groupId()))
                .param(head.id()).query(Integer.class).single();
        return new Review(head.revision(), changes, lowered, dropped, lost);
    }

    /**
     * Tiêu chí được giữ lại mang điểm và việc đang mở sang bản mới; điểm vượt mức tối đa mới thì hạ xuống
     * và đánh dấu cần xem lại. Điểm theo bản cũ không bị sửa.
     */
    @Transactional
    void publish(long groupId, int revision) {
        var head = lock(groupId, revision);
        String current = currentOf(groupId);
        var draft = load(head);
        if (draft.areas().stream().flatMap(a -> a.criteria().stream()).mapToInt(Item::maxPoints).sum() != 100) {
            throw invalid("Tổng điểm phải đúng 100");
        }
        if (draft.areas().stream().anyMatch(a -> a.criteria().isEmpty())) {
            throw invalid("Mỗi lĩnh vực cần ít nhất một tiêu chí");
        }
        var currentLevels = db.sql("SELECT name, min_points FROM score_level WHERE version_id = " + current + " ORDER BY min_points")
                .query(FrameworkQueries.Level.class).list();
        var currentAreas = db.sql("SELECT code, name, icon, group_code AS \"group\" FROM area WHERE version_id = " + current + " ORDER BY position")
                .query(AreaHead.class).list();
        var draftAreas = draft.areas().stream().map(a -> new AreaHead(a.code(), a.name(), a.icon(), a.group())).toList();
        if (review(head).changes().isEmpty() && currentLevels.equals(draft.levels()) && currentAreas.equals(draftAreas)) {
            throw invalid("Bản nháp chưa có thay đổi nào");
        }

        db.sql("""
                INSERT INTO score (user_id, criterion_id, points, earned, needs_review, scored_by, scored_at)
                SELECT s.user_id, n.id, least(s.points, n.max_points), s.earned, s.needs_review OR s.points > n.max_points,
                       s.scored_by, s.scored_at
                FROM criterion n JOIN area a ON a.id = n.area_id JOIN score s ON s.criterion_id = n.origin_id
                WHERE a.version_id = ?""").param(head.id()).update();
        db.sql("""
                UPDATE task SET criterion_id = n.id
                FROM criterion n JOIN area a ON a.id = n.area_id
                WHERE a.version_id = ? AND task.criterion_id = n.origin_id AND task.status <> 'DONE'""")
                .param(head.id()).update();
        db.sql("UPDATE framework_version SET published_at = now() WHERE id = ?").param(head.id()).update();
    }

    // Khóa dòng bản nháp tới hết giao dịch: lưu và ban hành cùng lúc phải chờ nhau.
    private Head lock(long groupId, int revision) {
        return db.sql(HEAD + " FOR UPDATE").param(groupId).query(Head.class).optional()
                .filter(h -> h.revision() == revision)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Bản nháp đã bị người khác thay đổi"));
    }

    /** Trả về mã từng lĩnh vực theo đúng thứ tự: lĩnh vực cũ giữ mã, lĩnh vực mới được cấp mã. */
    private List<String> checkAreas(Head head, List<DraftArea> areas) {
        var existing = new HashSet<>(db.sql("SELECT code FROM area WHERE version_id IN (?, " + currentOf(head.groupId()) + ")")
                .param(head.id()).query(String.class).list());
        var names = new HashSet<String>();
        var codes = new ArrayList<String>();
        for (var area : areas) {
            if (area.code() != null && (!existing.contains(area.code()) || codes.contains(area.code()))) {
                throw invalid("Mã lĩnh vực không hợp lệ");
            }
            if (!names.add(area.name().strip().toLowerCase())) {
                throw invalid("Hai lĩnh vực trùng tên");
            }
            // Mã mới ngẫu nhiên, không dùng lại mã đã xóa để đề xuất cũ không gắn nhầm.
            codes.add(area.code() != null ? area.code() : "lv-" + UUID.randomUUID().toString().substring(0, 8));
        }
        return codes;
    }

    private void checkItems(Head head, List<DraftArea> areas) {
        var known = new HashSet<>(db.sql("SELECT c.id FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = " + currentOf(head.groupId()))
                .query(Long.class).list());
        var names = new HashSet<String>();
        for (var area : areas) {
            for (var item : area.criteria()) {
                // remove: mỗi tiêu chí cũ chỉ được nối với một tiêu chí mới, nếu không điểm bị nhân đôi.
                if (item.originId() != null && !known.remove(item.originId())) {
                    throw invalid("Tiêu chí gốc không hợp lệ");
                }
                if (!names.add(item.name().strip().toLowerCase())) {
                    throw invalid("Hai tiêu chí trùng tên");
                }
            }
        }
    }

    private void checkLevels(List<FrameworkQueries.Level> levels) {
        if (levels.getFirst().minPoints() != 0) {
            throw invalid("Mốc đầu tiên phải bắt đầu từ 0");
        }
        for (int i = 1; i < levels.size(); i++) {
            if (levels.get(i).minPoints() <= levels.get(i - 1).minPoints()) {
                throw invalid("Các mốc phải tăng dần");
            }
        }
    }

    private Draft load(Head head) {
        var areas = new LinkedHashMap<String, DraftArea>();
        var rows = db.sql("""
                SELECT a.code, a.name AS area_name, a.icon, a.group_code, c.origin_id, c.name AS criterion, c.max_points
                FROM area a LEFT JOIN criterion c ON c.area_id = a.id
                WHERE a.version_id = ? ORDER BY a.position, c.position""").param(head.id()).query(Row.class).list();
        for (var r : rows) {
            var area = areas.computeIfAbsent(r.code(),
                    code -> new DraftArea(code, r.areaName(), r.icon(), r.groupCode(), new ArrayList<>()));
            if (r.criterion() != null) {
                area.criteria().add(new Item(r.originId(), r.criterion(), r.maxPoints()));
            }
        }
        var levels = db.sql("SELECT name, min_points FROM score_level WHERE version_id = ? ORDER BY min_points")
                .param(head.id()).query(FrameworkQueries.Level.class).list();
        return new Draft(head.label(), head.revision(), List.copyOf(areas.values()), levels);
    }

    private static String nextLabel(String label) { // 1.0 → 1.1, 1.9 → 1.10
        int dot = label.lastIndexOf('.');
        return label.substring(0, dot + 1) + (Integer.parseInt(label.substring(dot + 1)) + 1);
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }
}
