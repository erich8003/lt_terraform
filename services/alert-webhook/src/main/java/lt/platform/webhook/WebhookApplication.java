package lt.platform.webhook;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receptor de alertas: Alertmanager envía aquí cada alarma y se registra en el log del pod
 * (el "operador" la consulta con kubectl logs). Es la notificación local exigida por FR-021.
 */
@SpringBootApplication
@RestController
public class WebhookApplication {
    private static final Logger log = LoggerFactory.getLogger(WebhookApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(WebhookApplication.class, args);
    }

    @PostMapping("/")
    @ResponseStatus(HttpStatus.OK)
    @SuppressWarnings("unchecked")
    void receive(@RequestBody Map<String, Object> payload) {
        List<Map<String, Object>> alerts = (List<Map<String, Object>>) payload.getOrDefault("alerts", List.of());
        for (Map<String, Object> a : alerts) {
            Map<String, String> labels = (Map<String, String>) a.getOrDefault("labels", Map.of());
            Map<String, String> notes = (Map<String, String>) a.getOrDefault("annotations", Map.of());
            log.warn("ALERTA estado={} nombre={} severidad={} resumen={}", a.get("status"),
                    labels.get("alertname"), labels.get("severity"), notes.get("summary"));
        }
    }
}
