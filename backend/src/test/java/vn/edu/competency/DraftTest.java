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
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Mỗi test chạy trong một giao dịch và được hoàn lại, nên khung mẫu 1.0 vẫn nguyên cho test khác. */
@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class DraftTest {

    @Autowired MockMvc mvc;
    @Autowired Drafts drafts;
    @Autowired FrameworkQueries framework;
    @Autowired Users users;
    @Autowired JdbcClient db;

    private Drafts.Draft save(Drafts.Draft d, UnaryOperator<List<Drafts.Item>> safety) {
        return drafts.save(1, d.revision(), d.areas().stream().map(a -> a.code().equals("at")
                ? area(a, a.name(), safety.apply(new ArrayList<>(a.criteria()))) : a).toList(), d.levels());
    }

    private static Drafts.DraftArea area(Drafts.DraftArea a, String name, List<Drafts.Item> criteria) {
        return new Drafts.DraftArea(a.code(), name, a.icon(), a.group(), criteria);
    }

    private static Drafts.Item with(Drafts.Item i, String name, int points) {
        return new Drafts.Item(i.originId(), name, points);
    }

    private FrameworkQueries.Criterion criterion(long user, String name) {
        return framework.current(1, user).areas().stream().flatMap(a -> a.criteria().stream())
                .filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void publishingUnchangedCriteriaKeepsEveryScoreAndTask() {
        long thao = users.find("thao").orElseThrow().id();
        var before = framework.overview(thao);
        // Đổi tên một tiêu chí, không đổi điểm.
        save(drafts.open(1), items -> { items.set(0, with(items.get(0), "Bảo vệ thiết bị và tài khoản", 5)); return items; });
        drafts.publish(1, 1);

        var after = framework.overview(thao);
        assertEquals("1.1", after.version());
        assertEquals(72, after.score());
        assertEquals(before.tasks(), after.tasks());
        assertEquals(5, criterion(thao, "Bảo vệ thiết bị và tài khoản").points());
    }

    @Test
    void publishingMovesCapsAndDropsScoresAsAgreed() {
        long thao = users.find("thao").orElseThrow().id();
        var old = framework.publishedVersions(1).getFirst();
        // An toàn: thiết bị 5→3 (đang 5 điểm), dữ liệu cá nhân 6→12, xóa "môi trường" (đang 3 điểm), thêm mới 1 điểm.
        save(drafts.open(1), i -> List.of(with(i.get(0), i.get(0).name(), 3), with(i.get(1), i.get(1).name(), 12), i.get(2),
                new Drafts.Item(null, "Xác thực hai lớp", 1)));
        var review = drafts.review(1);
        assertEquals(List.of("EDIT", "EDIT", "ADD", "DELETE"), review.changes().stream().map(Drafts.Change::kind).toList());
        drafts.publish(1, review.revision());

        assertEquals(new FrameworkQueries.Criterion("Bảo vệ thiết bị", 3, 3, true), criterion(thao, "Bảo vệ thiết bị"));
        assertEquals(new FrameworkQueries.Criterion("Bảo vệ dữ liệu cá nhân và quyền riêng tư", 2, 12, false),
                criterion(thao, "Bảo vệ dữ liệu cá nhân và quyền riêng tư"));
        assertEquals(0, criterion(thao, "Xác thực hai lớp").points());
        assertEquals(72 - 2 - 3, framework.overview(thao).score());
        assertEquals(3, framework.openTasks(thao).size());
        // Điểm theo bản cũ còn nguyên.
        assertEquals(72, framework.load(old, thao).areas().stream().flatMap(a -> a.criteria().stream())
                .mapToInt(FrameworkQueries.Criterion::points).sum());

        // Lần ban hành sau vẫn nhớ điểm cần xem lại.
        save(drafts.open(1), i -> { i.set(3, with(i.get(3), "Xác thực hai lớp cho email", 1)); return i; });
        drafts.publish(1, 1);
        assertEquals("1.2", framework.current(1, null).version());
        assertEquals(true, criterion(thao, "Bảo vệ thiết bị").needsReview());
    }

    @Test
    void tasksOfDeletedCriteriaAreCountedAndHidden() {
        long thao = users.find("thao").orElseThrow().id();
        save(drafts.open(1), i -> List.of(with(i.get(0), i.get(0).name(), 11), i.get(2), i.get(3))); // bỏ "dữ liệu cá nhân", đang có việc mở
        assertEquals(true, drafts.review(1).droppedTasks() >= 1);
        drafts.publish(1, 1);
        assertEquals(2, framework.openTasks(thao).size());
    }

    @Test
    void areasAndLevelsCanBeAddedRenamedAndDeleted() {
        long thao = users.find("thao").orElseThrow().id();
        var d = drafts.open(1);
        var areas = new ArrayList<Drafts.DraftArea>(d.areas());
        areas.removeIf(a -> a.code().equals("vd")); // 10 điểm, thao đang có 7
        areas.set(0, area(areas.get(0), "Thiết bị số", areas.get(0).criteria()));
        areas.add(new Drafts.DraftArea(null, "Chuyển đổi số", "globe", "base", List.of(new Drafts.Item(null, "Quy trình số", 10))));
        var levels = List.of(new FrameworkQueries.Level("Chưa đạt", 0), new FrameworkQueries.Level("Đạt", 60));
        var saved = drafts.save(1, 0, areas, levels);
        var code = saved.areas().getLast().code();
        assertEquals(true, code.startsWith("lv-"));
        assertEquals(1, drafts.review(1).lostScoreUsers() > 0 ? 1 : 0);
        drafts.publish(1, 1);

        var after = framework.current(1, thao);
        assertEquals(List.of("tb", "tt", "gt", "nd", "at", "nv", code), after.areas().stream().map(FrameworkQueries.Area::code).toList());
        assertEquals("Thiết bị số", after.areas().getFirst().name());
        assertEquals(levels, after.levels());
        assertEquals(72 - 7, framework.overview(thao).score());
        // Mã lĩnh vực đã xóa không được dùng lại.
        var next = drafts.open(1);
        assertStatus(422, () -> drafts.save(1, 0, List.of(new Drafts.DraftArea("vd", "Lại", "globe", "base", List.of())), next.levels()));
        assertStatus(422, () -> drafts.save(1, 0, List.of(next.areas().get(0), next.areas().get(0)), next.levels()));
    }

    @Test
    void renamingOnlyAnAreaCanBePublished() {
        var d = drafts.open(1);
        var areas = new ArrayList<Drafts.DraftArea>(d.areas());
        areas.set(4, area(areas.get(4), "An toàn thông tin", areas.get(4).criteria()));
        drafts.save(1, 0, areas, d.levels());
        drafts.publish(1, 1);
        assertEquals("An toàn thông tin", framework.current(1, null).areas().get(4).name());
    }

    @Test
    void draftIsInvisibleUntilPublishedAndCanBeDiscarded() {
        save(drafts.open(1), i -> i.subList(0, 1));
        assertEquals("1.0", framework.current(1, null).version());
        assertEquals(21, framework.current(1, null).areas().stream().mapToInt(a -> a.criteria().size()).sum());
        assertEquals(1, drafts.open(1).revision()); // mở lại đúng bản đang sửa
        drafts.discard(1, 1);
        assertEquals(true, drafts.find(1).isEmpty());
    }

    @Test
    void badDraftsAreRejected() {
        var d = drafts.open(1);
        assertStatus(422, () -> drafts.publish(1, 0)); // chưa đổi gì
        assertStatus(422, () -> save(d, i -> List.of(i.get(0), with(i.get(0), "Nối trùng tiêu chí cũ", 5))));
        assertStatus(422, () -> save(d, i -> List.of(new Drafts.Item(-1L, "Lạ", 5))));
        assertStatus(422, () -> save(d, i -> List.of(i.get(0), new Drafts.Item(null, " bảo vệ THIẾT BỊ ", 5))));
        assertStatus(422, () -> drafts.save(1, 0, d.areas(),
                List.of(new FrameworkQueries.Level("Chưa đạt", 0), new FrameworkQueries.Level("Khá", 70), new FrameworkQueries.Level("Tốt", 70))));
        save(d, i -> i.subList(0, 3)); // tổng 95
        assertStatus(422, () -> drafts.publish(1, 1));
        assertStatus(409, () -> drafts.publish(1, 0)); // bản nháp đã đổi sau khi xem
        assertStatus(409, () -> save(d, i -> i));
        assertEquals("1.0", framework.current(1, null).version());
    }

    private static void assertStatus(int status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode().value());
    }

    @Test
    void onlyAdminsTouchDrafts() throws Exception {
        var staff = user("thao").roles("STAFF");
        for (var request : List.of(get("/api/admin/versions"), get("/api/admin/versions/1"), post("/api/admin/draft"), put("/api/admin/draft"),
                delete("/api/admin/draft?revision=0"), get("/api/admin/draft/review"), post("/api/admin/draft/publish?revision=0"))) {
            mvc.perform(request.with(staff).with(csrf())).andExpect(status().isForbidden());
        }
        var admin = user("admin").roles("ADMIN");
        mvc.perform(post("/api/admin/draft").with(admin).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value("1.1")).andExpect(jsonPath("$.areas.length()").value(7));
        mvc.perform(put("/api/admin/draft").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"revision":0,"areas":[{"code":"at","criteria":[{"name":"","maxPoints":0}]}],"levels":[{"name":"Đạt","minPoints":0}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/versions").with(admin))
                .andExpect(jsonPath("$.published.length()").value(1)).andExpect(jsonPath("$.draft.revision").value(0));
    }
}
