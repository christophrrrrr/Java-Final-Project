package com.playtestmanager.service;

import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Looks up users for the other services.
 *
 * <p>Minimal version so area A can check ownership. Area E extends it (accounts, roles, login).
 */
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }
}
