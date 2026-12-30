package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class GroupTest {

    @Autowired MockMvc mvc;
    @Autowired Groups groups;
    @Autowired Drafts drafts;
    @Autowired Reports reports;
    @Autowired FrameworkQueries framework;
    @Autowired Users users;

    /** Sửa lĩnh vực "An toàn" trong bản nháp của một nhóm rồi ban hành. */
    private void publish(long group, UnaryOperator<List<Drafts.Item>> safety) {
        var d = drafts.open(group);
        var saved = drafts.save(group, d.revision(), d.areas().stream().map(a -> a.code().equals("at")
                ? new Drafts.DraftArea(a.code(), a.name(), a.icon(), a.group(), safety.apply(new ArrayList<>(a.criteria()))) : a)
                .toList(), d.levels());
        drafts.publish(group, saved.revision());
    }

    private int points(long user, String name) {
        return framework.overview(user).areas().stream().flatMap(a -> a.criteria().stream())
                .filter(c -> c.name().equals(name)).findFirst().orElseThrow().points();
    }

    @Test
    void eachGroupKeepsItsOwnFrameworkAndMovingKeepsSharedScores() {
        long thao = users.find("thao").orElseThrow().id();
        var before = framework.overview(thao);
        long other = groups.create("Thư viện", Groups.DEFAULT);
        // Nhóm mới: bỏ "Bảo vệ môi trường..." (3 điểm, thao đang có đủ), hạ "Bảo vệ thiết bị" 5→3, thêm 5 điểm riêng.
        publish(other, items -> {
            var device = items.get(0);
            items.set(0, new Drafts.Item(device.originId(), device.name(), 3));
            var env = items.stream().filter(i -> i.name().startsWith("Bảo vệ môi trường")).findFirst().orElseThrow();
            items.remove(env);
            items.add(new Drafts.Item(null, "Quản lý kho tài liệu số", env.maxPoints() + 2));
            return items;
        });
        assertEquals("1.0", framework.current(Groups.DEFAULT, null).version());
        assertEquals("1.1", framework.current(other, null).version());
        assertEquals(before, framework.overview(thao));

        groups.move(thao, other);
        assertEquals(3, points(thao, "Bảo vệ thiết bị"));
        assertEquals(72 - 3 - 2, framework.overview(thao).score());
        assertEquals(0, points(thao, "Quản lý kho tài liệu số"));
        assertEquals(before.tasks().size(), framework.overview(thao).tasks().size());
        assertEquals(List.of(thao), reports.dashboard(other).staff().stream().map(Reports.Staff::id).toList());

        // Chuyển về: lấy lại đủ, kể cả điểm bị hạ và tiêu chí nhóm kia không có.
        groups.move(thao, Groups.DEFAULT);
        assertEquals(before, framework.overview(thao));
    }

    @Test
    void scoresSurviveAPublishWhileAwayAndSameNameMeansSharedCriterion() {
        long thao = users.find("thao").orElseThrow().id();
        long empty = groups.create("Khảo thí", null);
        var d = drafts.open(empty);
        assertEquals(0, d.areas().size());
        var saved = drafts.save(empty, 0, List.of(new Drafts.DraftArea(null, "Chung", "globe", "base",
                List.of(new Drafts.Item(null, "bảo vệ thiết bị", 100)))), d.levels());
        drafts.publish(empty, saved.revision());
        groups.move(thao, empty);
        assertEquals(5, framework.overview(thao).score()); // trùng tên là tiêu chí chung
        assertEquals(0, framework.overview(thao).tasks().size());

        publish(Groups.DEFAULT, items -> {
            var device = items.get(0);
            items.set(0, new Drafts.Item(device.originId(), "Bảo vệ máy và thiết bị", 5));
            return items;
        });
        groups.move(thao, Groups.DEFAULT);
        assertEquals(72, framework.overview(thao).score());
        assertEquals(3, framework.overview(thao).tasks().size());
    }

    @Test
    void groupRulesAndAccess() throws Exception {
        long thao = users.find("thao").orElseThrow().id();
        assertThrows(ResponseStatusException.class, () -> groups.hide(Groups.DEFAULT));
        long id = groups.create("Tạm", null);
        groups.move(thao, id);
        assertThrows(ResponseStatusException.class, () -> groups.hide(id));
        mvc.perform(put("/api/admin/staff/{id}/group?group=1", thao).with(user("thao").roles("STAFF")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/staff/{id}/group?group=1", thao).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        groups.hide(id);
        mvc.perform(get("/api/framework?group=" + id).with(user("thao").roles("STAFF"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/me").with(user("thao"))).andExpect(jsonPath("$.group").value(1));
        mvc.perform(get("/api/groups").with(user("thao").roles("STAFF"))).andExpect(jsonPath("$[0].name").value("Hành chính chung"));
        // Để cuối: lỗi trùng tên làm hỏng giao dịch của test.
        assertThrows(ResponseStatusException.class, () -> groups.create("đào tạo", null));
    }
}
