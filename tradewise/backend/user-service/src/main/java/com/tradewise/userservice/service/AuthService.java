package com.tradewise.userservice.service;

import com.tradewise.userservice.dto.LoginRequest;
import com.tradewise.userservice.dto.RegisterRequest;
import com.tradewise.userservice.dto.response.LoginResponse;
import com.tradewise.userservice.dto.response.UserResponse;
import com.tradewise.userservice.exception.EmailAlreadyExistsException;
import com.tradewise.userservice.exception.InvalidCredentialsException;
import com.tradewise.userservice.model.User;
import com.tradewise.userservice.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    /**
     * Emails are case-insensitive identifiers. Every service keys user data by email,
     * so normalising here prevents "User@x.com" and "user@x.com" becoming two accounts.
     */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public User registerUser(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new EmailAlreadyExistsException("Email is already registered");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));

        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Two concurrent registrations for the same email: the unique constraint wins.
            throw new EmailAlreadyExistsException("Email is already registered");
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse loginUser(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.getEmail()))
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        String token = jwtUtil.generateToken(user);
        return new LoginResponse(token, toResponse(user));
    }

    public static UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getCreatedAt());
    }
}
