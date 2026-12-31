package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
class GradingTest {

    @Autowired MockMvc mvc;
    @Autowired Users users;
    @Autowired FrameworkQueries framework;
    @Autowired Grading grading;

    private ResultActions call(String name, String role, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(user(name).roles(role)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions admin(MockHttpServletRequestBuilder request, String body) throws Exception {
        return call("admin", "ADMIN", request, body);
    }

    private long staff(String name) {
        return users.create(name, "mat-khau-thu-1", "Người thử " + name, "STAFF");
    }

    private FrameworkQueries.Grade first(long id) {
        return framework.overview(id).grades().getFirst();
    }

    @Test
    void notAssessedIsNotZeroAndEveryScoreIsSigned() throws Exception {
        long id = staff("cham.diem");
        var before = first(id);
        assertNull(before.points());
        var url = "/api/admin/staff/" + id + "/scores/" + before.criterionId();

        admin(put(url), "{\"points\":0}").andExpect(status().isNoContent());
        var zero = first(id);
        assertEquals(0, zero.points());
        assertEquals("Quản trị", zero.scoredBy());
        assertNotNull(zero.scoredAt());

        admin(put(url), "{\"points\":" + (before.maxPoints() + 1) + "}").andExpect(status().is(422));
        admin(put(url), "{\"points\":-1}").andExpect(status().is(422));
        admin(put(url), "{\"points\":null}").andExpect(status().isNoContent());
        assertNull(first(id).points());
    }

    @Test
    void assignSubmitReturnResubmitApprove() throws Exception {
        long id = staff("lam.viec");
        staff("nguoi.khac");
        var target = first(id);
        admin(post("/api/admin/staff/" + id + "/tasks"),
                "{\"criterionId\":%d,\"description\":\"Nộp chứng nhận\",\"points\":2,\"dueDate\":\"2030-01-31\"}".formatted(target.criterionId()))
                .andExpect(status().isCreated());
        long task = framework.overview(id).tasks().getFirst().id();
        var submit = put("/api/tasks/" + task + "/evidence");

        call("nguoi.khac", "STAFF", submit, "{\"url\":\"https://example.test/a\"}").andExpect(status().isNotFound());
        for (var bad : new String[] {"javascript:alert(1)", "file:///etc/passwd", "khong phai link", "https:abc"}) {
            call("lam.viec", "STAFF", submit, "{\"url\":\"%s\"}".formatted(bad)).andExpect(status().is(422));
        }
        call("lam.viec", "STAFF", submit, "{\"url\":\"https://example.test/a\"}").andExpect(status().isNoContent());
        assertEquals("WAITING", framework.overview(id).tasks().getFirst().status());
        assertEquals(1, grading.queue().stream().filter(w -> w.userId() == id).count());

        var seen = "{\"evidenceUrl\":\"https://example.test/a\",\"note\":\"Mờ quá\"}";
        admin(post("/api/admin/tasks/" + task + "/return"), seen).andExpect(status().isNoContent());
        assertEquals("Mờ quá", framework.overview(id).tasks().getFirst().reviewNote());
        assertNull(first(id).points());

        call("lam.viec", "STAFF", submit, "{\"url\":\"https://example.test/b\"}").andExpect(status().isNoContent());
        var approve = post("/api/admin/tasks/" + task + "/approve");
        // Quản trị còn nhìn link cũ thì không duyệt nhầm link mới.
        admin(approve, seen).andExpect(status().isConflict());
        admin(approve, "{\"evidenceUrl\":\"https://example.test/b\"}").andExpect(status().isNoContent());
        admin(approve, "{\"evidenceUrl\":\"https://example.test/b\"}").andExpect(status().isConflict());

        var overview = framework.overview(id);
        assertEquals(2, overview.grades().getFirst().points());
        assertEquals("Quản trị", overview.done().getFirst().reviewedBy());
        assertNotNull(overview.done().getFirst().reviewedAt());
        assertEquals(0, overview.tasks().size());
        call("lam.viec", "STAFF", submit, "{\"url\":\"https://example.test/c\"}").andExpect(status().isNotFound());
        admin(delete("/api/admin/tasks/" + task), "").andExpect(status().isNotFound());
    }

    @Test
    void staffCannotScoreAssignOrApprove() throws Exception {
        long id = staff("khong.duoc");
        long criterion = first(id).criterionId();
        for (var request : new MockHttpServletRequestBuilder[] {
                put("/api/admin/staff/" + id + "/scores/" + criterion), post("/api/admin/staff/" + id + "/tasks"),
                post("/api/admin/tasks/1/approve"), delete("/api/admin/tasks/1")}) {
            call("khong.duoc", "STAFF", request, "{\"points\":1}").andExpect(status().isForbidden());
        }
        assertNull(first(id).points());
    }

    @Test
    void onlyStaffAndCurrentCriteriaCanBeScored() throws Exception {
        long admin = users.find("admin").orElseThrow().id();
        long id = staff("sai.cho");
        admin(put("/api/admin/staff/" + admin + "/scores/" + first(id).criterionId()), "{\"points\":1}").andExpect(status().isNotFound());
        admin(put("/api/admin/staff/" + id + "/scores/999999"), "{\"points\":1}").andExpect(status().isNotFound());
    }
}
