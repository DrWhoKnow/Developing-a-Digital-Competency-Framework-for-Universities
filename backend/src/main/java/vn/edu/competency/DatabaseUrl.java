package vn.edu.competency;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Nhiều nơi đưa web lên mạng (EthioDeploy, Render, Railway) cấp database bằng một biến
 * DATABASE_URL dạng postgres://user:pass@host:port/db. JDBC không đọc được dạng này.
 */
final class DatabaseUrl {

    private DatabaseUrl() {
    }

    /** Trả về cấu hình datasource; rỗng nếu chuỗi không phải địa chỉ PostgreSQL. */
    static Map<String, String> parse(String url) {
        Map<String, String> settings = new HashMap<>();
        if (url == null) {
            return settings;
        }
        int start = url.indexOf("://");
        String scheme = start < 0 ? "" : url.substring(0, start);
        if (!scheme.equals("postgres") && !scheme.equals("postgresql")) {
            return settings;
        }
        String rest = url.substring(start + 3);
        // Mật khẩu có thể chứa '@' chưa mã hóa, nên lấy '@' cuối cùng.
        int at = rest.lastIndexOf('@');
        if (at >= 0) {
            String[] user = rest.substring(0, at).split(":", 2);
            settings.put("spring.datasource.username", decode(user[0]));
            if (user.length == 2) {
                settings.put("spring.datasource.password", decode(user[1]));
            }
        }
        settings.put("spring.datasource.url", "jdbc:postgresql://" + rest.substring(at + 1));
        return settings;
    }

    private static String decode(String part) {
        // URLDecoder coi '+' là dấu cách, còn trong phần tài khoản của URL thì không.
        return URLDecoder.decode(part.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
