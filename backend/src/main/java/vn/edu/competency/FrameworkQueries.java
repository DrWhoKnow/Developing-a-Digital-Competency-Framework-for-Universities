package vn.edu.competency;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class FrameworkQueries {

    record Criterion(String name, int points, int maxPoints) {}
    record Area(String code, String name, String icon, String group, List<Criterion> criteria) {}
    record Level(String name, int minPoints) {}
    record Framework(String version, List<Area> areas, List<Level> levels) {}
    record Task(String criterion, String area, String description, int points, String status, LocalDate dueDate) {}

    private record Row(String code, String areaName, String icon, String groupCode, String criterion, int points, int maxPoints) {}

    private final JdbcClient db;

    FrameworkQueries(JdbcClient db) {
        this.db = db;
    }

    /** Khung đã ban hành mới nhất, kèm điểm của đúng người dùng được truyền vào (null: không kèm điểm). */
    Framework current(Long userId) {
        var version = db.sql("""
                SELECT id, label FROM framework_version
                WHERE published_at IS NOT NULL ORDER BY published_at DESC, id DESC LIMIT 1""")
                .query((rs, n) -> Map.entry(rs.getLong("id"), rs.getString("label")))
                .single();

        var rows = db.sql("""
                SELECT a.code, a.name AS area_name, a.icon, a.group_code, c.name AS criterion,
                       coalesce(s.points, 0) AS points, c.max_points
                FROM area a
                JOIN criterion c ON c.area_id = a.id
                LEFT JOIN score s ON s.criterion_id = c.id AND s.user_id = :user
                WHERE a.version_id = :version
                ORDER BY a.position, c.position""")
                .param("user", userId == null ? -1 : userId)
                .param("version", version.getKey())
                .query(Row.class)
                .list();

        var areas = new LinkedHashMap<String, Area>();
        for (var r : rows) {
            areas.computeIfAbsent(r.code(), code -> new Area(code, r.areaName(), r.icon(), r.groupCode(), new ArrayList<>()))
                    .criteria().add(new Criterion(r.criterion(), r.points(), r.maxPoints()));
        }

        var levels = db.sql("SELECT name, min_points FROM score_level WHERE version_id = ? ORDER BY min_points")
                .param(version.getKey())
                .query(Level.class)
                .list();

        return new Framework(version.getValue(), List.copyOf(areas.values()), levels);
    }

    List<Task> openTasks(long userId) {
        return db.sql("""
                SELECT c.name AS criterion, a.name AS area, t.description, t.points, t.status, t.due_date
                FROM task t
                JOIN criterion c ON c.id = t.criterion_id
                JOIN area a ON a.id = c.area_id
                WHERE t.user_id = ? AND t.status <> 'DONE'
                ORDER BY (t.status = 'WAITING'), t.due_date NULLS LAST, t.id""")
                .param(userId)
                .query(Task.class)
                .list();
    }
}
