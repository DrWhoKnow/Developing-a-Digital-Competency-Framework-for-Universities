package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class KnowledgeTest {

    @Autowired MockMvc mvc;
    @Autowired Knowledge knowledge;
    @Autowired Drafts drafts;
    @MockitoBean Gemini gemini;

    private Knowledge.Criterion criterion(String name) {
        return knowledge.content().criteria().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void contentIsSharedAcrossGroupsSurvivesPublishingAndReachesTheChatbot() throws Exception {
        var device = criterion("Bảo vệ thiết bị");
        // Ba nhóm cùng khung: mỗi tiêu chí chung chỉ hiện một lần.
        assertEquals(21, knowledge.content().criteria().size());
        assertEquals(3, device.groups().size());
        knowledge.saveNote(device.key(), "Khóa máy và cập nhật", "Bật khóa màn hình tự động");
        knowledge.addFaq("Khi nào chấm điểm?", "Chấm vào tháng 6");

        var draft = drafts.open(1);
        var areas = draft.areas().stream().map(a -> a.code().equals("at")
                ? new Drafts.DraftArea(a.code(), "An toàn số", a.icon(), a.group(), a.criteria()) : a).toList();
        drafts.publish(1, drafts.save(1, draft.revision(), areas, draft.levels()).revision());
        assertEquals("Bật khóa màn hình tự động", criterion("Bảo vệ thiết bị").guidance());

        when(gemini.isConfigured()).thenReturn(true);
        when(gemini.reply(any(), any(), any(), any())).thenReturn("{\"text\":\"Ổn\",\"view\":\"none\"}");
        mvc.perform(post("/api/chat").with(user("thao")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"?\",\"history\":[]}")).andExpect(status().isOk());
        var instruction = ArgumentCaptor.forClass(String.class);
        Mockito.verify(gemini).reply(any(), instruction.capture(), any(), any());
        assertTrue(instruction.getValue().contains("\"howToImprove\":\"Bật khóa màn hình tự động\""));
        assertTrue(instruction.getValue().contains("Chấm vào tháng 6"));

        knowledge.saveNote(device.key(), " ", "");
        assertEquals("", criterion("Bảo vệ thiết bị").guidance());
        assertFalse(knowledge.notes(1).containsKey("Bảo vệ thiết bị"));
        assertThrows(ResponseStatusException.class, () -> knowledge.saveNote("khong-co", "a", "b"));
    }

    @Test
    void onlyAdminsManageContent() throws Exception {
        var faq = """
                {"question":"Hỏi?","answer":"Đáp"}""";
        for (var request : List.of(get("/api/admin/knowledge"), post("/api/admin/knowledge/faqs"),
                put("/api/admin/knowledge/faqs/1"), delete("/api/admin/knowledge/faqs/1"), put("/api/admin/knowledge/criteria/x"))) {
            mvc.perform(request.with(user("thao").roles("STAFF")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(faq))
                    .andExpect(status().isForbidden());
        }
        var admin = user("admin").roles("ADMIN");
        mvc.perform(post("/api/admin/knowledge/faqs").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(faq))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(post("/api/admin/knowledge/faqs").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"\",\"answer\":\"a\"}")).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/knowledge/faqs/999999").with(admin).with(csrf()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Câu hỏi không còn nữa"));
    }
}
