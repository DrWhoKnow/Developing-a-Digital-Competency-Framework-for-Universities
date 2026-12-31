package vn.edu.competency;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/** Google chỉ xác nhận "ai". Được vào hay không và quyền gì do tài khoản trong database quyết định. */
@Component
class GoogleUsers implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final Users users;

    GoogleUsers(Users users) {
        this.users = users;
    }

    Users.Account accountFor(String email, Boolean verified) {
        if (email == null || !Boolean.TRUE.equals(verified)) {
            throw new OAuth2AuthenticationException("email_not_verified");
        }
        return users.findByEmail(email).filter(Users.Account::active).orElseThrow(() -> new OAuth2AuthenticationException("account_not_allowed"));
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        var google = new OidcUserService().loadUser(request);
        var account = accountFor(google.getEmail(), google.getEmailVerified());
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + account.role()));
        // Tên người dùng là tên trong database, để API dùng chung với đăng nhập bằng mật khẩu.
        return new DefaultOidcUser(authorities, google.getIdToken(), google.getUserInfo()) {
            @Override
            public String getName() {
                return account.username();
            }
        };
    }
}
