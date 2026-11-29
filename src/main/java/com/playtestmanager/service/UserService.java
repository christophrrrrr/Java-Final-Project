package com.playtestmanager.service;

import com.playtestmanager.dto.UserResponse;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Looks up users for the other services, and shows accounts.
 *
 * <p>Rules: everyone may see their own account; only an admin sees the list of all users.
 */
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** For other services: the user, or ResourceNotFoundException (404). */
    public User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    /** The caller's own account. */
    public UserResponse getMe(Long userId) {
        return UserResponse.from(requireUser(userId));
    }

    /** Every account, by id. Admins only. */
    public List<UserResponse> listUsers(Long userId) {
        if (!requireUser(userId).hasRole(Role.ADMIN)) {
            throw new UnauthorizedActionException("Only an admin can see all users");
        }
        return userRepository.findAll().stream()
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .map(UserResponse::from)
                .toList();
    }
}
