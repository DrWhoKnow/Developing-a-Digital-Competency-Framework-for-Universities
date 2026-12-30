package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Gemini được thay bằng bản giả: kiểm phần máy chủ tự làm với dữ liệu gửi đi và câu trả lời nhận về. */
@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
class ChatTest {

    @Autowired MockMvc mvc;
    @MockitoBean Gemini gemini;
    @Autowired JdbcClient db;

    @BeforeEach
    void configured() {
        when(gemini.isConfigured()).thenReturn(true);
    }

    private ResultActions ask(String reply) throws Exception {
        when(gemini.reply(any(), any(), any(), any())).thenReturn(reply);
        return mvc.perform(post("/api/chat").with(user("thao")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Điểm của tôi?\",\"history\":[]}"));
    }

    @Test
    void savesTurnsForTheAskerAndShowsAdminsUnansweredOnesWithoutNames() throws Exception {
        db.sql("DELETE FROM chat_turn").update();
        var thao = user("thao").roles("STAFF");
        var other = user("moi").roles("STAFF");
        ask("{\"text\":\"72 điểm\",\"view\":\"ladder\",\"answered\":true}").andExpect(jsonPath("$.id").isNumber());
        ask("{\"text\":\"Chưa có thông tin\",\"view\":\"none\",\"answered\":false}");
        mvc.perform(get("/api/chat").with(thao)).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].view").value("ladder"));
        mvc.perform(get("/api/chat").with(other)).andExpect(jsonPath("$.length()").value(0));
        long first = db.sql("SELECT min(id) FROM chat_turn").query(Long.class).single();
        var no = "{\"helpful\":false}";
        mvc.perform(put("/api/chat/" + first + "/rating").with(other).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(no))
                .andExpect(status().isNotFound());
        var admin = user("admin").roles("ADMIN");
        mvc.perform(get("/api/admin/chat/unanswered").with(thao)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/chat/unanswered").with(admin)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(put("/api/chat/" + first + "/rating").with(thao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(no))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/chat/new").with(thao).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/chat").with(thao)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/admin/chat/unanswered").with(admin)).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].unhelpful").value(true))
                .andExpect(jsonPath("$[0].username").doesNotExist()).andExpect(jsonPath("$[0].userId").doesNotExist());
    }

    @Test
    void adminCanTurnOffPickTheModelAndCapDailyQuestions() throws Exception {
        db.sql("DELETE FROM chat_usage").update();
        var admin = user("admin").roles("ADMIN");
        var thao = user("thao").roles("STAFF");
        var url = "/api/admin/chat/settings";
        mvc.perform(get(url).with(thao)).andExpect(status().isForbidden());
        mvc.perform(put(url).with(thao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(setting(true, 9)))
                .andExpect(status().isForbidden());
        for (var bad : new String[] {setting(true, 0), "{\"enabled\":true,\"model\":\"khac\",\"dailyLimit\":5}"}) {
            mvc.perform(put(url).with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
        try {
            save(true, 1);
            var reply = "{\"text\":\"Ổn\",\"view\":\"none\"}";
            ask("hỏng").andExpect(status().isBadGateway()); // lỗi thì không tính lượt
            ask(reply).andExpect(status().isOk());
            ask(reply).andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.message").value("Bạn đã dùng hết 1 câu hỏi cho hôm nay."));
            Mockito.verify(gemini, Mockito.atLeastOnce()).reply(eq("gemini-3.5-flash"), any(), any(), any());
            save(false, 1);
            ask(reply).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Chatbot đang tắt"));
            mvc.perform(get("/api/me").with(thao)).andExpect(jsonPath("$.chatEnabled").value(false));
        } finally {
            db.sql("UPDATE chat_setting SET enabled = true, model = NULL, daily_limit = 30").update();
            db.sql("DELETE FROM chat_usage").update();
        }
    }

    private static String setting(boolean enabled, int limit) {
        return "{\"enabled\":%s,\"model\":\"gemini-3.5-flash\",\"dailyLimit\":%d}".formatted(enabled, limit);
    }

    private void save(boolean enabled, int limit) throws Exception {
        mvc.perform(put("/api/admin/chat/settings").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(setting(enabled, limit))).andExpect(status().isNoContent());
    }

    @Test
    void sendsTotalsButNoNameAndKeepsOnlyRealTargets() throws Exception {
        ask("{\"text\":\"Ổn\",\"view\":\"area\",\"area\":\"at\",\"next\":[\"A?\",\"B?\",\"C?\"]}")
                .andExpect(jsonPath("$.target.view").value("area"))
                .andExpect(jsonPath("$.target.area").value("at"))
                .andExpect(jsonPath("$.next.length()").value(2));
        var instruction = ArgumentCaptor.forClass(String.class);
        Mockito.verify(gemini).reply(any(), instruction.capture(), any(), any());
        assertTrue(instruction.getValue().contains("\"score\":72"));
        assertTrue(instruction.getValue().contains("\"pointsNeeded\":8"));
        assertFalse(instruction.getValue().contains("Phương Thảo"));

        ask("{\"text\":\"Ổn\",\"view\":\"area\",\"area\":\"khong-co\"}").andExpect(jsonPath("$.target").isEmpty());
        ask("{\"text\":\"Ổn\",\"view\":\"none\"}").andExpect(jsonPath("$.target").isEmpty());
        ask("{\"text\":\"Gồm: • A • B\",\"view\":\"none\"}").andExpect(jsonPath("$.text").value("Gồm:\n• A\n• B"));
        ask("không phải JSON").andExpect(status().isBadGateway());
    }
}
