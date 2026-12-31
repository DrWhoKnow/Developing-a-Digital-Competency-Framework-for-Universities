package vn.edu.competency;

import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ChatLog {

    record Turn(long id, String question, String answer, String view, String area, Boolean helpful) {}
    /** Cho quản trị: không có tên, mã người hỏi hay giờ hỏi. */
    record Unanswered(String question, String answer, boolean unhelpful, LocalDate day) {}

    private final JdbcClient db;

    ChatLog(JdbcClient db) {
        this.db = db;
    }

    long add(long user, String question, String answer, String view, String area, boolean answered) {
        return db.sql("""
                INSERT INTO chat_turn (user_id, question, answer, view, area, answered)
                VALUES (:user, :question, :answer, :view, :area, :answered) RETURNING id""")
                .param("user", user).param("question", question).param("answer", answer)
                .param("view", view, Types.VARCHAR).param("area", area, Types.VARCHAR).param("answered", answered)
                .query(Long.class).single();
    }

    /** Cuộc trò chuyện đang mở: tối đa 50 lượt gần nhất, cũ trước. */
    List<Turn> open(long user) {
        return db.sql("""
                SELECT * FROM (SELECT id, question, answer, view, area, helpful FROM chat_turn
                    WHERE user_id = ? AND NOT closed ORDER BY id DESC LIMIT 50) t ORDER BY id""")
                .param(user).query(Turn.class).list();
    }

    void close(long user) {
        db.sql("UPDATE chat_turn SET closed = true WHERE user_id = ? AND NOT closed").param(user).update();
    }

    /** false nếu lượt này không phải của người đó. */
    boolean rate(long user, long turn, boolean helpful) {
        return db.sql("UPDATE chat_turn SET helpful = ? WHERE id = ? AND user_id = ?")
                .params(helpful, turn, user).update() == 1;
    }

    List<Unanswered> unanswered() {
        return db.sql("""
                SELECT question, answer, coalesce(NOT helpful, false) AS unhelpful, (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS day
                FROM chat_turn WHERE NOT answered OR helpful = false ORDER BY id DESC LIMIT 100""")
                .query(Unanswered.class).list();
    }
}
