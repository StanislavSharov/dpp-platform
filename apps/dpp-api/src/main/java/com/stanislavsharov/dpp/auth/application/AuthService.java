package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.EmailAlreadyRegisteredException;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.auth.domain.InvalidRegistrationException;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.stanislavsharov.dpp.common.security.jwt.JwtTokenService;


import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    public final JwtTokenService jwtTokenService;

    public  AuthService (UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService) {
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.jwtTokenService = jwtTokenService;

    }

    @Transactional
    public User register (String password, String email) {
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        if(userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }

        if (password == null || password.isBlank()
                || password.length() < 9
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidRegistrationException(
                    "Password must contain at least 9 characters"
            );
        }

        String hashedPassword = passwordEncoder.encode(password);

        User user = new User(normalizedEmail, hashedPassword);

        return userRepository.save(user);
    }


    @Transactional(readOnly = true)
    public LoginResult login(String email, String rawPassword) {

        if (email == null || email.isBlank() || rawPassword == null) {
            throw new InvalidCredentialsException();
        }

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        boolean passwordValid = passwordEncoder.matches(
                rawPassword,
                user.getPasswordHash()
        );

        if (!passwordValid) {
            throw new InvalidCredentialsException();
        }

        return new LoginResult(jwtTokenService.generateAccessToken(user.getId()), user);
    }


}
