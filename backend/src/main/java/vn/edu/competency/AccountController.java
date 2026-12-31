package vn.edu.competency;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Tài khoản: quản trị tạo, khóa, đặt lại mật khẩu (/api/admin/**); ai cũng tự đổi mật khẩu của mình. */
@RestController
class AccountController {

    static final int MIN_PASSWORD = 10;

    record NewUser(
            @NotBlank @Pattern(regexp = "[a-z0-9._-]{3,50}") String username,
            @NotNull String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = "ADMIN|STAFF") String role,
            @Email @Size(max = 200) String email, // bỏ trống: không đăng nhập bằng Google
            Long group) {} // bỏ trống: nhóm mặc định
    record PasswordIn(@NotNull String password) {}
    record OwnPasswordIn(@NotNull String current, @NotNull String password) {}
    record ActiveIn(@NotNull Boolean active) {}

    private final Users users;
    private final Groups groups;
    private final LoginThrottle throttle;

    AccountController(Users users, Groups groups, LoginThrottle throttle) {
        this.users = users;
        this.groups = groups;
        this.throttle = throttle;
    }

    @GetMapping("/api/admin/users")
    List<Users.Listed> list() {
        return users.list();
    }

    @PostMapping("/api/admin/users")
    @Transactional
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody NewUser user) {
        checkPassword(user.password(), user.username());
        try {
            long id = users.create(user.username(), user.password(), user.fullName().strip(), user.role());
            if (user.group() != null && user.role().equals("STAFF")) {
                users.setGroup(id, groups.require(user.group()));
            }
            if (user.email() != null && !user.email().isBlank()) {
                users.linkEmail(user.username(), user.email());
            }
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên đăng nhập hoặc email đã được dùng");
        }
    }

    @PutMapping("/api/admin/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@PathVariable long id, @Valid @RequestBody PasswordIn in, Principal principal) {
        var account = require(id);
        // Của mình thì đổi ở "Đổi mật khẩu": phải nhập mật khẩu cũ, và không bị đăng xuất.
        if (account.username().equals(principal.getName())) {
            throw invalid("Đổi mật khẩu của chính bạn ở mục Đổi mật khẩu");
        }
        checkPassword(in.password(), account.username());
        users.setPassword(id, in.password());
        throttle.clear(account.username());
    }

    @PutMapping("/api/admin/users/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setActive(@PathVariable long id, @Valid @RequestBody ActiveIn in, Principal principal) {
        var account = require(id);
        // Nhờ vậy luôn còn ít nhất một quản trị viên vào được.
        if (!in.active() && account.username().equals(principal.getName())) {
            throw invalid("Không tự khóa tài khoản của mình được");
        }
        users.setActive(id, in.active());
    }

    @PutMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeOwn(@Valid @RequestBody OwnPasswordIn in, Principal principal, HttpSession session) {
        var account = users.find(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        // Người ngồi vào máy đang mở sẵn cũng không dò được mật khẩu cũ.
        if (!throttle.attempt(account.username())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Nhập sai quá nhiều lần. Thử lại sau 15 phút.");
        }
        if (!users.matches(in.current(), account)) {
            throw invalid("Mật khẩu hiện tại không đúng");
        }
        throttle.clear(account.username());
        checkPassword(in.password(), account.username());
        if (in.password().equals(in.current())) {
            throw invalid("Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        // Phiên đang dùng giữ lại, các phiên khác hết hiệu lực.
        session.setAttribute(SessionGuard.VERSION, users.setPassword(account.id(), in.password()));
    }

    /** Gửi kèm lý do để màn hình nói được vì sao không làm được. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> reason(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
    }

    private Users.Account require(long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không có tài khoản này"));
    }

    private static void checkPassword(String password, String username) {
        if (password.length() < MIN_PASSWORD) {
            throw invalid("Mật khẩu cần ít nhất " + MIN_PASSWORD + " ký tự");
        }
        // BCrypt chỉ nhận tối đa 72 byte; chữ có dấu chiếm nhiều byte hơn.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalid("Mật khẩu quá dài");
        }
        if (password.isBlank() || password.equalsIgnoreCase(username)) {
            throw invalid("Mật khẩu không được trống hay trùng tên đăng nhập");
        }
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }
}
