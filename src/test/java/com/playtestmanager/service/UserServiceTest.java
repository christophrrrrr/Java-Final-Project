package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.UserResponse;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @InjectMocks
    UserService service;

    User tester = TestData.user(3L, Role.TESTER);
    User admin = TestData.user(7L, Role.ADMIN);

    @Test
    void getMe_showsTheCallersAccountWithEmail() {
        tester.changeEmail("  user3@example.com ");
        when(userRepository.findById(3L)).thenReturn(Optional.of(tester));

        UserResponse me = service.getMe(3L);

        assertThat(me.username()).isEqualTo("user3");
        assertThat(me.email()).isEqualTo("user3@example.com");
        assertThat(me.role()).isEqualTo(Role.TESTER);
    }

    @Test
    void requireUser_unknownId() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.requireUser(99L));
    }

    @Test
    void listUsers_adminSeesEveryoneById() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(userRepository.findAll()).thenReturn(List.of(admin, tester));

        assertThat(service.listUsers(7L)).extracting(UserResponse::id).containsExactly(3L, 7L);
    }

    @Test
    void listUsers_testerIsRefused() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(tester));

        assertThrows(UnauthorizedActionException.class, () -> service.listUsers(3L));
    }
}
