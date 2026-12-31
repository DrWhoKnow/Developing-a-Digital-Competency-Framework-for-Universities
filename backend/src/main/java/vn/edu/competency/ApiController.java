package vn.edu.competency;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class ApiController {

    record Me(String username, String fullName, String role, String chatbot, boolean chatEnabled, long group) {} // chatbot: null khi chưa cấu hình

    private final Users users;
    private final Groups groups;
    private final FrameworkQueries framework;
    private final Gemini gemini;
    private final ObjectProvider<ClientRegistrationRepository> google;

    private final ChatSettings chatSettings;

    ApiController(Users users, Groups groups, FrameworkQueries framework, ObjectProvider<ClientRegistrationRepository> google, Gemini gemini,
                  ChatSettings chatSettings) {
        this.chatSettings = chatSettings;
        this.gemini = gemini;
        this.google = google;
        this.users = users;
        this.groups = groups;
        this.framework = framework;
    }

    private Users.Account account(Principal principal) {
        return users.find(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    /** Màn đăng nhập hỏi để biết có hiện nút Google không. */
    @GetMapping("/login-options")
    Map<String, Boolean> loginOptions() {
        return Map.of("google", google.getIfAvailable() != null);
    }

    @GetMapping("/me")
    Me me(Principal principal) {
        var a = account(principal);
        return new Me(a.username(), a.fullName(), a.role(), gemini.isConfigured() ? "Gemini" : null, chatSettings.get().enabled(), groups.of(a.id()));
    }

    @GetMapping("/framework")
    FrameworkQueries.Framework framework(@RequestParam(required = false) Long group, Principal principal) {
        // Không chọn nhóm thì trả khung của nhóm mình. Nội dung khung ai đăng nhập cũng xem được.
        long id = group != null ? groups.require(group) : groups.of(account(principal).id());
        return framework.current(id, null);
    }

    @GetMapping("/groups")
    List<Groups.Group> groups() {
        return groups.list();
    }

    /** Chỉ trả dữ liệu của người đang đăng nhập: không nhận mã người dùng từ trình duyệt. */
    @GetMapping("/overview")
    FrameworkQueries.Overview overview(Principal principal) {
        return framework.overview(account(principal).id());
    }

}
