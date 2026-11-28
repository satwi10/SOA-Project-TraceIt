package com.traceit.auth_service.config;

import com.traceit.auth_service.domain.User;
import com.traceit.auth_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class DataInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private DataInitializer dataInitializer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        dataInitializer = new DataInitializer();
        ReflectionTestUtils.setField(dataInitializer, "adminUsername", "admin");
        ReflectionTestUtils.setField(dataInitializer, "adminEmail", "admin@traceit.com");
        ReflectionTestUtils.setField(dataInitializer, "adminPassword", "AdminPass123!");
    }

    @Test
    void seedAdminUser_WhenNoAdminExists_CreatesSeedAdmin() throws Exception {
        when(userRepository.findAll()).thenReturn(Collections.emptyList());
        when(passwordEncoder.encode("AdminPass123!")).thenReturn("hashedAdminPass");

        CommandLineRunner runner = dataInitializer.seedAdminUser(userRepository, passwordEncoder);
        runner.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).save(captor.capture());

        User saved = captor.getValue();
        assertThat(saved.getUsername()).isEqualTo("admin");
        assertThat(saved.getEmail()).isEqualTo("admin@traceit.com");
        assertThat(saved.getPasswordHash()).isEqualTo("hashedAdminPass");
        assertThat(saved.getRole()).isEqualTo("ROLE_ADMIN");
    }

    @Test
    void seedAdminUser_WhenAdminAlreadyExists_SkipsSeeding() throws Exception {
        User existingAdmin = new User("admin", "admin@traceit.com", "existingHash", "ROLE_ADMIN");
        when(userRepository.findAll()).thenReturn(List.of(existingAdmin));

        CommandLineRunner runner = dataInitializer.seedAdminUser(userRepository, passwordEncoder);
        runner.run();

        verify(userRepository, never()).save(any(User.class));
    }
}
