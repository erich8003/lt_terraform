package lt.platform.auth.adapter.out.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.interfaces.RSAPrivateKey;
import java.util.Date;
import lt.platform.auth.application.port.TokenIssuer;
import lt.platform.auth.domain.Credential;
import lt.platform.common.security.JwtKeys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Emite JWT RS256 con iss, aud, sub, role y exp. La clave privada solo existe en este servicio. */
@Component
class JwtTokenIssuer implements TokenIssuer {
    private final RSAPrivateKey key;
    private final String issuer;
    private final String audience;
    private final long ttl;

    JwtTokenIssuer(@Value("${lt.jwt.private-key}") String privateKeyPem,
                   @Value("${lt.jwt.issuer:lt-auth}") String issuer,
                   @Value("${lt.jwt.audience:lt-api}") String audience,
                   @Value("${lt.token-ttl-seconds:900}") long ttl) {
        this.key = JwtKeys.privateKey(privateKeyPem);
        this.issuer = issuer;
        this.audience = audience;
        this.ttl = ttl;
    }

    @Override
    public IssuedToken issue(Credential c) {
        long now = System.currentTimeMillis();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer).audience(audience).subject(c.userId().toString())
                .claim("role", c.role().claim()).claim("email", c.email())
                .issueTime(new Date(now)).expirationTime(new Date(now + ttl * 1000)).build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(key));
            return new IssuedToken(jwt.serialize(), ttl);
        } catch (JOSEException e) {
            throw new IllegalStateException("No se pudo firmar el token", e);
        }
    }
}
