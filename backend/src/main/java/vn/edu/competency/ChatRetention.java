package vn.edu.competency;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Xóa lịch sử chat quá hạn lưu: lúc máy chủ vừa chạy được một phút, sau đó mỗi ngày một lần. */
@Component
class ChatRetention {

    private static final Logger log = LoggerFactory.getLogger(ChatRetention.class);

    private final JdbcClient db;
    private final int days;

    ChatRetention(JdbcClient db, @Value("${app.chat.keep-days}") int days) {
        this.db = db;
        this.days = days;
    }

    /** days từ 0 trở xuống: giữ mãi. Lượt hỏi đã xóa cũng rời khỏi danh sách "Câu chưa trả lời được". */
    @Scheduled(initialDelay = 1, fixedDelay = 24 * 60, timeUnit = TimeUnit.MINUTES)
    void purge() {
        if (days <= 0) {
            return;
        }
        int turns = db.sql("DELETE FROM chat_turn WHERE created_at < now() - make_interval(days => ?)").param(days).update();
        db.sql("DELETE FROM chat_usage WHERE day < current_date - ?").param(days).update();
        if (turns > 0) {
            log.info("Đã xóa {} lượt chat cũ hơn {} ngày", turns, days);
        }
    }
}
