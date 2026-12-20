package com.minibank.service;

import com.minibank.dto.TransactionEvent;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransactionEventPublisher {
    @Value("${kafka.topic.transaction-events:transaction-events}")
    private String topic;
    private final Producer<String, String> producer;
    private final ObjectMapper objectMapper;
    private static final Logger log = LoggerFactory.getLogger(
            TransactionEventPublisher.class
    );

    public TransactionEventPublisher(
            Producer<String, String> producer,
            ObjectMapper objectMapper
    ) {
        this.producer = producer;
        this.objectMapper = objectMapper;
    }

    public void publish(TransactionEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            ProducerRecord<String, String> record =
                    new ProducerRecord<>(topic, json);

            producer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    log.error("Failed to send event {}: {}",
                            event.id(), exception.getMessage());
                } else {
                    log.info("Event {} sent to partition {} at offset {}",
                            event.id(), metadata.partition(), metadata.offset());
                }
            });
        } catch (JacksonException e) {
            throw new IllegalStateException("Event serialization failed", e);
        }
    }
}
