package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class ChatRetentionTest {

    @Autowired ChatRetention retention;
    @Autowired ChatLog chats;
    @Autowired Users users;
    @Autowired JdbcClient db;

    private long ask(String question, String at) {
        long id = chats.add(users.find("thao").orElseThrow().id(), question, "?", null, null, false);
        db.sql("UPDATE chat_turn SET created_at = " + at + " WHERE id = ?").param(id).update();
        return id;
    }

    @Test
    void turnsOlderThanTheLimitAreDeleted() {
        db.sql("DELETE FROM chat_turn").update();
        ask("cũ", "now() - interval '181 days'");
        ask("còn hạn", "now() - interval '179 days'");
        retention.purge();
        assertEquals(java.util.List.of("còn hạn"), db.sql("SELECT question FROM chat_turn").query(String.class).list());
    }

    /** 23:30 giờ quốc tế đã là sáng hôm sau ở Việt Nam, dù máy chủ chạy theo giờ nào. */
    @Test
    void unansweredDayFollowsVietnamTime() {
        db.sql("DELETE FROM chat_turn").update();
        db.sql("SET LOCAL TIME ZONE 'UTC'").update();
        ask("khuya", "'2026-01-01 23:30+00'");
        assertEquals(LocalDate.of(2026, 1, 2), chats.unanswered().getFirst().day());
    }
}
