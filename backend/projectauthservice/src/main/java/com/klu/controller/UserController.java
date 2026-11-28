
package com.klu.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.klu.entity.User;
import com.klu.service.UserService;
import com.klu.repository.UserRepository;

import java.util.List;

@RestController
@RequestMapping("/user")
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;

    @Value("${app.admin.setup-key}")
    private String adminSetupKey;

    public UserController(UserService userService, UserRepository userRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
    }

    @PostMapping("/signup")
    public ResponseEntity<String> signup(@RequestBody User user) {

        String response = userService.signup(user);

        if (response.equals("User registered successfully")) {
            return ResponseEntity.ok(response);
        }

        if (response.equals("Username or email already exists")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }

        return ResponseEntity.badRequest().body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody User user) {

        String response = userService.login(user);

        if (response.equals("Invalid username/email or password")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(response);
        }

        if (response.equals("Name/email and password are required")) {
            return ResponseEntity.badRequest().body(response);
        }

        return ResponseEntity.ok(response);
    }

    @PostMapping("/setup-admin")
    public ResponseEntity<String> setupAdmin(
            @RequestHeader(value = "X-SETUP-KEY", required = false)
            String suppliedKey,
            @RequestBody User user) {

        if (suppliedKey == null || suppliedKey.isBlank()
                || adminSetupKey == null || adminSetupKey.isBlank()
                || !MessageDigest.isEqual(
                    suppliedKey.getBytes(StandardCharsets.UTF_8),
                    adminSetupKey.getBytes(StandardCharsets.UTF_8))) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Invalid admin setup key");
        }

        String response = userService.createAdmin(user);

        if (response.equals("ADMIN account created successfully")) {
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        if (response.equals("An ADMIN account already exists")
                || response.equals("Username or email already exists")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }

        return ResponseEntity.badRequest().body(response);
    }

    @PostMapping("/create-staff")
    public ResponseEntity<String> createStaff(
            @RequestBody User user,
            Authentication authentication) {

        if (authentication == null
                || authentication.getAuthorities().stream()
                    .noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Only ADMIN can create STAFF accounts");
        }

        String response = userService.createStaff(user);

        if (response.equals("STAFF account created successfully")) {
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        if (response.equals("Username or email already exists")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }

        return ResponseEntity.badRequest().body(response);
    }

    @GetMapping("/me")
    public ResponseEntity<?> getProfile(Authentication authentication) {
        if (authentication == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return userRepository.findByUsername(authentication.getName())
                .map(this::safeUser)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateProfile(
            @RequestBody User update,
            Authentication authentication) {
        if (authentication == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        return userRepository.findByUsername(authentication.getName())
                .map(current -> {
                    if (update.getName() != null && !update.getName().isBlank()) {
                        current.setName(update.getName().trim());
                    }
                    current.setPhone(update.getPhone());
                    current.setAddress(update.getAddress());
                    current.setAge(update.getAge());
                    current.setGender(update.getGender());
                    current.setBloodGroup(update.getBloodGroup());
                    current.setMaritalStatus(update.getMaritalStatus());
                    current.setLanguages(update.getLanguages());
                    current.setBio(update.getBio());
                    current.setAvatarUrl(update.getAvatarUrl());
                    if ("STAFF".equalsIgnoreCase(current.getRole()) && update.getDepartment() != null) {
                        current.setDepartment(update.getDepartment());
                    }
                    return ResponseEntity.ok(safeUser(userRepository.save(current)));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @GetMapping
    public ResponseEntity<?> listUsers(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("ADMIN access required");
        }
        List<User> users = userRepository.findAll();
        users.forEach(u -> u.setPassword(null));
        return ResponseEntity.ok(users);
    }

    @GetMapping("/staff")
    public ResponseEntity<?> listStaff(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("ADMIN access required");
        }
        List<User> users = userRepository.findAll().stream()
                .filter(u -> "STAFF".equalsIgnoreCase(u.getRole()))
                .toList();
        users.forEach(u -> u.setPassword(null));
        return ResponseEntity.ok(users);
    }

    @GetMapping("/admin")
    public ResponseEntity<?> listAdmins(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        List<User> users = userRepository.findAll().stream()
                .filter(u -> "ADMIN".equalsIgnoreCase(u.getRole()))
                .toList();
        users.forEach(u -> u.setPassword(null));
        return ResponseEntity.ok(users);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteAccount(
            @PathVariable Long id,
            Authentication authentication) {
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("ADMIN access required");
        }

        String result = userService.deleteAccount(id);
        if ("Account not found".equals(result)) {
            return ResponseEntity.notFound().build();
        }
        if ("Administrator accounts cannot be deleted".equals(result)
                || "Only USER and STAFF accounts can be deleted".equals(result)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
        }
        return ResponseEntity.ok(result);
    }

    private User safeUser(User user) {
        user.setPassword(null);
        return user;
    }
}
