package com.klu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.klu.entity.User;
import com.klu.repository.UserRepository;
import com.klu.util.JwtUtil;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void signupStoresProvidedUsernameAndForcesUserRole() {
        User request = new User();
        request.setName("Anuhya");
        request.setUsername("Anuhya");
        request.setEmail("ANUHYA@example.com");
        request.setPassword("StrongPassword1!");
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded");

        assertEquals("User registered successfully", userService.signup(request));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("anuhya", saved.getValue().getUsername());
        assertEquals("anuhya@example.com", saved.getValue().getEmail());
        assertEquals("USER", saved.getValue().getRole());
        assertEquals("encoded", saved.getValue().getPassword());
    }

    @Test
    void loginAcceptsUsernameCaseInsensitively() {
        User account = account();
        when(userRepository.findByEmailIgnoreCase("ANUHYA")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("ANUHYA")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("StrongPassword1!", "$2a$encoded")).thenReturn(true);
        when(jwtUtil.generateToken(account)).thenReturn("jwt-token");

        User request = new User();
        request.setUsername("ANUHYA");
        request.setPassword("StrongPassword1!");

        assertEquals("jwt-token", userService.login(request));
    }

    @Test
    void loginAcceptsEmailCaseInsensitively() {
        User account = account();
        when(userRepository.findByEmailIgnoreCase("ANUHYA@example.com")).thenReturn(Optional.of(account));
        when(userRepository.findByUsernameIgnoreCase("ANUHYA@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches("StrongPassword1!", "$2a$encoded")).thenReturn(true);
        when(jwtUtil.generateToken(account)).thenReturn("jwt-token");

        User request = new User();
        request.setUsername("ANUHYA@example.com");
        request.setPassword("StrongPassword1!");

        assertEquals("jwt-token", userService.login(request));
    }

    @Test
    void deleteAccountRemovesUserAccount() {
        User user = account();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        assertEquals("Account deleted successfully", userService.deleteAccount(7L));

        verify(userRepository).delete(user);
    }

    @Test
    void deleteAccountProtectsAdministrator() {
        User admin = account();
        admin.setRole("ADMIN");
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin));

        assertEquals("Administrator accounts cannot be deleted", userService.deleteAccount(7L));

        verify(userRepository, never()).delete(admin);
    }

    @Test
    void signupRejectsMissingRequiredFields() {
        User request = new User();
        request.setEmail("user@example.test");

        assertEquals(
                "Name, username, email and password are required",
                userService.signup(request));

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(request);
    }

    @Test
    void createAdminSetsRoleAndHashesPassword() {
        User request = new User();
        request.setName(" First Admin ");
        request.setUsername("first-admin");
        request.setEmail("ADMIN@example.test");
        request.setPassword("test-only-password");
        when(userRepository.existsByRoleIgnoreCase("ADMIN")).thenReturn(false);
        when(passwordEncoder.encode("test-only-password")).thenReturn("hashed");

        assertEquals(
                "ADMIN account created successfully",
                userService.createAdmin(request));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("ADMIN", saved.getValue().getRole());
        assertEquals("first-admin", saved.getValue().getUsername());
        assertEquals("admin@example.test", saved.getValue().getEmail());
        assertEquals("hashed", saved.getValue().getPassword());
    }

    @Test
    void createAdminRejectsSecondAdministratorBeforeSaving() {
        User request = new User();
        request.setName("Second Admin");
        request.setUsername("second-admin");
        request.setEmail("second@example.test");
        request.setPassword("test-only-password");
        when(userRepository.existsByRoleIgnoreCase("ADMIN")).thenReturn(true);

        assertEquals(
                "An ADMIN account already exists",
                userService.createAdmin(request));

        verify(userRepository, never()).save(request);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void createStaffRequiresDepartment() {
        User request = new User();
        request.setName("Staff Member");
        request.setUsername("staff");
        request.setEmail("staff@example.test");
        request.setPassword("test-only-password");

        assertEquals(
                "Name, username, email, password and department are required",
                userService.createStaff(request));

        verify(userRepository, never()).save(request);
    }

    @Test
    void createStaffForcesStaffRoleAndHashesPassword() {
        User request = new User();
        request.setName(" Staff Member ");
        request.setUsername("staff");
        request.setEmail("STAFF@example.test");
        request.setPassword("test-only-password");
        request.setDepartment(" Facilities ");
        when(passwordEncoder.encode("test-only-password")).thenReturn("hashed");

        assertEquals(
                "STAFF account created successfully",
                userService.createStaff(request));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("STAFF", saved.getValue().getRole());
        assertEquals("Facilities", saved.getValue().getDepartment());
        assertEquals("hashed", saved.getValue().getPassword());
    }

    @Test
    void loginRejectsUnknownIdentifierWithoutGeneratingToken() {
        when(userRepository.findByEmailIgnoreCase("missing"))
                .thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("missing"))
                .thenReturn(Optional.empty());
        User request = new User();
        request.setUsername("missing");
        request.setPassword("test-only-password");

        assertEquals(
                "Invalid username/email or password",
                userService.login(request));

        verifyNoInteractions(jwtUtil);
    }

    @Test
    void loginRejectsIdentifierThatMatchesDifferentAccounts() {
        User emailAccount = account();
        User usernameAccount = account();
        usernameAccount.setId(8L);
        when(userRepository.findByEmailIgnoreCase("shared"))
                .thenReturn(Optional.of(emailAccount));
        when(userRepository.findByUsernameIgnoreCase("shared"))
                .thenReturn(Optional.of(usernameAccount));
        User request = new User();
        request.setUsername("shared");
        request.setPassword("test-only-password");

        assertEquals(
                "Invalid username/email or password",
                userService.login(request));

        verifyNoInteractions(passwordEncoder, jwtUtil);
    }

    @Test
    void loginRejectsIncorrectPassword() {
        User user = account();
        when(userRepository.findByEmailIgnoreCase("anuhya"))
                .thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("anuhya"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "$2a$encoded"))
                .thenReturn(false);
        User request = new User();
        request.setUsername("anuhya");
        request.setPassword("wrong-password");

        assertEquals(
                "Invalid username/email or password",
                userService.login(request));

        verifyNoInteractions(jwtUtil);
    }

    private User account() {
        User user = new User();
        user.setId(7L);
        user.setName("Anuhya");
        user.setUsername("anuhya");
        user.setEmail("anuhya@example.com");
        user.setPassword("$2a$encoded");
        user.setRole("USER");
        return user;
    }
}
