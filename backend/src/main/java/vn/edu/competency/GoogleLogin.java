package vn.edu.competency;

import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import tools.jackson.databind.ObjectMapper;

/** Bật đăng nhập Google khi app.google.client-file trỏ tới tệp JSON tải từ Google Cloud Console. */
@Configuration
@ConditionalOnExpression("!'${app.google.client-file:}'.isBlank()")
class GoogleLogin {

    @Bean
    ClientRegistrationRepository clientRegistrations(@org.springframework.beans.factory.annotation.Value("${app.google.client-file}") Path file) {
        var web = new ObjectMapper().readTree(file.toFile()).path("web");
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(web.path("client_id").asString())
                .clientSecret(web.path("client_secret").asString())
                .build());
    }
}
