package com.minibank.controller;

import com.minibank.dto.AccountDto;
import com.minibank.entity.Account;
import com.minibank.entity.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Test AccountController")
public class AccountControllerTest extends AbstractControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanDb() {
        clientRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    @DisplayName("Search account by id test, happy path")
    void test1() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );
        String accountNumber = "ACC-01";

        Account saved = accountRepository.save(
                new Account(client, accountNumber, BigDecimal.ZERO)
        );

        MvcResult result = mockMvc.perform(get("/account/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.accountNumber").value(saved.getAccountNumber()))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        AccountDto response = objectMapper.readValue(body, AccountDto.class);

        assertEquals(0, saved.getBalance().compareTo(response.balance()));
    }

    @Test
    @DisplayName("Search account by id test, account not found")
    void test2() throws Exception {
        long id = 1;

        mockMvc.perform(get("/account/{id}", id))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Account opening test, happy path")
    void test3() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );

        AccountDto accountDto = new AccountDto(
                null,
                client.getId(),
                "ACC-01",
                BigDecimal.ZERO
        );

        MvcResult result = mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.clientId").value(client.getId()))
                .andExpect(jsonPath("$.accountNumber").value(accountDto.accountNumber()))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        AccountDto response = objectMapper.readValue(body, AccountDto.class);

        assertEquals(0, accountDto.balance().compareTo(response.balance()));
        assertTrue(accountRepository.existsById(response.id()));
    }

    @Test
    @DisplayName("Account opening test, client not found")
    void test4() throws Exception {
        String accountNumber = "ACC-01";
        AccountDto accountDto = new AccountDto(
                null,
                1L,
                accountNumber,
                BigDecimal.ZERO
        );

        mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isBadRequest());

        assertFalse(accountRepository.existsByAccountNumber(accountNumber));
    }

    @Test
    @DisplayName("Account opening test, empty account number")
    void test5() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );
        String accountNumber = "";
        AccountDto accountDto = new AccountDto(
                null,
                client.getId(),
                accountNumber,
                BigDecimal.ZERO
        );

        mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isBadRequest());

        assertFalse(accountRepository.existsByAccountNumber(accountNumber));
    }

    @Test
    @DisplayName("Account opening test, blank account number")
    void test6() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );
        String accountNumber = "   ";
        AccountDto accountDto = new AccountDto(
                null,
                client.getId(),
                accountNumber,
                BigDecimal.ZERO
        );

        mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isBadRequest());

        assertFalse(accountRepository.existsByAccountNumber(accountNumber));
    }

    @Test
    @DisplayName("Account opening test, too long account number")
    void test7() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );

        String accountNumber = "ACC-1".repeat(7);

        AccountDto accountDto = new AccountDto(
                null,
                client.getId(),
                accountNumber,
                BigDecimal.ZERO
        );

        mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isBadRequest());

        assertFalse(accountRepository.existsByAccountNumber(accountNumber));
    }

    @Test
    @DisplayName("Account opening test, account number already exist")
    void test8() throws Exception {
        Client client = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );
        String accountNumber = "ACC-1";
        accountRepository.save(new Account(client, accountNumber, BigDecimal.ZERO));

        AccountDto accountDto = new AccountDto(
                null,
                client.getId(),
                accountNumber,
                BigDecimal.ZERO
        );

        mockMvc.perform(post("/account")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(accountDto)))
                .andExpect(status().isConflict());
    }
}
