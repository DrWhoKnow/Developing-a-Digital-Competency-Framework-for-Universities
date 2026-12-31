package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Chấm điểm, giao việc, nộp và duyệt minh chứng. Chỉ làm trên khung đang áp dụng của nhóm người được chấm. */
@Repository
class Grading {

    /** Một minh chứng đang chờ quản trị duyệt. points: điểm được cộng nếu duyệt; score null: chưa đánh giá. */
    record Waiting(long id, long userId, String fullName, String criterion, String description, int points,
                   Integer score, int maxPoints, String evidenceUrl, Instant submittedAt) {}

    private record Open(long userId, long criterionId, int points, String status, String evidenceUrl) {}

    private final JdbcClient db;
    private final FrameworkQueries framework;

    Grading(JdbcClient db, FrameworkQueries framework) {
        this.db = db;
        this.framework = framework;
    }

    /** points null: trả tiêu chí về "Chưa đánh giá". */
    @Transactional
    void score(long userId, long criterionId, Integer points, long by) {
        int max = maxPoints(userId, criterionId);
        if (points == null) {
            db.sql("DELETE FROM score WHERE user_id = ? AND criterion_id = ?").params(userId, criterionId).update();
            return;
        }
        if (points < 0 || points > max) {
            throw invalid("Điểm phải từ 0 đến " + max);
        }
        write(userId, criterionId, points, by);
    }

    @Transactional
    void assign(long userId, long criterionId, String description, int points, LocalDate due, long by) {
        int max = maxPoints(userId, criterionId);
        if (points < 1 || points > max) {
            throw invalid("Điểm cộng phải từ 1 đến " + max);
        }
        db.sql("""
                INSERT INTO task (user_id, criterion_id, description, points, status, due_date, assigned_by, assigned_at)
                VALUES (:user, :criterion, :description, :points, 'OPEN', :due, :by, now())""")
                .param("user", userId).param("criterion", criterionId).param("description", description)
                .param("points", points).param("due", due, java.sql.Types.DATE).param("by", by)
                .update();
    }

    void cancel(long taskId) {
        if (db.sql("DELETE FROM task WHERE id = ? AND status <> 'DONE'").param(taskId).update() == 0) {
            throw notFound("Không có việc đang mở này");
        }
    }

    /** Chỉ nộp được cho việc của chính mình; đang chờ xác nhận thì thay link được. */
    @Transactional
    void submit(long userId, long taskId, String url) {
        var task = lock(taskId);
        if (task.userId() != userId || task.status().equals("DONE")) {
            throw notFound("Không có việc đang mở này");
        }
        maxPoints(userId, task.criterionId());
        db.sql("""
                UPDATE task SET status = 'WAITING', evidence_url = ?, submitted_at = now(),
                       reviewed_by = NULL, reviewed_at = NULL, review_note = NULL WHERE id = ?""")
                .params(webLink(url), taskId).update();
    }

    /** Duyệt: cộng điểm của việc vào tiêu chí, không vượt mức tối đa. */
    @Transactional
    void approve(long taskId, String seenUrl, long by) {
        var task = waiting(taskId, seenUrl);
        int max = maxPoints(task.userId(), task.criterionId());
        int now = db.sql("SELECT points FROM score WHERE user_id = ? AND criterion_id = ? FOR UPDATE")
                .params(task.userId(), task.criterionId()).query(Integer.class).optional().orElse(0);
        write(task.userId(), task.criterionId(), Math.min(max, now + task.points()), by);
        db.sql("UPDATE task SET status = 'DONE', reviewed_by = ?, reviewed_at = now() WHERE id = ?")
                .params(by, taskId).update();
    }

    /** Trả lại kèm lý do: việc mở lại để nộp minh chứng khác. */
    @Transactional
    void sendBack(long taskId, String seenUrl, String note, long by) {
        waiting(taskId, seenUrl);
        db.sql("UPDATE task SET status = 'OPEN', reviewed_by = ?, reviewed_at = now(), review_note = ? WHERE id = ?")
                .params(by, note, taskId).update();
    }

    /** Chờ lâu nhất đứng đầu. */
    List<Waiting> queue() {
        return db.sql("""
                SELECT t.id, u.id AS user_id, u.full_name, c.name AS criterion, t.description,
                       least(t.points, c.max_points - coalesce(s.points, 0)) AS points, s.points AS score, c.max_points,
                       t.evidence_url, t.submitted_at
                FROM task t
                JOIN app_user u ON u.id = t.user_id
                JOIN criterion c ON c.id = t.criterion_id
                JOIN area a ON a.id = c.area_id
                LEFT JOIN score s ON s.user_id = t.user_id AND s.criterion_id = t.criterion_id
                WHERE t.status = 'WAITING' AND u.role = 'STAFF' AND a.version_id = (
                    SELECT v.id FROM framework_version v WHERE v.published_at IS NOT NULL AND v.group_id = u.group_id
                    ORDER BY v.published_at DESC, v.id DESC LIMIT 1)
                ORDER BY t.submitted_at NULLS FIRST, t.id""").query(Waiting.class).list();
    }

    private void write(long userId, long criterionId, int points, long by) {
        db.sql("""
                INSERT INTO score (user_id, criterion_id, points, scored_by, scored_at) VALUES (?, ?, ?, ?, now())
                ON CONFLICT (user_id, criterion_id) DO UPDATE SET points = excluded.points, scored_by = excluded.scored_by,
                    scored_at = excluded.scored_at, earned = NULL, needs_review = false""")
                .params(userId, criterionId, points, by).update();
    }

    /** Lỗi khi không phải chuyên viên, hoặc tiêu chí không thuộc khung nhóm họ đang dùng. */
    private int maxPoints(long userId, long criterionId) {
        boolean staff = db.sql("SELECT count(*) FROM app_user WHERE id = ? AND role = 'STAFF'").param(userId)
                .query(Integer.class).single() == 1;
        if (!staff) {
            throw notFound("Không có chuyên viên này");
        }
        return db.sql("SELECT c.max_points FROM criterion c JOIN area a ON a.id = c.area_id WHERE c.id = ? AND a.version_id = "
                        + currentOf(framework.groupOf(userId)))
                .param(criterionId).query(Integer.class).optional()
                .orElseThrow(() -> notFound("Tiêu chí không còn trong khung đang áp dụng, tải lại trang"));
    }

    // Khóa dòng việc tới hết giao dịch: nộp lại và duyệt cùng lúc phải chờ nhau.
    private Open lock(long taskId) {
        return db.sql("SELECT user_id, criterion_id, points, status, evidence_url FROM task WHERE id = ? FOR UPDATE")
                .param(taskId).query(Open.class).optional().orElseThrow(() -> notFound("Không có việc đang mở này"));
    }

    private Open waiting(long taskId, String seenUrl) {
        var task = lock(taskId);
        if (!task.status().equals("WAITING") || !java.util.Objects.equals(task.evidenceUrl(), seenUrl)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Minh chứng đã thay đổi, tải lại trang rồi xem lại");
        }
        return task;
    }

    /** Chỉ nhận link http, https: link khác (javascript:, file:) bấm vào là nguy hiểm. */
    private static String webLink(String url) {
        var text = url.strip();
        try {
            var uri = URI.create(text);
            if (uri.getScheme() != null && uri.getScheme().matches("(?i)https?") && uri.getRawAuthority() != null) {
                return text;
            }
        } catch (IllegalArgumentException e) {
            // rơi xuống lỗi chung
        }
        throw invalid("Link phải bắt đầu bằng http:// hoặc https:// và không có dấu cách");
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
