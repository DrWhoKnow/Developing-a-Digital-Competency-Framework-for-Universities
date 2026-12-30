package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Mô tả, cách nâng điểm của từng tiêu chí và hỏi đáp chung: những gì chatbot được biết ngoài khung và điểm. */
@Repository
class Knowledge {

    static final int MAX_FAQS = 50;

    /** groups: tên các nhóm đang có tiêu chí này. */
    record Criterion(String key, String name, String area, List<String> groups, String description, String guidance) {}
    record Faq(long id, String question, String answer) {}
    record Content(List<Criterion> criteria, List<Faq> faqs) {}
    record Note(String criterion, String description, String guidance) {}

    private record Row(String key, String name, String area, String description, String guidance) {}

    private final JdbcClient db;
    private final Groups groups;

    Knowledge(JdbcClient db, Groups groups) {
        this.db = db;
        this.groups = groups;
    }

    /** Tiêu chí đang áp dụng của mọi nhóm, tiêu chí chung chỉ hiện một lần. */
    Content content() {
        var criteria = new LinkedHashMap<String, Criterion>();
        for (var group : groups.list()) {
            db.sql("""
                    SELECT c.skill_key AS key, c.name, a.name AS area,
                           coalesce(n.description, '') AS description, coalesce(n.guidance, '') AS guidance
                    FROM criterion c JOIN area a ON a.id = c.area_id
                    LEFT JOIN criterion_note n ON n.skill_key = c.skill_key
                    WHERE a.version_id = %s ORDER BY a.position, c.position""".formatted(currentOf(group.id())))
                    .query(Row.class).list().forEach(r -> criteria.computeIfAbsent(r.key(),
                            k -> new Criterion(k, r.name(), r.area(), new ArrayList<>(), r.description(), r.guidance()))
                            .groups().add(group.name()));
        }
        return new Content(List.copyOf(criteria.values()), faqs());
    }

    List<Faq> faqs() {
        return db.sql("SELECT id, question, answer FROM faq ORDER BY id").query(Faq.class).list();
    }

    /** Nội dung đã nhập cho các tiêu chí trong khung đang áp dụng của một nhóm, tra theo tên tiêu chí. */
    Map<String, Note> notes(long group) {
        var notes = new LinkedHashMap<String, Note>();
        db.sql("""
                SELECT c.name AS criterion, n.description, n.guidance
                FROM criterion c JOIN area a ON a.id = c.area_id JOIN criterion_note n ON n.skill_key = c.skill_key
                WHERE a.version_id = %s""".formatted(currentOf(group)))
                .query(Note.class).list().forEach(n -> notes.put(n.criterion(), n));
        return notes;
    }

    /** Xóa trắng cả hai ô thì bỏ dòng. */
    @Transactional
    void saveNote(String key, String description, String guidance) {
        if (db.sql("SELECT count(*) FROM criterion WHERE skill_key = ?").param(key).query(Integer.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không có tiêu chí này");
        }
        if (description.isBlank() && guidance.isBlank()) {
            db.sql("DELETE FROM criterion_note WHERE skill_key = ?").param(key).update();
            return;
        }
        db.sql("""
                INSERT INTO criterion_note (skill_key, description, guidance) VALUES (?, ?, ?)
                ON CONFLICT (skill_key) DO UPDATE SET description = excluded.description, guidance = excluded.guidance""")
                .params(key, description.strip(), guidance.strip()).update();
    }

    @Transactional
    long addFaq(String question, String answer) {
        if (db.sql("SELECT count(*) FROM faq").query(Integer.class).single() >= MAX_FAQS) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Tối đa " + MAX_FAQS + " câu hỏi");
        }
        return db.sql("INSERT INTO faq (question, answer) VALUES (?, ?) RETURNING id")
                .params(question.strip(), answer.strip()).query(Long.class).single();
    }

    void updateFaq(long id, String question, String answer) {
        found(db.sql("UPDATE faq SET question = ?, answer = ? WHERE id = ?")
                .params(question.strip(), answer.strip(), id).update());
    }

    void deleteFaq(long id) {
        found(db.sql("DELETE FROM faq WHERE id = ?").param(id).update());
    }

    private static void found(int rows) {
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Câu hỏi không còn nữa");
        }
    }
}
