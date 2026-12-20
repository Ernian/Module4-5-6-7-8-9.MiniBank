package com.minibank.service;

import com.minibank.dto.TransactionEvent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class TransactionEventConsumer {
    @Value("${kafka.topic.transaction-events:transaction-events}")
    private String transactionEventTopic;
    @Value("${kafka.topic.transaction-events-dlq:transaction-events-dlq}")
    private String dlqTopic;
    private final Consumer<String, String> consumer;
    private final Producer<String, String> dlqProducer;
    private final TransactionEventHandler handler;
    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();
    private final ObjectMapper objectMapper;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private ExecutorService executor;
    private static final Logger log = LoggerFactory.getLogger(
            TransactionEventConsumer.class
    );

    public TransactionEventConsumer(
            ObjectMapper objectMapper,
            Producer<String, String> dlqProducer,
            TransactionEventHandler handler,
            @Value("${kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            @Value("${kafka.group-id.transaction-event:transaction-event}") String groupId
    ) {
        this.objectMapper = objectMapper;
        this.dlqProducer = dlqProducer;
        this.handler = handler;

        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false); // коммит вручную
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        this.consumer = new KafkaConsumer<>(props);
    }

    @PostConstruct
    void start() {
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "transaction-events-consumer");
            t.setDaemon(true);
            return t;
        });
        executor.submit(this::pollLoop);
    }

    @PreDestroy
    void stop() {
        running.set(false);
        executor.shutdown();
        consumer.wakeup();
    }

    private void pollLoop() {
        consumer.subscribe(List.of(transactionEventTopic));
        while (running.get()) {
            try {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
                records.forEach(this::process);
                if (!records.isEmpty()) {
                    consumer.commitSync();
                }
            } catch (WakeupException e) {
                break;
            } catch (Exception e) {
                log.error("Poll loop error", e);
            }
        }
        consumer.close();
    }

    private void process(ConsumerRecord<String, String> record) {
        try {
            TransactionEvent event = objectMapper.readValue(
                    record.value(),
                    TransactionEvent.class
            );
            if (!processedEventIds.add(event.id())) {
                log.warn("Duplicate event {} received — skipping", event.id());
                return;
            }
            handler.handle(event);
        } catch (Exception e) {
            log.error("Failed to process message at partition {} offset {}: {} — sending to DLQ",
                    record.partition(), record.offset(), e.getMessage());
            dlqProducer.send(
                    new ProducerRecord<>(dlqTopic, record.key(), record.value()),
                    (metadata, exception) -> {
                        if (exception != null) {
                            log.error("Failed to send to DLQ", exception);
                        } else {
                            log.info("Message moved to DLQ, partition {}, offset {}",
                                    metadata.partition(), metadata.offset());
                        }
                    });
        }
    }
}
