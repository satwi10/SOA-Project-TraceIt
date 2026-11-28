package com.traceit.auth_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceit.auth_service.dto.LoginRequest;
import com.traceit.auth_service.dto.RegisterRequest;
import com.traceit.auth_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    void testDirectAccessWithoutGatewaySecretRejectedWith403() throws Exception {
        RegisterRequest request = new RegisterRequest("testuser", "test@example.com", "password123", "CUSTOMER");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void testRegisterSuccess() throws Exception {
        RegisterRequest request = new RegisterRequest("newuser", "newuser@example.com", "password123", "CUSTOMER");

        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.email").value("newuser@example.com"))
                .andExpect(jsonPath("$.role").value("ROLE_CUSTOMER"));
    }

    @Test
    void testRegisterValidationFailureReturns400() throws Exception {
        // Missing username and invalid email
        RegisterRequest request = new RegisterRequest("", "invalid-email", "", "CUSTOMER");

        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void testRegisterDuplicateUsernameReturns409() throws Exception {
        RegisterRequest user1 = new RegisterRequest("duplicateuser", "user1@example.com", "password123", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user1)))
                .andExpect(status().isOk());

        RegisterRequest user2 = new RegisterRequest("duplicateuser", "user2@example.com", "password123", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Username already exists"));
    }

    @Test
    void testRegisterDuplicateEmailReturns409() throws Exception {
        RegisterRequest user1 = new RegisterRequest("userone", "same@example.com", "password123", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user1)))
                .andExpect(status().isOk());

        RegisterRequest user2 = new RegisterRequest("usertwo", "same@example.com", "password123", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Email already exists"));
    }

    @Test
    void testAdminSelfRegistrationRejectedReturns400() throws Exception {
        RegisterRequest adminRequest = new RegisterRequest("fakeadmin", "admin@example.com", "password123", "ADMIN");

        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid role specified. Only CUSTOMER or COURIER may be selected."));
    }

    @Test
    void testLoginSuccessReturnsToken() throws Exception {
        RegisterRequest registerReq = new RegisterRequest("loginuser", "login@example.com", "password123", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk());

        LoginRequest loginReq = new LoginRequest("loginuser", "password123");
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
    }

    @Test
    void testLoginWrongPasswordReturns401() throws Exception {
        RegisterRequest registerReq = new RegisterRequest("userpwd", "pwd@example.com", "correctpassword", "CUSTOMER");
        mockMvc.perform(post("/api/auth/register")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk());

        LoginRequest loginReq = new LoginRequest("userpwd", "wrongpassword");
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    @Test
    void testLoginUnknownUserReturns401() throws Exception {
        LoginRequest loginReq = new LoginRequest("nonexistentuser", "password123");
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    @Test
    void testLoginValidationFailureReturns400() throws Exception {
        LoginRequest loginReq = new LoginRequest("", "");
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
