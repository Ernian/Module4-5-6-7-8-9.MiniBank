package com.minibank.controller;

import com.minibank.config.ConfigProperties;
import com.minibank.dto.TransferRequest;
import com.minibank.entity.Account;
import com.minibank.entity.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import com.minibank.service.BankService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Test TransferController")
public class TransferControllerTest extends AbstractControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @MockitoSpyBean
    private BankService bankService;

    @Autowired
    ConfigProperties properties;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoSpyBean
    private TransactionRepository transactionRepositorySpy;

    private Account senderAccount;
    private BigDecimal senderBalance;
    private Account recipientAccount;
    private final BigDecimal recipientBalance = BigDecimal.ZERO;

    @BeforeEach
    void init() {
        clientRepository.deleteAll();
        accountRepository.deleteAll();
        transactionRepository.deleteAll();

        senderBalance = properties.getThresholdBigTransfer().add(BigDecimal.TEN);

        Client senderClient = clientRepository.save(
                new Client("TestName", "test1@ema.il")
        );

        Client recipientClient = clientRepository.save(
                new Client("TestName", "test2@ema.il")
        );

        senderAccount = accountRepository.save(
                new Account(senderClient, "ACC-01", senderBalance)
        );

        recipientAccount = accountRepository.save(
                new Account(recipientClient, "ACC-02", recipientBalance)
        );
    }

    @Test
    @DisplayName("Transfer test, happy path")
    void test1() throws Exception {
        BigDecimal amount = BigDecimal.ONE;

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                recipientAccount.getId(),
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.fromAccountId").value(senderAccount.getId()))
                .andExpect(jsonPath("$.toAccountId").value(recipientAccount.getId()));

        senderAccount = accountRepository.findById(senderAccount.getId())
                .orElseThrow();
        recipientAccount = accountRepository.findById(recipientAccount.getId())
                .orElseThrow();

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance.subtract(amount)));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance.add(amount)));
        assertEquals(2, transactionRepository.count());
        verify(bankService, never()).doSomeThingOnBigTransfer();
    }

    @Test
    @DisplayName("Transfer test, negative amount")
    void test2() throws Exception {
        BigDecimal amount = new BigDecimal(-1);

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                recipientAccount.getId(),
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isBadRequest());

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Transfer test, zero amount")
    void test3() throws Exception {
        BigDecimal amount = BigDecimal.ZERO;

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                recipientAccount.getId(),
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isBadRequest());

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Transfer test, sender not exist")
    void test4() throws Exception {
        BigDecimal amount = BigDecimal.ZERO;

        TransferRequest transferRequest = new TransferRequest(
                Long.MAX_VALUE,
                recipientAccount.getId(),
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isBadRequest());

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Transfer test, recipient not exist")
    void test5() throws Exception {
        BigDecimal amount = BigDecimal.ZERO;

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                Long.MAX_VALUE,
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isBadRequest());

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Transfer test, check big transfer processing")
    void test6() throws Exception {
        BigDecimal thresholdBigTransfer = properties.getThresholdBigTransfer();
        BigDecimal amount = thresholdBigTransfer.add(BigDecimal.ONE);

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                recipientAccount.getId(),
                amount
        );

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.fromAccountId").value(senderAccount.getId()))
                .andExpect(jsonPath("$.toAccountId").value(recipientAccount.getId()));

        senderAccount = accountRepository.findById(senderAccount.getId())
                .orElseThrow();
        recipientAccount = accountRepository.findById(recipientAccount.getId())
                .orElseThrow();

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance.subtract(amount)));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance.add(amount)));
        assertEquals(2, transactionRepository.count());
        verify(bankService, times(1)).doSomeThingOnBigTransfer();
    }

    @Test
    @DisplayName("Transfer test, exception inside transaction, rollback")
    void test7() throws Exception {
        BigDecimal amount = BigDecimal.ONE;

        TransferRequest transferRequest = new TransferRequest(
                senderAccount.getId(),
                recipientAccount.getId(),
                amount
        );

        doThrow(new RuntimeException("Exception inside transaction"))
                .when(transactionRepositorySpy)
                .save(argThat(t -> t.getAmount().signum() > 0));

        mockMvc.perform(post("/transfer")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(transferRequest)))
                .andExpect(status().isInternalServerError());

        senderAccount = accountRepository.findById(senderAccount.getId())
                .orElseThrow();
        recipientAccount = accountRepository.findById(recipientAccount.getId())
                .orElseThrow();

        assertEquals(0, senderAccount.getBalance().compareTo(senderBalance));
        assertEquals(0, recipientAccount.getBalance().compareTo(recipientBalance));
        assertEquals(0, transactionRepository.count());
    }
}
