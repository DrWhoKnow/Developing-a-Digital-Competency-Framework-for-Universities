package vn.edu.competency;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/** Bật/tắt chatbot, model đang dùng và giới hạn số câu mỗi người mỗi ngày. */
@Repository
class ChatSettings {

    record Setting(boolean enabled, String model, int dailyLimit) {}

    private final JdbcClient db;
    private final String defaultModel;
    private final List<String> models;

    ChatSettings(JdbcClient db, @Value("${app.gemini.model}") String defaultModel,
                 @Value("${app.gemini.models}") List<String> models) {
        this.db = db;
        this.defaultModel = defaultModel;
        var all = new ArrayList<>(models);
        if (!all.contains(defaultModel)) {
            all.add(0, defaultModel);
        }
        this.models = List.copyOf(all);
    }

    List<String> models() {
        return models;
    }

    Setting get() {
        var saved = db.sql("SELECT enabled, coalesce(model, '') AS model, daily_limit FROM chat_setting")
                .query(Setting.class).single();
        // Model đã lưu mà cấu hình không còn thì quay về mặc định.
        return new Setting(saved.enabled(), models.contains(saved.model()) ? saved.model() : defaultModel, saved.dailyLimit());
    }

    void save(Setting setting) {
        if (!models.contains(setting.model())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không có model này");
        }
        db.sql("UPDATE chat_setting SET enabled = ?, model = ?, daily_limit = ?")
                .params(setting.enabled(), setting.model(), setting.dailyLimit()).update();
    }

    /** Lấy một lượt trong ngày, false nếu đã hết. Một câu lệnh nên hỏi dồn cũng không vượt được. */
    boolean take(long user, int limit) {
        return db.sql("""
                INSERT INTO chat_usage AS u (user_id, day, used) VALUES (?, ?, 1)
                ON CONFLICT (user_id, day) DO UPDATE SET used = u.used + 1 WHERE u.used < ?""")
                .params(user, today(), limit).update() == 1;
    }

    /** Gọi mô hình không được thì trả lại lượt. */
    void giveBack(long user) {
        db.sql("UPDATE chat_usage SET used = used - 1 WHERE user_id = ? AND day = ? AND used > 0")
                .params(user, today()).update();
    }

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    }
}
