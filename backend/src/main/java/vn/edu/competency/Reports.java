package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Số liệu cho màn Tổng quan của quản trị: chỉ tính tài khoản STAFF, theo khung đang áp dụng. Người chưa đánh giá không tính là 0 điểm. */
@Repository
class Reports {

    record Staff(long id, String username, String fullName, int score, int waiting, int overdue, int needsReview, int scored) {} // scored 0: chưa đánh giá
    record AreaAverage(String code, String name, String icon, String group, int maxPoints, double average) {}
    record LevelCount(String name, int minPoints, int count) {}
    record Dashboard(List<Staff> staff, List<LevelCount> levels, List<AreaAverage> areas) {}
    record Person(String fullName, long group, FrameworkQueries.Overview overview) {}

    private final JdbcClient db;
    private final FrameworkQueries framework;

    Reports(JdbcClient db, FrameworkQueries framework) {
        this.db = db;
        this.framework = framework;
    }

    Dashboard dashboard(long groupId) {
        String current = currentOf(groupId);
        // Điểm, việc của từng người chỉ tính trên tiêu chí của khung đang áp dụng.
        var staff = db.sql("""
                WITH c AS (SELECT c.id FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = %s),
                     s AS (SELECT user_id, sum(points) AS score, count(*) FILTER (WHERE needs_review) AS needs_review,
                                  count(*) AS scored
                           FROM score WHERE criterion_id IN (SELECT id FROM c) GROUP BY user_id),
                     t AS (SELECT user_id, count(*) FILTER (WHERE status = 'WAITING') AS waiting,
                                  count(*) FILTER (WHERE status = 'OPEN'
                                      AND due_date < (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date) AS overdue
                           FROM task WHERE criterion_id IN (SELECT id FROM c) GROUP BY user_id)
                SELECT u.id, u.username, u.full_name, coalesce(s.score, 0) AS score, coalesce(t.waiting, 0) AS waiting,
                       coalesce(t.overdue, 0) AS overdue, coalesce(s.needs_review, 0) AS needs_review,
                       coalesce(s.scored, 0) AS scored
                FROM app_user u LEFT JOIN s ON s.user_id = u.id LEFT JOIN t ON t.user_id = u.id
                WHERE u.role = 'STAFF' AND u.group_id = %d ORDER BY score, u.full_name""".formatted(current, groupId))
                .query(Staff.class).list();

        var levels = framework.current(groupId, null).levels();
        var counts = java.util.stream.IntStream.range(0, levels.size()).mapToObj(i -> {
            int from = levels.get(i).minPoints();
            int to = i + 1 < levels.size() ? levels.get(i + 1).minPoints() : Integer.MAX_VALUE;
            int count = (int) staff.stream().filter(s -> s.scored() > 0 && s.score() >= from && s.score() < to).count();
            return new LevelCount(levels.get(i).name(), from, count);
        }).toList();

        var areas = db.sql("""
                SELECT a.code, a.name, a.icon, a.group_code AS "group", sum(c.max_points) AS max_points,
                       coalesce(sum(t.points), 0)::float8
                           / %d AS average
                FROM area a JOIN criterion c ON c.area_id = a.id
                LEFT JOIN LATERAL (SELECT sum(s.points) AS points FROM score s JOIN app_user u ON u.id = s.user_id
                                   WHERE s.criterion_id = c.id AND u.role = 'STAFF' AND u.group_id = %d) t ON true
                WHERE a.version_id = %s
                GROUP BY a.id ORDER BY a.position""".formatted(Math.max(1, staff.stream().filter(s -> s.scored() > 0).count()), groupId, current))
                .query(AreaAverage.class).list();

        return new Dashboard(staff, counts, areas);
    }

    /** Trống khi mã không phải của một chuyên viên. */
    Optional<Person> person(long id) {
        return db.sql("SELECT full_name FROM app_user WHERE id = ? AND role = 'STAFF'").param(id)
                .query(String.class).optional()
                .map(name -> new Person(name, framework.groupOf(id), framework.overview(id)));
    }
}
