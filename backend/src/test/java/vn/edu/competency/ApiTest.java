package vn.edu.competency;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
class ApiTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Database {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17-alpine");
        }
    }

    @Autowired MockMvc mvc;

    @Test
    void anonymousGetsNoData() throws Exception {
        for (var url : new String[] {"/api/me", "/api/framework", "/api/overview"}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void loginChecksPassword() throws Exception {
        mvc.perform(formLogin("/api/login").user("thao").password("thu-nghiem-cv")).andExpect(status().isNoContent());
        mvc.perform(formLogin("/api/login").user("thao").password("sai")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/login").param("username", "thao").param("password", "thu-nghiem-cv"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sampleFrameworkAddsUpTo100(@Autowired FrameworkQueries framework) {
        var total = framework.current(null).areas().stream()
                .flatMap(a -> a.criteria().stream()).mapToInt(FrameworkQueries.Criterion::maxPoints).sum();
        org.junit.jupiter.api.Assertions.assertEquals(100, total);
    }

    @Test
    void overviewShowsOnlyTheCallersScore() throws Exception {
        mvc.perform(get("/api/overview").with(user("thao")))
                .andExpect(jsonPath("$.score").value(72))
                .andExpect(jsonPath("$.tasks.length()").value(3));
        // Tham số lạ trên đường dẫn không đổi được người được xem.
        mvc.perform(get("/api/overview?userId=2&username=thao").with(user("moi")))
                .andExpect(jsonPath("$.score").value(0))
                .andExpect(jsonPath("$.tasks.length()").value(0));
    }

    @Test
    void onlyAdminCreatesUsers() throws Exception {
        var body = """
                {"username":"an.le","password":"mat-khau-thu","fullName":"Lê An","role":"STAFF"}""";
        mvc.perform(post("/api/admin/users").with(user("thao").roles("STAFF")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/users").with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/users").with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }
}
