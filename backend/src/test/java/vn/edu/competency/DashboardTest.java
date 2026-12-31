package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
@Transactional
class DashboardTest {

    @Autowired MockMvc mvc;
    @Autowired Reports reports;
    @Autowired FrameworkQueries framework;
    @Autowired JdbcClient db;
    @Autowired Users users;

    private int number(String sql) {
        return db.sql(sql).query(Integer.class).single();
    }

    @Test
    void numbersMatchEveryStaffMembersOwnOverview() {
        var d = reports.dashboard(1);
        assertEquals(number("SELECT count(*) FROM app_user WHERE role = 'STAFF'"), d.staff().size());
        // Người chưa đánh giá không bị xếp vào mức nào, cũng không kéo điểm trung bình xuống.
        long assessed = d.staff().stream().filter(s -> s.scored() > 0).count();
        org.junit.jupiter.api.Assertions.assertTrue(assessed < d.staff().size()); // dữ liệu mẫu có người chưa đánh giá
        assertEquals(assessed, d.levels().stream().mapToInt(Reports.LevelCount::count).sum());
        for (var s : d.staff()) {
            var own = framework.overview(s.id());
            assertEquals(own.score(), s.score(), s.username());
            assertEquals(own.tasks().stream().filter(t -> t.status().equals("WAITING")).count(), s.waiting(), s.username());
        }
        assertEquals(number("SELECT sum(points) FROM score s JOIN app_user u ON u.id = s.user_id WHERE u.role = 'STAFF'"),
                Math.round(d.areas().stream().mapToDouble(Reports.AreaAverage::average).sum() * assessed));
        assertEquals(number("SELECT count(*) FROM task WHERE status = 'OPEN' AND due_date < (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date"),
                d.staff().stream().mapToInt(Reports.Staff::overdue).sum());
    }

    @Test
    void onlyAdminsSeeOtherPeople() throws Exception {
        long thao = users.find("thao").orElseThrow().id();
        long admin = users.find("admin").orElseThrow().id();
        for (var url : new String[] {"/api/admin/overview", "/api/admin/staff/" + thao}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            mvc.perform(get(url).with(user("thao").roles("STAFF"))).andExpect(status().isForbidden());
            mvc.perform(get(url).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        }
        var as = user("admin").roles("ADMIN");
        mvc.perform(get("/api/admin/staff/" + thao).with(as)).andExpect(jsonPath("$.overview.score").value(72));
        mvc.perform(get("/api/admin/staff/" + admin).with(as)).andExpect(status().isNotFound());
        // Không lộ mật khẩu đã băm.
        var body = mvc.perform(get("/api/admin/overview").with(as)).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("{bcrypt}"));
    }
}
