package vn.edu.competency;

import org.springframework.beans.factory.ObjectProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ObjectProvider<ClientRegistrationRepository> google,
            GoogleUsers googleUsers, Users users, LoginThrottle throttle) throws Exception {
        if (google.getIfAvailable() != null) {
            http.oauth2Login(o -> o
                    .userInfoEndpoint(u -> u.oidcUserService(googleUsers))
                    .successHandler((request, response, auth) -> {
                        remember(users, auth.getName(), request);
                        response.sendRedirect("/");
                    })
                    .failureHandler((request, response, error) -> response.sendRedirect("/?loi=google")));
        }
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/api/login", "/api/login-options").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()) // tệp giao diện tĩnh, không chứa dữ liệu
                .csrf(c -> c.spa())
                .formLogin(f -> f
                        .loginProcessingUrl("/api/login")
                        .successHandler((request, response, auth) -> {
                            throttle.clear(auth.getName());
                            remember(users, auth.getName(), request);
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        })
                        .failureHandler((request, response, error) -> response.setStatus(HttpStatus.UNAUTHORIZED.value())))
                .logout(l -> l
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        // Chặn dò mật khẩu trước khi kiểm; tên không tồn tại cũng bị đếm như nhau nên không lộ tài khoản nào có thật.
        http.addFilterBefore(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                var name = request.getParameter("username");
                if (request.getMethod().equals("POST") && request.getRequestURI().equals(request.getContextPath() + "/api/login")
                        && name != null && name.length() <= 50 && !throttle.attempt(name.strip())) {
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    return;
                }
                chain.doFilter(request, response);
            }
        }, UsernamePasswordAuthenticationFilter.class);
        http.addFilterBefore(new SessionGuard(users), AuthorizationFilter.class);
        return http.build();
    }

    private static void remember(Users users, String username, HttpServletRequest request) {
        users.find(username).ifPresent(u -> request.getSession().setAttribute(SessionGuard.VERSION, u.sessionVersion()));
    }

    // Khai rõ để cookie phiên luôn có HttpOnly và SameSite, không tùy môi trường chạy.
    // lax: Google chuyển trình duyệt về từ trang khác, cookie strict sẽ không được gửi kèm.
    @Bean
    CookieSerializer sessionCookie(@Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
        var cookie = new DefaultCookieSerializer();
        cookie.setUseHttpOnlyCookie(true);
        cookie.setSameSite("Lax");
        if (secure) {
            cookie.setUseSecureCookie(true); // còn lại: theo việc yêu cầu có đến qua HTTPS không
        }
        return cookie;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(Users users) {
        return username -> users.find(username)
                .map(u -> User.withUsername(u.username()).password(u.passwordHash()).roles(u.role()).disabled(!u.active()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Không có tài khoản này"));
    }
}
