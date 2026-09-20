package com.traceit.auth_service.service;

import com.traceit.auth_service.domain.User;
import com.traceit.auth_service.dto.LoginRequest;
import com.traceit.auth_service.dto.RegisterRequest;
import com.traceit.auth_service.repository.UserRepository;
import com.traceit.auth_service.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void register_Success() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("testuser");
        req.setEmail("test@example.com");
        req.setPassword("password123");

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hashedPass");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(1L);
            return u;
        });

        User result = authService.register(req);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("testuser", result.getUsername());
        assertEquals("hashedPass", result.getPasswordHash());
        assertEquals("ROLE_CUSTOMER", result.getRole());
    }

    @Test
    void register_CustomerRoleExplicit_Success() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("custuser");
        req.setEmail("cust@example.com");
        req.setPassword("password123");
        req.setRole("CUSTOMER");

        when(userRepository.findByUsername("custuser")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("cust@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hashedPass");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(2L);
            return u;
        });

        User result = authService.register(req);

        assertNotNull(result);
        assertEquals(2L, result.getId());
        assertEquals("custuser", result.getUsername());
        assertEquals("ROLE_CUSTOMER", result.getRole());
    }

    @Test
    void register_CourierRole_Success() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("courieruser");
        req.setEmail("courier@example.com");
        req.setPassword("password123");
        req.setRole("COURIER");

        when(userRepository.findByUsername("courieruser")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("courier@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hashedPass");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(3L);
            return u;
        });

        User result = authService.register(req);

        assertNotNull(result);
        assertEquals(3L, result.getId());
        assertEquals("courieruser", result.getUsername());
        assertEquals("ROLE_COURIER", result.getRole());
    }

    @Test
    void register_RejectAdminRoleSelfAssignment() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("hackeradmin");
        req.setEmail("hacker@example.com");
        req.setPassword("password123");
        req.setRole("ADMIN");

        when(userRepository.findByUsername("hackeradmin")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("hacker@example.com")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.register(req));
        assertTrue(ex.getMessage().contains("Only CUSTOMER or COURIER may be selected"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_RejectRoleAdminExplicitPrefix() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("hackeradmin2");
        req.setEmail("hacker2@example.com");
        req.setPassword("password123");
        req.setRole("ROLE_ADMIN");

        when(userRepository.findByUsername("hackeradmin2")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("hacker2@example.com")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.register(req));
        assertTrue(ex.getMessage().contains("Only CUSTOMER or COURIER may be selected"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_FailUsernameExists() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("testuser");
        
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(new User()));

        assertThrows(RuntimeException.class, () -> authService.register(req));
    }

    @Test
    void login_Success() {
        LoginRequest req = new LoginRequest();
        req.setUsername("testuser");
        req.setPassword("password123");

        User user = new User("testuser", "test@example.com", "hashedPass", "ROLE_USER");
        user.setId(1L);

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashedPass")).thenReturn(true);
        when(jwtUtil.generateToken(user)).thenReturn("mocked-jwt-token");

        String token = authService.login(req);

        assertEquals("mocked-jwt-token", token);
    }

    @Test
    void login_FailInvalidPassword() {
        LoginRequest req = new LoginRequest();
        req.setUsername("testuser");
        req.setPassword("wrongpassword");

        User user = new User("testuser", "test@example.com", "hashedPass", "ROLE_USER");

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpassword", "hashedPass")).thenReturn(false);

        assertThrows(RuntimeException.class, () -> authService.login(req));
    }
}
