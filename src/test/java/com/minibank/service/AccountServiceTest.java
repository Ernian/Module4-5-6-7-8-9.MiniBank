package com.minibank.service;

import com.minibank.dto.AccountDto;
import com.minibank.entity.Account;
import com.minibank.entity.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {
    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ClientRepository clientRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    @DisplayName("Test findById method, happy path")
    void test1() {
        Long accountId = 1L;
        Client client = new Client("TestName", "test@ema.il");
        Account account = new Account(client, "AC1", BigDecimal.ZERO);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        AccountDto dto = accountService.findById(accountId);

        assertEquals(account.getAccountNumber(), dto.accountNumber());
        assertEquals(account.getBalance(), dto.balance());
        verify(accountRepository).findById(accountId);
    }

    @Test
    @DisplayName("Test findById method, account doesn't exist")
    void test2() {
        Long id = 1L;
        when(accountRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> accountService.findById(id)
        );
    }

    @Test
    @DisplayName("Test openAccount method, happy path")
    void test3() {
        AccountDto accountDto = new AccountDto(
                null,
                1L,
                "AC1",
                BigDecimal.ZERO
        );
        Client client = new Client();
        Account account = new Account(
                client,
                accountDto.accountNumber(),
                accountDto.balance());

        when(clientRepository.findById(accountDto.clientId())).thenReturn(Optional.of(client));
        when(accountRepository.save(any())).thenReturn(account);

        AccountDto openedAccount = accountService.openAccount(accountDto);

        assertEquals(accountDto.accountNumber(), openedAccount.accountNumber());
        assertEquals(accountDto.balance(), openedAccount.balance());
    }

    @Test
    @DisplayName("Test openAccount method, client not found")
    void test4() {
        AccountDto accountDto = new AccountDto(
                null,
                1L,
                "AC1",
                BigDecimal.ZERO
        );

        when(clientRepository.findById(accountDto.clientId())).thenReturn(Optional.empty());
        assertThrows(
                EntityNotFoundException.class,
                () -> accountService.openAccount(accountDto)
        );
    }

    @Test
    @DisplayName("Test withoutSynchronizedDeposit method, race condition")
    void test5() {
        int transfersCount = 10_000;
        int threadsCount = 60;
        BigDecimal expectedBalance = new BigDecimal(threadsCount * transfersCount);
        List<Thread> threads = new ArrayList<>(threadsCount);
        Client client = new Client();
        Account account = new Account(
                client,
                "ACC-1",
                BigDecimal.ZERO
        );

        Runnable task = () -> {
            for (int i = 0; i < transfersCount; i++) {
                accountService.withoutSynchronizedDeposit(
                        account,
                        BigDecimal.ONE
                );
            }
        };

        for (int i = 0; i < threadsCount; i++) {
            Thread thread = new Thread(task);
            thread.start();
            threads.add(thread);
        }

        threads.forEach(thread -> {
            try {
                thread.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });

        assertNotEquals(expectedBalance,account.getBalance());
    }

    @Test
    @DisplayName("Test synchronizedDeposit method, without lost updates")
    void test6() {
        int transfersCount = 10_000;
        int threadsCount = 60;
        BigDecimal expectedBalance = new BigDecimal(threadsCount * transfersCount);
        List<Thread> threads = new ArrayList<>(threadsCount);
        Client client = new Client();
        Account account = new Account(
                client,
                "ACC-1",
                BigDecimal.ZERO
        );

        Runnable task = () -> {
            for (int i = 0; i < transfersCount; i++) {
                accountService.synchronizedDeposit(
                        account,
                        BigDecimal.ONE
                );
            }
        };

        for (int i = 0; i < threadsCount; i++) {
            Thread thread = new Thread(task);
            thread.start();
            threads.add(thread);
        }

        threads.forEach(thread -> {
            try {
                thread.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });

        assertEquals(expectedBalance,account.getBalance());
    }
}
