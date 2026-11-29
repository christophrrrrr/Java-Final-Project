package com.playtestmanager.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;

/** A user account, without anything internal. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(Long id, String username, String displayName, String email, Role role,
                           Platform platform) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(),
                user.getRole(), user.getPlatform());
    }
}
