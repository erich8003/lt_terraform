package lt.platform.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Cada servicio vuelve a validar el JWT (firma RS256, iss, aud, exp) aunque el gateway ya lo hizo
 * (defensa en profundidad). Las rutas públicas se declaran en lt.security.public-paths.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    JwtDecoder jwtDecoder(@Value("${lt.jwt.public-key}") String publicKeyPem,
                          @Value("${lt.jwt.issuer:lt-auth}") String issuer,
                          @Value("${lt.jwt.audience:lt-api}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(JwtKeys.publicKey(publicKeyPem)).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer), audienceValidator(audience)));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        return jwt -> {
            List<String> aud = jwt.getAudience();
            if (aud != null && aud.contains(audience)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Audiencia inválida", null));
        };
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtDecoder decoder, ObjectMapper mapper,
                                    @Value("${lt.security.public-paths:}") List<String> publicPaths) throws Exception {
        AuthenticationEntryPoint entry = (req, res, ex) -> write(mapper, res, HttpStatus.UNAUTHORIZED, "Token inválido o ausente");
        AccessDeniedHandler denied = (req, res, ex) -> write(mapper, res, HttpStatus.FORBIDDEN, "No autorizado");

        http.csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> {
                    a.requestMatchers("/livez", "/readyz", "/metrics", "/error").permitAll();
                    publicPaths.stream().filter(p -> !p.isBlank()).forEach(p -> a.requestMatchers(p).permitAll());
                    a.anyRequest().authenticated();
                })
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.decoder(decoder).jwtAuthenticationConverter(converter()))
                        .authenticationEntryPoint(entry))
                .exceptionHandling(e -> e.authenticationEntryPoint(entry).accessDeniedHandler(denied));
        return http.build();
    }

    static JwtAuthenticationConverter converter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            return role == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
        });
        return c;
    }

    private static void write(ObjectMapper mapper, jakarta.servlet.http.HttpServletResponse res,
                              HttpStatus status, String message) throws java.io.IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), Map.of("message", message));
    }
}
