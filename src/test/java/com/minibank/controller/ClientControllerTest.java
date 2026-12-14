package com.minibank.controller;

import com.minibank.dto.ClientDto;
import com.minibank.entity.Client;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Collections;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Test ClientController")
public class ClientControllerTest extends AbstractControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanDb() {
        clientRepository.deleteAll();
    }

    @Test
    @DisplayName("Search client by id test, happy path")
    void test1() throws Exception {
        Client saved = clientRepository.save(
                new Client("TestName", "test@ema.il")
        );

        mockMvc.perform(get("/client/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.name").value(saved.getName()))
                .andExpect(jsonPath("$.email").value(saved.getEmail()));
    }

    @Test
    @DisplayName("Search client by id test, client not found")
    void test2() throws Exception {
        long clientId = 1;

        mockMvc.perform(get("/client/{id}", clientId))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Search all clients test, happy path")
    void test3() throws Exception {
        Client saved1 = clientRepository.save(
                new Client("TestName", "test1@ema.il")
        );

        Client saved2 = clientRepository.save(
                new Client("TestName", "test2@ema.il")
        );

        mockMvc.perform(get("/client"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].email",
                        containsInAnyOrder(saved1.getEmail(), saved2.getEmail())));
    }

    @Test
    @DisplayName("Client registration test, happy path")
    void test4() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "TestName",
                "test@ema.il",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(clientDto.name()))
                .andExpect(jsonPath("$.email").value(clientDto.email()))
                .andExpect(jsonPath("$.accounts").isEmpty());

        assertTrue(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, empty name")
    void test5() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "",
                "test@ema.il",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, blank name")
    void test6() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "    ",
                "test@ema.il",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, too short name")
    void test7() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "A",
                "test@ema.il",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, empty email")
    void test8() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "TestName",
                "",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, blank email")
    void test9() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "TestName",
                "     ",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, invalid email")
    void test10() throws Exception {
        ClientDto clientDto = new ClientDto(
                null,
                "TestName",
                "invalid-email",
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isBadRequest());

        assertFalse(clientRepository.existsClientByEmail(clientDto.email()));
    }

    @Test
    @DisplayName("Client registration test, client with email already exist")
    void test11() throws Exception {
        String email = "test@ema.il";
        clientRepository.save(new Client("TestName", email));

        ClientDto clientDto = new ClientDto(
                null,
                "TestName",
                email,
                Collections.emptyList()
        );

        mockMvc.perform(post("/client")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(clientDto)))
                .andExpect(status().isConflict());
    }
}
