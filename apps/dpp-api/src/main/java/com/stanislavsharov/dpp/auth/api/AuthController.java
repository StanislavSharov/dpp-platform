package com.stanislavsharov.dpp.auth.api;


import com.stanislavsharov.dpp.auth.api.dto.RegisterRequest;
import com.stanislavsharov.dpp.auth.application.AuthService;
import com.stanislavsharov.dpp.user.api.UserMapper;
import com.stanislavsharov.dpp.user.api.dto.UserResponse;
import com.stanislavsharov.dpp.user.domain.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;

    public  AuthController (AuthService authService, UserMapper userMapper) {
        this.authService = authService;
        this.userMapper = userMapper;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register (@Valid @PathVariable RegisterRequest registerRequest) {

        User user = authService.register(registerRequest.password(),registerRequest.email());

        UserResponse userResponse = userMapper.toResponse(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(userResponse);

    }

}
