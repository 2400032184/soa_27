
package com.klu.service;

import java.util.Optional;
import java.util.Locale;
import java.util.Objects;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.klu.entity.User;
import com.klu.repository.UserRepository;
import com.klu.util.JwtUtil;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(
            UserRepository userRepository,
            JwtUtil jwtUtil,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String signup(User user) {

        if (user.getName() == null || user.getName().isBlank()
                || user.getUsername() == null || user.getUsername().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()) {
            return "Name, username, email and password are required";
        }

        String email = normalize(user.getEmail());
        String username = normalize(user.getUsername());

        if (hasIdentifierConflict(username, email)) {
            return "Username or email already exists";
        }

        user.setName(user.getName().trim());
        user.setEmail(email);
        user.setUsername(username);
        user.setRole("USER");
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        userRepository.save(user);

        return "User registered successfully";
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public synchronized String createAdmin(User user) {

        if (user.getName() == null || user.getName().isBlank()
                || user.getUsername() == null || user.getUsername().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()) {
            return "Name, username, email and password are required";
        }

        if (userRepository.existsByRoleIgnoreCase("ADMIN")) {
            return "An ADMIN account already exists";
        }

        String email = normalize(user.getEmail());
        String username = normalize(user.getUsername());

        if (hasIdentifierConflict(username, email)) {
            return "Username or email already exists";
        }

        user.setName(user.getName().trim());
        user.setEmail(email);
        user.setUsername(username);
        user.setRole("ADMIN");
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        userRepository.save(user);

        return "ADMIN account created successfully";
    }

    @Override
    public String createStaff(User user) {

        if (user.getName() == null || user.getName().isBlank()
                || user.getUsername() == null || user.getUsername().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()
                || user.getDepartment() == null || user.getDepartment().isBlank()) {
            return "Name, username, email, password and department are required";
        }

        String email = normalize(user.getEmail());
        String username = normalize(user.getUsername());

        if (hasIdentifierConflict(username, email)) {
            return "Username or email already exists";
        }

        user.setName(user.getName().trim());
        user.setEmail(email);
        user.setUsername(username);
        user.setRole("STAFF");
        user.setDepartment(user.getDepartment().trim());
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        userRepository.save(user);

        return "STAFF account created successfully";
    }

    @Override
    public String deleteAccount(Long id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return "Account not found";
        }
        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            return "Administrator accounts cannot be deleted";
        }
        if (!"USER".equalsIgnoreCase(user.getRole())
                && !"STAFF".equalsIgnoreCase(user.getRole())) {
            return "Only USER and STAFF accounts can be deleted";
        }

        userRepository.delete(user);
        return "Account deleted successfully";
    }

    @Override
    public String login(User user) {

        if (user.getUsername() == null || user.getUsername().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()) {
            return "Name/email and password are required";
        }

        String identifier = user.getUsername().trim();

        Optional<User> emailMatch =
                userRepository.findByEmailIgnoreCase(identifier);
        Optional<User> usernameMatch =
                userRepository.findByUsernameIgnoreCase(identifier);

        if (emailMatch.isPresent() && usernameMatch.isPresent()
                && !Objects.equals(emailMatch.get().getId(), usernameMatch.get().getId())) {
            return "Invalid username/email or password";
        }

        Optional<User> existingUser = emailMatch.isPresent() ? emailMatch : usernameMatch;

        if (existingUser.isEmpty()) {
            return "Invalid username/email or password";
        }

        User foundUser = existingUser.get();

        String storedPassword = foundUser.getPassword();
        String enteredPassword = user.getPassword();

        boolean passwordMatches;

        if (storedPassword != null && storedPassword.startsWith("$2")) {
            passwordMatches = passwordEncoder.matches(
                    enteredPassword, storedPassword);
        } else {
            passwordMatches = storedPassword != null
                    && storedPassword.equals(enteredPassword);

            if (passwordMatches) {
                foundUser.setPassword(
                        passwordEncoder.encode(enteredPassword));
                userRepository.save(foundUser);
            }
        }

        if (!passwordMatches) {
            return "Invalid username/email or password";
        }

        return jwtUtil.generateToken(foundUser);
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean hasIdentifierConflict(String username, String email) {
        return userRepository.existsByUsernameIgnoreCase(username)
                || userRepository.existsByEmailIgnoreCase(email)
                || userRepository.existsByUsernameIgnoreCase(email)
                || userRepository.existsByEmailIgnoreCase(username);
    }
}
