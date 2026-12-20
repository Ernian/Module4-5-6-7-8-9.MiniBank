package com.minibank.service;

import com.minibank.dto.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class TransactionEventHandler {
    private static final Logger log = LoggerFactory.getLogger(
            TransactionEventHandler.class
    );

    public void handle(TransactionEvent event) {
        log.info("Notification sent: transfer of: {},type: {}, account id: {}, event id: {}",
                event.amount(), event.type(), event.accountId(), event.id());
    }
}
