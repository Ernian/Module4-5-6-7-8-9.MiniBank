package com.minibank.service;

import com.minibank.config.ConfigProperties;
import com.minibank.dto.TransactionEvent;
import com.minibank.dto.TransferRequest;
import com.minibank.dto.TransferResponse;
import com.minibank.entity.Account;
import com.minibank.entity.Transaction;
import com.minibank.entity.TransactionType;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class BankService {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final ConfigProperties properties;
    private final TransactionEventPublisher publisher;

    public BankService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            ConfigProperties properties,
            TransactionEventPublisher publisher
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.properties = properties;
        this.publisher = publisher;
    }

    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        Account fromAccount = getAccountById(request.fromAccountId());
        Account toAccount = getAccountById(request.toAccountId());

        BigDecimal fromBalance = fromAccount.getBalance();
        BigDecimal toBalance = toAccount.getBalance();
        BigDecimal amount = request.amount();

        if (fromBalance.compareTo(amount) < 0) {
            throw new IllegalStateException(String.format(
                    "Insufficient funds on account %d: balance %s, requested %s",
                    request.fromAccountId(), fromBalance, amount));
        }

        if (amount.compareTo(properties.getThresholdBigTransfer()) > 0) {
            doSomeThingOnBigTransfer();
        }

        fromAccount.setBalance(fromBalance.subtract(amount));
        toAccount.setBalance(toBalance.add(amount));

        Transaction transactionOut = new Transaction(
                fromAccount,
                amount.negate(),
                TransactionType.TRANSFER_OUT
        );

        Transaction transactionIn = new Transaction(
                toAccount,
                amount,
                TransactionType.TRANSFER_IN
        );

        accountRepository.save(fromAccount);
        accountRepository.save(toAccount);
        Transaction savedTransactionIn = transactionRepository.save(transactionOut);
        Transaction savedTransactionOut = transactionRepository.save(transactionIn);

        publisher.publish(TransactionEvent.fromTransaction(savedTransactionIn));
        publisher.publish(TransactionEvent.fromTransaction(savedTransactionOut));

        return new TransferResponse(
                true,
                request.fromAccountId(),
                request.toAccountId(),
                amount,
                LocalDateTime.now().toString()
        );
    }

    public void doSomeThingOnBigTransfer() {
        System.out.println("=========\nBig transfer\n=========");
    }

    private Account getAccountById(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        String.format("Account with id %d not found", id)
                ));
    }
}
