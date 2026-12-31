package vn.edu.competency;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Chặn dò mật khẩu: sai 5 lần thì tên đăng nhập đó bị chặn 15 phút. Đếm theo tên chứ không theo địa chỉ máy,
 * vì sau proxy địa chỉ máy giả được. Đếm trong bộ nhớ: khởi động lại máy chủ là xóa hết.
 */
@Component
class LoginThrottle {

    static final int LIMIT = 5;
    static final Duration BLOCK = Duration.ofMinutes(15);
    private static final int MAX_NAMES = 50_000;

    private record Tries(int count, Instant until) {}

    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    LoginThrottle() {
        this(Clock.systemUTC());
    }

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Ghi một lần thử trước khi kiểm mật khẩu, để gửi dồn cũng không vượt được; false là đang bị chặn. */
    boolean attempt(String username) {
        var now = clock.instant();
        if (tries.size() >= MAX_NAMES) {
            tries.values().removeIf(t -> now.isAfter(t.until()));
            if (tries.size() >= MAX_NAMES) {
                tries.clear();
            }
        }
        var after = tries.compute(username, (name, old) -> old == null || now.isAfter(old.until())
                ? new Tries(1, now.plus(BLOCK))
                // Lần thứ 5 bắt đầu tính 15 phút; các lần sau không kéo dài thêm.
                : new Tries(Math.min(old.count() + 1, LIMIT + 1), old.count() + 1 == LIMIT ? now.plus(BLOCK) : old.until()));
        return after.count() <= LIMIT;
    }

    /** Đúng mật khẩu, hoặc quản trị đặt lại mật khẩu. */
    void clear(String username) {
        tries.remove(username);
    }
}
