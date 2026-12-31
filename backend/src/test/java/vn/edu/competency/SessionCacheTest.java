package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"app.google.client-file=", "app.dev-google.email=", "app.gemini.key-file="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(ApiTest.Database.class)
class SessionCacheTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;

    /** Phiên nằm trong database nên máy chủ khởi động lại vẫn đọc được. */
    @Test
    void loginSessionIsStoredInTheDatabase() throws Exception {
        var response = mvc.perform(post("/api/login").with(csrf()).param("username", "thao").param("password", "thu-nghiem-cv"))
                .andExpect(status().isNoContent()).andReturn().getResponse();
        var cookie = response.getCookie("SESSION");
        assertTrue(cookie.isHttpOnly());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertEquals(1, db.sql("SELECT count(*) FROM spring_session WHERE principal_name = 'thao'").query(Integer.class).single());
        mvc.perform(get("/api/me").cookie(cookie)).andExpect(status().isOk());
    }

    @Test
    void interfaceFilesAreCachedButCheckedAndApiAnswersAreNot() throws Exception {
        var first = mvc.perform(get("/app.css")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache")).andReturn().getResponse();
        mvc.perform(get("/app.css").header("If-Modified-Since", first.getHeader("Last-Modified")))
                .andExpect(status().isNotModified());
        mvc.perform(get("/api/login-options"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }
}
