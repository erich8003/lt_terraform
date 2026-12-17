package lt.platform.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class JwtValidationTest {
    static KeyPair pair;
    static NimbusJwtDecoder decoder;

    @BeforeAll
    static void setUp() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        pair = g.generateKeyPair();
        decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) pair.getPublic()).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("lt-auth"), SecurityConfig.audienceValidator("lt-api")));
    }

    static String token(String iss, String aud, long expiresInMs, java.security.PrivateKey key) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(iss).audience(aud).subject("u-1")
                .claim("role", "admin").expirationTime(new Date(System.currentTimeMillis() + expiresInMs)).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private boolean accepts(String t) {
        try {
            decoder.decode(t);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Test
    void aceptaTokenValido() throws Exception {
        Jwt jwt = decoder.decode(token("lt-auth", "lt-api", 60_000, pair.getPrivate()));
        assertThat(jwt.getSubject()).isEqualTo("u-1");
    }

    @Test
    void rechazaTokenExpirado() throws Exception {
        assertThat(accepts(token("lt-auth", "lt-api", -120_000, pair.getPrivate()))).isFalse();
    }

    @Test
    void rechazaEmisorOAudienciaIncorrectos() throws Exception {
        assertThat(accepts(token("otro", "lt-api", 60_000, pair.getPrivate()))).isFalse();
        assertThat(accepts(token("lt-auth", "otra", 60_000, pair.getPrivate()))).isFalse();
    }

    @Test
    void rechazaFirmaDeOtraClave() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        assertThat(accepts(token("lt-auth", "lt-api", 60_000, g.generateKeyPair().getPrivate()))).isFalse();
    }

    @Test
    void leeClavesPem() throws Exception {
        String pub = "-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder().encodeToString(pair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        String priv = "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";
        RSAPrivateKey k = JwtKeys.privateKey(priv);
        assertThat(JwtKeys.publicKey(pub)).isEqualTo(pair.getPublic());
        assertThat(JwtKeys.publicFrom(k)).isEqualTo(pair.getPublic());
    }
}
