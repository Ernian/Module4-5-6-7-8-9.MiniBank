package com.minibank;

import com.minibank.dto.TransactionEvent;
import com.minibank.entity.TransactionType;
import com.minibank.service.TransactionEventHandler;
import com.minibank.service.TransactionEventPublisher;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@Testcontainers
@SpringBootTest
public class KafkaTransactionEventTopicTest {
    @Value("${kafka.topic.transaction-events:transaction-events}")
    private String transactionEventTopic;

    @Value("${kafka.topic.transaction-events-dlq:transaction-events-dlq}")
    private String dlqTopic;

    @Container
    static KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("apache/kafka:4.1.1"));

    @DynamicPropertySource
    static void kafkaProps(DynamicPropertyRegistry registry) {
        registry.add("kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private TransactionEventPublisher publisher;

    @Autowired
    private Producer<String, String> producer;

    @MockitoBean
    private TransactionEventHandler handler;

    @Test
    @DisplayName("Duplicate event: handle event exactly once")
    void test1() {
        TransactionEvent event = new TransactionEvent(
                "uuid",
                1L,
                TransactionType.TRANSFER_IN,
                BigDecimal.ONE,
                1L,
                LocalDateTime.now()
        );

        publisher.publish(event);
        publisher.publish(event);

        ArgumentCaptor<TransactionEvent> eventCaptor =
                ArgumentCaptor.forClass(TransactionEvent.class);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                verify(handler, times(1))
                        .handle(any(TransactionEvent.class)));

        verify(handler).handle(eventCaptor.capture());
        assertEquals("uuid", eventCaptor.getValue().id());
    }

    @Test
    @DisplayName("Invalid event json send to DLQ")
    void test2() {
        String invalidJson = "invalid-json";
        producer.send(new ProducerRecord<>(transactionEventTopic, invalidJson));

        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "dlq-inspector");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (Consumer<String, String> inspector = new KafkaConsumer<>(props)) {
            inspector.subscribe(List.of(dlqTopic));
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
                ConsumerRecords<String, String> dlqRecords =
                        inspector.poll(Duration.ofMillis(500));

                assertThat(dlqRecords.count()).isGreaterThanOrEqualTo(1);

                assertThat(dlqRecords.iterator().next().value())
                        .isEqualTo(invalidJson);
            });
        }
    }
}
