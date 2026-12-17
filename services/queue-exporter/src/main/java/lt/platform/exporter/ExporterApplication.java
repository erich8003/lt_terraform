package lt.platform.exporter;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

/** Publica sqs_queue_messages{queue} (profundidad de cada cola y su DLQ) para las alarmas de acumulación. */
@SpringBootApplication
@EnableScheduling
public class ExporterApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExporterApplication.class, args);
    }
}

@Component
class QueueDepthCollector {
    private static final Logger log = LoggerFactory.getLogger(QueueDepthCollector.class);
    private final SqsAsyncClient sqs;
    private final MeterRegistry registry;
    private final Map<String, AtomicInteger> depth = new ConcurrentHashMap<>();

    QueueDepthCollector(SqsAsyncClient sqs, MeterRegistry registry) {
        this.sqs = sqs;
        this.registry = registry;
    }

    @Scheduled(fixedDelay = 15000)
    void collect() {
        try {
            for (String url : sqs.listQueues().join().queueUrls()) {
                String name = url.substring(url.lastIndexOf('/') + 1);
                int n = Integer.parseInt(sqs.getQueueAttributes(b -> b.queueUrl(url)
                        .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES))
                        .join().attributes().getOrDefault(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "0"));
                depth.computeIfAbsent(name, q -> {
                    AtomicInteger g = new AtomicInteger();
                    Gauge.builder("sqs.queue.messages", g, AtomicInteger::get).tag("queue", q).register(registry);
                    return g;
                }).set(n);
            }
        } catch (Exception e) {
            log.warn("No se pudo leer SQS: {}", e.getClass().getSimpleName());
        }
    }
}
