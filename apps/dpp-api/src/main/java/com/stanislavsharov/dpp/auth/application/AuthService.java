package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public  AuthService (UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;

    }

    @Transactional
    public User register (String password, String email) {
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        if(userRepository.existsByEmail(normalizedEmail)) {
            throw new RuntimeException();
        }
        String hashedpassword = passwordEncoder.encode(password);

        if (password == null || password.isBlank()) {
            throw new RuntimeException("Password cannot be empty");
        }

        User

        return userRepository.save();
    }

}
