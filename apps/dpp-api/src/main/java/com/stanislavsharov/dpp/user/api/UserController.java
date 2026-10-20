package com.stanislavsharov.dpp.user.api;

import com.stanislavsharov.dpp.user.api.dto.UserResponse;
import com.stanislavsharov.dpp.user.application.UserService;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;


@RestController
@RequestMapping("/api/users")
public class UserController {

    private  final UserMapper userMapper;
    private  final UserService userService;


    public UserController ( UserMapper userMapper, UserService userService) {
        this.userMapper = userMapper;
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public ResponseEntity <UserResponse> findById (@PathVariable UUID id){
        return ResponseEntity.ok(userMapper.toResponse(userService.findById(id)));
    }

}
