package com.minibank.dto;

import com.minibank.entity.Transaction;
import com.minibank.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionEvent(
        String id,
        Long transactionId,
        TransactionType type,
        BigDecimal amount,
        Long accountId,
        LocalDateTime timestamp
) {
    public static TransactionEvent fromTransaction(Transaction transaction) {
        return new TransactionEvent(
                UUID.randomUUID().toString(),
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getAccount().getId(),
                transaction.getTimestamp()
        );
    }
}
