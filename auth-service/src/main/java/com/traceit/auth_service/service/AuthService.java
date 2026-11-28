package com.traceit.auth_service.service;

import com.traceit.auth_service.domain.User;
import com.traceit.auth_service.dto.LoginRequest;
import com.traceit.auth_service.dto.RegisterRequest;
import com.traceit.auth_service.repository.UserRepository;
import com.traceit.auth_service.security.JwtUtil;
import com.traceit.auth_service.exception.ConflictException;
import com.traceit.auth_service.exception.UnauthorizedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public User register(RegisterRequest request) {
        if (userRepository.findByUsername(request.getUsername()).isPresent()) {
            throw new ConflictException("Username already exists");
        }
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new ConflictException("Email already exists");
        }

        // Role mapping & security validation (Admin cannot be self-assigned)
        String requestedRole = request.getRole();
        String assignedRole = "ROLE_CUSTOMER"; // Default for standard registration

        if (requestedRole != null && !requestedRole.trim().isEmpty()) {
            String normalized = requestedRole.trim().toUpperCase();
            if (normalized.equals("CUSTOMER") || normalized.equals("ROLE_CUSTOMER") || normalized.equals("ROLE_USER") || normalized.equals("USER")) {
                assignedRole = "ROLE_CUSTOMER";
            } else if (normalized.equals("COURIER") || normalized.equals("ROLE_COURIER")) {
                assignedRole = "ROLE_COURIER";
            } else {
                throw new IllegalArgumentException("Invalid role specified. Only CUSTOMER or COURIER may be selected.");
            }
        }

        User user = new User(
                request.getUsername(),
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                assignedRole
        );
        return userRepository.save(user);
    }

    public String login(LoginRequest request) {
        Optional<User> userOpt = userRepository.findByUsername(request.getUsername());
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
                return jwtUtil.generateToken(user);
            }
        }
        throw new UnauthorizedException("Invalid credentials");
    }
}
