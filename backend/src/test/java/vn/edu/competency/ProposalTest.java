package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class ProposalTest {

    @Autowired MockMvc mvc;
    @Autowired Proposals proposals;
    @Autowired Drafts drafts;
    @Autowired FrameworkQueries framework;
    @Autowired Users users;
    @Autowired Groups groups;
    @Autowired org.springframework.jdbc.core.simple.JdbcClient db;

    private String criterion(String name) {
        return proposals.board().criteria().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow().key();
    }

    private Proposals.Proposal find(long id) {
        return proposals.board().proposals().stream().filter(p -> p.id() == id).findFirst().orElse(null);
    }

    private void rejectSamples() {
        proposals.board().proposals().forEach(p -> proposals.decide(p.id(), "REJECTED"));
    }

    private static Proposals.Content content(String kind, String area, String key, String name, Integer points) {
        return new Proposals.Content(kind, area, key, name, points, "", "", List.of(1L));
    }

    @Test
    void adminEditsEveryFieldOfAProposal() {
        long id = proposals.board().proposals().getFirst().id();
        proposals.update(id, new Proposals.Content("EDIT", "tt", criterion("Bảo vệ thiết bị"), "Tên mới", 7, "Điều 9", "Trích mới", List.of(1L)));
        var p = find(id);
        assertEquals(List.of("EDIT", "tt", "Tên mới", "Điều 9", "Trích mới", "WAITING"),
                List.of(p.kind(), p.areaCode(), p.name(), p.ref(), p.quote(), p.status()));
        assertEquals(7, p.points());
        proposals.delete(id);
        assertEquals(null, find(id));
    }

    @Test
    void approvedProposalsGoIntoTheDraftAndKeepScoresWhenPublished() {
        rejectSamples();
        long thao = users.find("thao").orElseThrow().id();
        proposals.create(content("ADD", "at", null, "Tiêu chí tự thêm", 3));
        proposals.create(content("EDIT", "tt", criterion("Bảo vệ thiết bị"), "Bảo vệ tài khoản", 5)); // đổi tên, chuyển lĩnh vực
        proposals.create(content("DELETE", null, criterion("Bảo vệ môi trường khi dùng thiết bị"), null, null));
        long later = proposals.create(content("EDIT", "vd", criterion("Tư duy tính toán"), "Tư duy số", 3));
        proposals.decide(later, "WAITING");

        proposals.apply(1L);
        var draft = drafts.find(1).orElseThrow();
        assertEquals(98, draft.areas().stream().flatMap(a -> a.criteria().stream()).mapToInt(Drafts.Item::maxPoints).sum());
        assertEquals("1.0", framework.current(1, null).version()); // chưa ban hành thì khung không đổi
        assertStatus(409, () -> proposals.delete(proposals.board().proposals().stream()
                .filter(p -> p.status().equals("APPLIED")).findFirst().orElseThrow().id()));

        // Bù cho đủ 100 rồi ban hành.
        drafts.save(1, draft.revision(), draft.areas().stream().map(a -> new Drafts.DraftArea(a.code(), a.name(), a.icon(), a.group(), a.criteria().stream()
                .map(i -> i.name().equals("Tiêu chí tự thêm") ? new Drafts.Item(null, i.name(), 5) : i).toList())).toList(), draft.levels());
        drafts.publish(1, draft.revision() + 1);

        var moved = framework.current(1, thao).areas().stream().filter(a -> a.code().equals("tt")).findFirst().orElseThrow()
                .criteria().stream().filter(c -> c.name().equals("Bảo vệ tài khoản")).findFirst().orElseThrow();
        assertEquals(5, moved.points());
        // Đề xuất đã ban hành thì biến mất; đề xuất còn chờ trỏ sang tiêu chí của bản mới.
        assertEquals(0, proposals.board().proposals().stream().filter(p -> p.status().equals("APPLIED")).count());
        assertEquals(criterion("Tư duy tính toán"), find(later).key());
    }

    @Test
    void discardingTheDraftReturnsProposals() {
        rejectSamples();
        long id = proposals.create(content("ADD", "at", null, "Tạm", 1));
        proposals.apply(1L);
        var draft = drafts.find(1).orElseThrow();
        assertEquals("APPLIED", find(id).status());
        drafts.discard(1, draft.revision());
        assertEquals("APPROVED", find(id).status());
    }

    @Test
    void badProposalsAreRejectedAndChangeNothing() {
        assertStatus(422, () -> proposals.create(content("ADD", "xx", null, "A", 1)));
        assertStatus(422, () -> proposals.create(content("ADD", "at", null, " ", 1)));
        assertStatus(422, () -> proposals.create(content("DELETE", null, "khong-co", null, null)));
        rejectSamples();
        assertStatus(422, () -> proposals.apply(1L)); // chưa duyệt gì
        long id = proposals.create(content("ADD", "at", null, "Bảo vệ thiết bị", 1)); // trùng tên
        assertStatus(422, () -> proposals.apply(1L));
        assertEquals("APPROVED", find(id).status());
    }

    @Test
    void oneProposalAppliesToManyGroups() {
        rejectSamples();
        long other = groups.create("Thư viện", Groups.DEFAULT);
        long empty = groups.create("Khảo thí", null);
        // Nhóm thiếu lĩnh vực hay tiêu chí thì không chọn được.
        assertStatus(422, () -> proposals.create(new Proposals.Content("ADD", "at", null, "A", 1, "", "", List.of(1L, empty))));
        assertStatus(422, () -> proposals.create(new Proposals.Content("DELETE", null, criterion("Bảo vệ thiết bị"), null, null,
                "", "", List.of(empty))));
        assertStatus(422, () -> proposals.create(new Proposals.Content("ADD", "at", null, "A", 1, "", "", List.of())));

        long add = proposals.create(new Proposals.Content("ADD", "at", null, "Dùng AI an toàn", 4, "", "", List.of(1L, other)));
        long edit = proposals.create(new Proposals.Content("EDIT", "at", criterion("Bảo vệ thiết bị"), "Bảo vệ máy", 3, "", "",
                List.of(other)));
        assertEquals(104, total(1));
        assertEquals(102, total(other));

        assertEquals(List.of(1L), proposals.apply(1L));
        assertEquals("APPROVED", find(add).status()); // còn nhóm kia chờ
        assertEquals(104, total(1)); // tính trên bản nháp
        assertStatus(409, () -> proposals.delete(add));
        assertEquals(List.of(other), proposals.apply(null));
        assertEquals("APPLIED", find(add).status());
        assertEquals("APPLIED", find(edit).status());

        // Thêm cùng một tiêu chí cho hai nhóm thì đó là tiêu chí chung, kể cả sau khi lưu lại bản nháp.
        var a = drafts.find(1).orElseThrow();
        drafts.save(1, a.revision(), new ArrayList<>(a.areas()), a.levels());
        var keys = drafts.find(other).orElseThrow();
        assertEquals(1, db.sql("""
                SELECT count(DISTINCT c.skill_key) FROM criterion c WHERE c.name = 'Dùng AI an toàn'""").query(Integer.class).single());

        drafts.discard(other, keys.revision());
        assertEquals("APPROVED", find(add).status());
        assertStatus(409, () -> proposals.delete(add)); // vẫn còn trong bản nháp của nhóm chung
    }

    @Test
    void publishedGroupDropsOffAndOneFailureChangesNothing() {
        rejectSamples();
        long other = groups.create("Thư viện", Groups.DEFAULT);
        long id = proposals.create(new Proposals.Content("EDIT", "at", criterion("Bảo vệ thiết bị"), "Bảo vệ máy", 5, "", "",
                List.of(1L, other)));
        proposals.apply(1L);
        drafts.publish(1, drafts.find(1).orElseThrow().revision());
        assertEquals(List.of(other), find(id).targets().stream().map(Proposals.Target::group).toList());
    }

    private int total(long group) {
        return proposals.board().totals().stream().filter(t -> t.group() == group).findFirst().orElseThrow().total();
    }

    private static void assertStatus(int status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode().value());
    }

    @Test
    void onlyAdminsManageProposals() throws Exception {
        var body = """
                {"kind":"ADD","areaCode":"at","name":"Thử","points":2,"groups":[1]}""";
        for (var request : List.of(get("/api/admin/proposals"), post("/api/admin/proposals"), put("/api/admin/proposals/1"),
                delete("/api/admin/proposals/1"), post("/api/admin/proposals/1/status"), post("/api/admin/proposals/apply"))) {
            mvc.perform(request.with(user("thao").roles("STAFF")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden());
        }
        var admin = user("admin").roles("ADMIN");
        mvc.perform(post("/api/admin/proposals").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(post("/api/admin/proposals").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"ADD","areaCode":"at","name":"","points":2,"groups":[1]}"""))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.message").value("Nhập tên tiêu chí và điểm"));
    }
}
