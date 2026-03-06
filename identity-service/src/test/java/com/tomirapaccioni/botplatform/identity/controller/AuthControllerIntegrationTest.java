package com.tomirapaccioni.botplatform.identity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.infrastructure.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void register_whenValid_returns201AndTokens() throws Exception {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail("newuser@test.com");
        request.setPassword("password123");
        request.setName("New User");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").exists())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.email").value("newuser@test.com"));
    }

    @Test
    void register_whenEmailExistsAndVerified_returns400() throws Exception {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail("dupuser@test.com");
        request.setPassword("password123");
        request.setName("Dup User");

        MvcResult first = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationToken").exists())
                .andReturn();
        String verificationToken = objectMapper.readTree(first.getResponse().getContentAsString()).get("verificationToken").asText();

        mockMvc.perform(get("/api/auth/verify-email").param("token", verificationToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_whenInvalidCredentials_returns401() throws Exception {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail("nonexistent@test.com");
        request.setPassword("wrong");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void verifyEmail_withInvalidToken_returns400() throws Exception {
        mockMvc.perform(get("/api/auth/verify-email").param("token", "invalid-token"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void checkEmail_whenNotRegistered_returnsAvailable() throws Exception {
        mockMvc.perform(get("/api/auth/check-email").param("email", "unknown@test.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(false))
                .andExpect(jsonPath("$.emailVerified").value(false));
    }

    @Test
    void checkEmail_afterRegister_returnsRegisteredUnverified() throws Exception {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail("checkme@test.com");
        request.setPassword("password123");
        request.setName("Check Me");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/auth/check-email").param("email", "checkme@test.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(true))
                .andExpect(jsonPath("$.emailVerified").value(false));
    }

    @Test
    void removeUnverified_whenUnverified_deletesAndAllowsReregister() throws Exception {
        RegisterRequestDTO request = new RegisterRequestDTO();
        request.setEmail("todelete@test.com");
        request.setPassword("password123");
        request.setName("To Delete");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/remove-unverified")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailRequestDTO("todelete@test.com"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/check-email").param("email", "todelete@test.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(false));
    }
}
