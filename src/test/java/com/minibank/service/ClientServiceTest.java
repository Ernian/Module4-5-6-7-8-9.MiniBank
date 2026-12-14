package com.minibank.service;

import com.minibank.dto.ClientDto;
import com.minibank.entity.Client;
import com.minibank.repository.ClientRepository;
import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ClientServiceTest {
    @Mock
    private ClientRepository clientRepository;

    @InjectMocks
    private ClientService clientService;

    @Test
    @DisplayName("Test findById method, happy path")
    void test1() {
        Long id = 1L;
        Client client = new Client("TestName", "test@ema.il");
        when(clientRepository.findById(id)).thenReturn(Optional.of(client));

        ClientDto dto = clientService.findById(id);

        assertEquals(client.getName(), dto.name());
        assertEquals(client.getEmail(), dto.email());
        verify(clientRepository).findById(id);
    }

    @Test
    @DisplayName("Test findById method, client not found")
    void test2() {
        Long id = 1L;
        when(clientRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> clientService.findById(id)
        );
    }

    @Test
    @DisplayName("Test registerClient method, happy path")
    void test3() {
        ClientDto dto = new ClientDto(
                null,
                "TestName",
                "test@ema.il",
                Collections.emptyList());

        Client client = new Client(dto.name(), dto.email());

        when(clientRepository.existsClientByEmail(dto.email())).thenReturn(false);
        when(clientRepository.save(ClientDto.toEntity(dto))).thenReturn(client);

        ClientDto registeredClient = clientService.registerClient(dto);

        assertEquals(dto.name(), registeredClient.name());
        assertEquals(dto.email(), registeredClient.email());
    }

    @Test
    @DisplayName("Test registerClient method, client already exist")
    void test4() {
        ClientDto dto = new ClientDto(
                null,
                "TestName",
                "test@ema.il",
                Collections.emptyList());

        when(clientRepository.existsClientByEmail(dto.email())).thenReturn(true);

        assertThrows(
                EntityExistsException.class,
                () -> clientService.registerClient(dto)
        );
    }
}
