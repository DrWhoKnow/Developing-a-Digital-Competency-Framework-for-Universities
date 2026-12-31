package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
class AccountTest {

    @Autowired MockMvc mvc;
    @Autowired Users users;

    private ResultActions login(String name, String password) throws Exception {
        return mvc.perform(post("/api/login").with(csrf()).param("username", name).param("password", password));
    }

    private MockHttpSession session(String name, String password) throws Exception {
        return (MockHttpSession) login(name, password).andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long create(String name) throws Exception {
        asAdmin(post("/api/admin/users"), """
                {"username":"%s","password":"mat-khau-tam-1","fullName":"Người thử","role":"STAFF"}""".formatted(name))
                .andExpect(status().isCreated());
        return users.find(name).orElseThrow().id();
    }

    private ResultActions changeOwn(MockHttpSession session, String current, String next) throws Exception {
        return mvc.perform(put("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"current":"%s","password":"%s"}""".formatted(current, next)));
    }

    @Test
    void newStaffLogsInAndChangesPassword() throws Exception {
        create("tk.moi");
        var here = session("tk.moi", "mat-khau-tam-1");
        var elsewhere = session("tk.moi", "mat-khau-tam-1");

        changeOwn(here, "sai-roi-nhe", "mat-khau-moi-2").andExpect(status().is(422));
        changeOwn(here, "mat-khau-tam-1", "ngan").andExpect(status().is(422));
        changeOwn(here, "mat-khau-tam-1", "mat-khau-moi-2").andExpect(status().isNoContent());

        mvc.perform(get("/api/me").session(here)).andExpect(status().isOk());
        mvc.perform(get("/api/me").session(elsewhere)).andExpect(status().isUnauthorized());
        login("tk.moi", "mat-khau-tam-1").andExpect(status().isUnauthorized());
        login("tk.moi", "mat-khau-moi-2").andExpect(status().isNoContent());
    }

    @Test
    void lockedAccountIsShutOut() throws Exception {
        long id = create("tk.khoa");
        var open = session("tk.khoa", "mat-khau-tam-1");

        asAdmin(put("/api/admin/users/" + id + "/active"), "{\"active\":false}").andExpect(status().isNoContent());
        mvc.perform(get("/api/overview").session(open)).andExpect(status().isUnauthorized());
        login("tk.khoa", "mat-khau-tam-1").andExpect(status().isUnauthorized());

        asAdmin(put("/api/admin/users/" + id + "/active"), "{\"active\":true}").andExpect(status().isNoContent());
        login("tk.khoa", "mat-khau-tam-1").andExpect(status().isNoContent());
    }

    @Test
    void adminResetsPasswordButNotTheirOwnAndCannotLockThemselves() throws Exception {
        long id = create("tk.quen");
        var open = session("tk.quen", "mat-khau-tam-1");
        asAdmin(put("/api/admin/users/" + id + "/password"), "{\"password\":\"dat-lai-mat-khau\"}").andExpect(status().isNoContent());
        mvc.perform(get("/api/me").session(open)).andExpect(status().isUnauthorized());
        login("tk.quen", "dat-lai-mat-khau").andExpect(status().isNoContent());

        long admin = users.find("admin").orElseThrow().id();
        asAdmin(put("/api/admin/users/" + admin + "/active"), "{\"active\":false}").andExpect(status().is(422));
        asAdmin(put("/api/admin/users/" + admin + "/password"), "{\"password\":\"dat-lai-mat-khau\"}").andExpect(status().is(422));
        asAdmin(get("/api/admin/users"), "").andExpect(jsonPath("$[0].role").value("ADMIN"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void staffCannotManageAccounts() throws Exception {
        mvc.perform(get("/api/admin/users").with(user("thao").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/users/1/active").with(user("thao").roles("STAFF")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isForbidden());
    }

    @Test
    void repeatedWrongPasswordsAreBlockedEvenForTheRightOne() throws Exception {
        long id = create("tk.do");
        for (int i = 0; i < LoginThrottle.LIMIT; i++) {
            login("tk.do", "sai").andExpect(status().isUnauthorized());
        }
        login("tk.do", "mat-khau-tam-1").andExpect(status().isTooManyRequests());
        // Tên không tồn tại cũng bị chặn y hệt.
        for (int i = 0; i < LoginThrottle.LIMIT; i++) {
            login("khong.co", "sai").andExpect(status().isUnauthorized());
        }
        login("khong.co", "sai").andExpect(status().isTooManyRequests());
        // Quản trị đặt lại mật khẩu là gỡ chặn.
        asAdmin(put("/api/admin/users/" + id + "/password"), "{\"password\":\"dat-lai-mat-khau\"}").andExpect(status().isNoContent());
        login("tk.do", "dat-lai-mat-khau").andExpect(status().isNoContent());
    }

    @Test
    void blockEndsAfterFifteenMinutes() {
        var now = new Instant[] {Instant.parse("2026-01-01T00:00:00Z")};
        var throttle = new LoginThrottle(new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return now[0]; }
        });
        for (int i = 0; i < LoginThrottle.LIMIT; i++) {
            assertTrue(throttle.attempt("a"));
        }
        now[0] = now[0].plus(LoginThrottle.BLOCK).minusSeconds(1);
        assertFalse(throttle.attempt("a"));
        now[0] = now[0].plusSeconds(2);
        assertTrue(throttle.attempt("a"));
    }
}
