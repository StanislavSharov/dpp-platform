package com.stanislavsharov.dpp.user.api.dto;

import com.stanislavsharov.dpp.user.api.UserMapper;
import com.stanislavsharov.dpp.user.application.UserService;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.UUID;


@Controller
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;
    private  final UserMapper userMapper;
    private  final UserService userService;


    public UserController (UserRepository userRepository, UserMapper userMapper, UserService userService) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public ResponseEntity <UserResponse> findById (UUID userId){
        return ResponseEntity.ok(userMapper.toResponse(userService.findById(userId)));
    }

    @GetMapping("/email")
    public ResponseEntity<UserResponse> findByEmail (String email) {
        return ResponseEntity.ok(userMapper.toResponse(userService.findByEmail(email)));
    }
}
