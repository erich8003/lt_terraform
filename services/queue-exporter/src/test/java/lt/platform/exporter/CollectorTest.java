package lt.platform.exporter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import java.util.concurrent.CompletableFuture;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesResponse;
import software.amazon.awssdk.services.sqs.model.ListQueuesResponse;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

class CollectorTest {
    @Test
    @SuppressWarnings("unchecked")
    void publicaLaProfundidadPorCola() {
        SqsAsyncClient sqs = mock(SqsAsyncClient.class);
        when(sqs.listQueues()).thenReturn(CompletableFuture.completedFuture(ListQueuesResponse.builder()
                .queueUrls("http://x/000000000000/payment-q", "http://x/000000000000/payment-q-dlq").build()));
        when(sqs.getQueueAttributes(ArgumentMatchers.<Consumer<GetQueueAttributesRequest.Builder>>any()))
                .thenReturn(CompletableFuture.completedFuture(GetQueueAttributesResponse.builder()
                        .attributes(Map.of(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "7")).build()));
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        new QueueDepthCollector(sqs, registry).collect();
        assertThat(registry.get("sqs.queue.messages").tag("queue", "payment-q-dlq").gauge().value()).isEqualTo(7.0);
        assertThat(registry.find("sqs.queue.messages").gauges()).hasSize(2);
    }
}
