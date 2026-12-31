package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.sql.Types;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Nhóm đối tượng và việc xếp chuyên viên vào nhóm. */
@Repository
class Groups {

    static final long DEFAULT = 1;

    record Group(long id, String name, int staff) {}

    private final JdbcClient db;

    Groups(JdbcClient db) {
        this.db = db;
    }

    List<Group> list() {
        return db.sql("""
                SELECT g.id, g.name, count(u.id) AS staff FROM staff_group g
                LEFT JOIN app_user u ON u.group_id = g.id AND u.role = 'STAFF'
                WHERE g.active GROUP BY g.id ORDER BY g.id""").query(Group.class).list();
    }

    /** Trả về đúng mã đã nhận nếu nhóm đang dùng; không thì 404. */
    long require(long id) {
        if (db.sql("SELECT count(*) FROM staff_group WHERE id = ? AND active").param(id).query(Integer.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không có nhóm này");
        }
        return id;
    }

    long of(long userId) {
        return db.sql("SELECT group_id FROM app_user WHERE id = ?").param(userId).query(Long.class).single();
    }

    /** Nhóm mới có ngay bản 1.0: sao khung của nhóm copyFrom, hoặc trống (chỉ lấy mốc điểm mặc định). */
    @Transactional
    long create(String name, Long copyFrom) {
        if (copyFrom != null) {
            require(copyFrom);
        }
        long id;
        try {
            id = db.sql("INSERT INTO staff_group (name) VALUES (?) RETURNING id").param(name.strip()).query(Long.class).single();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên nhóm đã có");
        }
        long version = db.sql("INSERT INTO framework_version (group_id, label, published_at) VALUES (?, '1.0', now()) RETURNING id")
                .param(id).query(Long.class).single();
        String source = currentOf(copyFrom == null ? DEFAULT : copyFrom);
        if (copyFrom != null) {
            db.sql("INSERT INTO area (version_id, code, name, icon, group_code, position) "
                    + "SELECT ?, code, name, icon, group_code, position FROM area WHERE version_id = " + source)
                    .param(version).update();
            db.sql("""
                    INSERT INTO criterion (area_id, name, max_points, position, skill_key)
                    SELECT n.id, c.name, c.max_points, c.position, c.skill_key
                    FROM criterion c JOIN area a ON a.id = c.area_id
                    JOIN area n ON n.version_id = ? AND n.code = a.code
                    WHERE a.version_id = """ + " " + source).param(version).update();
        }
        db.sql("INSERT INTO score_level (version_id, min_points, name) SELECT ?, min_points, name FROM score_level WHERE version_id = " + source)
                .param(version).update();
        return id;
    }

    @Transactional
    void rename(long id, String name) {
        require(id);
        try {
            db.sql("UPDATE staff_group SET name = ? WHERE id = ?").params(name.strip(), id).update();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên nhóm đã có");
        }
    }

    /** Ẩn chứ không xóa: phiên bản và điểm cũ của nhóm vẫn còn. */
    @Transactional
    void hide(long id) {
        require(id);
        if (id == DEFAULT) {
            throw invalid("Không ẩn được nhóm mặc định");
        }
        if (list().stream().anyMatch(g -> g.id() == id && g.staff() > 0)) {
            throw invalid("Chuyển hết chuyên viên sang nhóm khác trước khi ẩn");
        }
        db.sql("UPDATE staff_group SET active = false WHERE id = ?").param(id).update();
    }

    /**
     * Điểm và việc đang mở của tiêu chí chung đi theo người được chuyển. Điểm ở tiêu chí riêng của nhóm cũ
     * không bị xóa, chuyển về là thấy lại.
     */
    @Transactional
    void move(long userId, long groupId) {
        require(groupId);
        long old = db.sql("SELECT group_id FROM app_user WHERE id = ? AND role = 'STAFF' FOR UPDATE").param(userId)
                .query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không có chuyên viên này"));
        if (old == groupId) {
            return;
        }
        // earned chỉ có khi điểm đang bị hạ vì lần chuyển trước; khi đó cờ xem lại tính lại theo nhóm mới.
        String copy = """
                INSERT INTO score (user_id, criterion_id, points, earned, needs_review, scored_by, scored_at)
                SELECT %s s.user_id, n.id, least(coalesce(s.earned, s.points), n.max_points),
                       CASE WHEN coalesce(s.earned, s.points) > n.max_points THEN coalesce(s.earned, s.points) END,
                       coalesce(s.earned, s.points) > n.max_points OR (s.earned IS NULL AND s.needs_review),
                       s.scored_by, s.scored_at
                FROM criterion n JOIN area na ON na.id = n.area_id
                JOIN criterion o ON o.skill_key = n.skill_key AND o.id <> n.id
                JOIN area oa ON oa.id = o.area_id
                JOIN framework_version v ON v.id = oa.version_id
                JOIN score s ON s.criterion_id = o.id AND s.user_id = :user
                WHERE na.version_id = %s AND v.published_at IS NOT NULL %s""";
        // Điểm theo khung nhóm đang đứng là mới nhất nên ghi đè.
        db.sql(copy.formatted("", currentOf(groupId), "AND oa.version_id = " + currentOf(old)
                        + " ON CONFLICT (user_id, criterion_id) DO UPDATE SET points = excluded.points,"
                        + " earned = excluded.earned, needs_review = excluded.needs_review,"
                        + " scored_by = excluded.scored_by, scored_at = excluded.scored_at"))
                .param("user", userId).update();
        // Tiêu chí nhóm cũ không có: lấy điểm gần nhất người này từng có ở nơi khác.
        db.sql(copy.formatted("DISTINCT ON (n.id)", currentOf(groupId),
                        "ORDER BY n.id, v.published_at DESC ON CONFLICT DO NOTHING"))
                .param("user", userId).update();
        db.sql("""
                UPDATE task SET criterion_id = n.id
                FROM criterion o JOIN area oa ON oa.id = o.area_id, criterion n JOIN area na ON na.id = n.area_id
                WHERE task.user_id = :user AND task.status <> 'DONE' AND task.criterion_id = o.id
                  AND oa.version_id = %s AND na.version_id = %s AND n.skill_key = o.skill_key"""
                .formatted(currentOf(old), currentOf(groupId)))
                .param("user", userId).update();
        db.sql("UPDATE app_user SET group_id = ? WHERE id = ?").params(groupId, userId).update();
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }
}
