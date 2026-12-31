package vn.edu.competency;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Phiên đang mở của tài khoản vừa bị khóa hoặc đã đổi mật khẩu ở nơi khác thì bị cắt ngay. */
class SessionGuard extends OncePerRequestFilter {

    static final String VERSION = "sessionVersion";

    private final Users users;

    SessionGuard(Users users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            var account = users.find(auth.getName());
            var session = request.getSession(false);
            var version = session == null ? null : session.getAttribute(VERSION);
            if (account.isPresent() && (!account.get().active()
                    || version != null && !version.equals(account.get().sessionVersion()))) {
                if (session != null) {
                    session.invalidate();
                }
                SecurityContextHolder.clearContext(); // phần sau trả 401 như chưa đăng nhập
            }
        }
        chain.doFilter(request, response);
    }
}
