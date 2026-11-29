package com.playtestmanager.controller;

import com.playtestmanager.dto.UserResponse;
import com.playtestmanager.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** The caller's own account. */
    @GetMapping("/me")
    public UserResponse getMe(@RequestHeader(ApiHeaders.USER_ID) Long userId) {
        return userService.getMe(userId);
    }

    /** All accounts (admin). */
    @GetMapping
    public List<UserResponse> listUsers(@RequestHeader(ApiHeaders.USER_ID) Long userId) {
        return userService.listUsers(userId);
    }
}
