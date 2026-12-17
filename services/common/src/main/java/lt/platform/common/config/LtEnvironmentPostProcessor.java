package lt.platform.common.config;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * Traduce las variables de entorno que entrega Terraform/Kubernetes a propiedades de Spring:
 * DATABASE_URL (postgresql://usuario:clave@host:5432/base), JWT_*, AWS_*, REDIS_URL y OTEL.
 * Los valores por defecto comunes están en lt-common.properties (menor prioridad).
 */
public class LtEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication app) {
        try {
            env.getPropertySources().addLast(new ResourcePropertySource(new ClassPathResource("lt-common.properties")));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("No se pudo leer lt-common.properties", e);
        }

        Map<String, Object> p = new HashMap<>();
        String db = env.getProperty("DATABASE_URL");
        if (db != null && !db.isBlank()) {
            URI uri = URI.create(db);
            String[] user = uri.getUserInfo().split(":", 2);
            p.put("spring.datasource.url", "jdbc:postgresql://" + uri.getHost() + ":" + uri.getPort() + uri.getPath());
            p.put("spring.datasource.username", user[0]);
            p.put("spring.datasource.password", user.length > 1 ? user[1] : "");
        }
        copy(env, p, "JWT_PUBLIC_KEY", "lt.jwt.public-key");
        copy(env, p, "JWT_ISSUER", "lt.jwt.issuer");
        copy(env, p, "JWT_AUDIENCE", "lt.jwt.audience");
        copy(env, p, "JWT_PRIVATE_KEY", "lt.jwt.private-key");
        copy(env, p, "REDIS_URL", "spring.data.redis.url");
        copy(env, p, "AWS_REGION", "spring.cloud.aws.region.static");
        String endpoint = env.getProperty("AWS_ENDPOINT_URL");
        if (endpoint != null && !endpoint.isBlank()) {
            // Emulador local (LocalStack): credenciales ficticias y acceso a S3 por ruta.
            p.put("spring.cloud.aws.endpoint", endpoint);
            p.put("spring.cloud.aws.credentials.access-key", "test");
            p.put("spring.cloud.aws.credentials.secret-key", "test");
            p.put("spring.cloud.aws.s3.path-style-access-enabled", "true");
        }
        copy(env, p, "CONSUMER_QUEUE", "lt.queue");
        if (!p.isEmpty()) {
            env.getPropertySources().addFirst(new MapPropertySource("ltEnvironment", p));
        }
    }

    private static void copy(ConfigurableEnvironment env, Map<String, Object> target, String from, String to) {
        String v = env.getProperty(from);
        if (v != null && !v.isBlank()) {
            target.put(to, v);
        }
    }
}
