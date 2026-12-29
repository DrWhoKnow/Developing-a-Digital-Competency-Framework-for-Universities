package vn.edu.competency;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class ApiController {

    record Me(String username, String fullName, String role) {}
    record Overview(int score, List<FrameworkQueries.Area> areas, List<FrameworkQueries.Level> levels, List<FrameworkQueries.Task> tasks) {}
    record NewUser(
            @NotBlank @Pattern(regexp = "[a-z0-9._-]{3,50}") String username,
            @NotBlank @Size(min = 8, max = 64) String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = "ADMIN|STAFF") String role) {}

    private final Users users;
    private final FrameworkQueries framework;

    ApiController(Users users, FrameworkQueries framework) {
        this.users = users;
        this.framework = framework;
    }

    private Users.Account account(Principal principal) {
        return users.find(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @GetMapping("/me")
    Me me(Principal principal) {
        var a = account(principal);
        return new Me(a.username(), a.fullName(), a.role());
    }

    @GetMapping("/framework")
    FrameworkQueries.Framework framework() {
        return framework.current(null);
    }

    /** Chỉ trả dữ liệu của người đang đăng nhập: không nhận mã người dùng từ trình duyệt. */
    @GetMapping("/overview")
    Overview overview(Principal principal) {
        var id = account(principal).id();
        var f = framework.current(id);
        int score = f.areas().stream().flatMap(a -> a.criteria().stream()).mapToInt(FrameworkQueries.Criterion::points).sum();
        return new Overview(score, f.areas(), f.levels(), framework.openTasks(id));
    }

    @PostMapping("/admin/users")
    @ResponseStatus(HttpStatus.CREATED)
    void createUser(@Valid @RequestBody NewUser user) {
        try {
            users.create(user.username(), user.password(), user.fullName(), user.role());
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên đăng nhập đã tồn tại");
        }
    }
}
