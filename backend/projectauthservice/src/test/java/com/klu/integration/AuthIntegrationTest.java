package com.klu.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.klu.repository.UserRepository;
import com.klu.util.JwtUtil;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    private static final String SETUP_KEY = "unit-test-only-admin-setup-key";
    private static final String USER_JSON =
            "{\"name\":\"Test User\",\"username\":\"test-user\","
            + "\"email\":\"test-user@example.test\","
            + "\"password\":\"UnitTest-Password-1!\",\"role\":\"ADMIN\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @BeforeEach
    void clearUsers() {
        userRepository.deleteAll();
    }

    @Test
    void signupLoginAndAuthenticatedProfileUsePersistedUser() throws Exception {
        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(USER_JSON))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("registered")));

        var stored = userRepository.findByUsernameIgnoreCase("test-user")
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(
                passwordEncoder.matches("UnitTest-Password-1!", stored.getPassword()));
        org.junit.jupiter.api.Assertions.assertEquals("USER", stored.getRole());

        String token = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"TEST-USER\","
                                + "\"password\":\"UnitTest-Password-1!\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.junit.jupiter.api.Assertions.assertEquals(
                "test-user", jwtUtil.validateToken(token).getSubject());

        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").value(nullValue()));
    }

    @Test
    void invalidCredentialsAreRejected() throws Exception {
        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"missing\","
                                + "\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminSetupCreatesOnlyOneAdmin() throws Exception {
        String adminJson = "{\"name\":\"Test Admin\",\"username\":\"test-admin\","
                + "\"email\":\"test-admin@example.test\","
                + "\"password\":\"UnitTest-Admin-1!\"}";

        mockMvc.perform(post("/user/setup-admin")
                        .header("X-SETUP-KEY", SETUP_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminJson))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/user/setup-admin")
                        .header("X-SETUP-KEY", SETUP_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Second Admin\","
                                + "\"username\":\"second-admin\","
                                + "\"email\":\"second-admin@example.test\","
                                + "\"password\":\"UnitTest-Admin-2!\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void setupAdminRejectsWrongTestKey() throws Exception {
        mockMvc.perform(post("/user/setup-admin")
                        .header("X-SETUP-KEY", "not-the-test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(USER_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateEmailAndUsernameAreRejected() throws Exception {
        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(USER_JSON))
                .andExpect(status().isOk());

        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other User\","
                                + "\"username\":\"other-user\","
                                + "\"email\":\"TEST-USER@example.test\","
                                + "\"password\":\"UnitTest-Password-2!\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other User\","
                                + "\"username\":\"TEST-USER\","
                                + "\"email\":\"other@example.test\","
                                + "\"password\":\"UnitTest-Password-2!\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void adminCreatesStaffAndStaffCanLogIn() throws Exception {
        String adminJson = "{\"name\":\"Test Admin\",\"username\":\"test-admin\","
                + "\"email\":\"test-admin@example.test\","
                + "\"password\":\"UnitTest-Admin-1!\"}";
        mockMvc.perform(post("/user/setup-admin")
                        .header("X-SETUP-KEY", SETUP_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminJson))
                .andExpect(status().isCreated());

        String adminToken = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-admin\","
                                + "\"password\":\"UnitTest-Admin-1!\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(post("/user/create-staff")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Staff\","
                                + "\"username\":\"test-staff\","
                                + "\"email\":\"test-staff@example.test\","
                                + "\"password\":\"UnitTest-Staff-1!\","
                                + "\"department\":\"Maintenance\"}"))
                .andExpect(status().isCreated());

        var staff = userRepository.findByUsernameIgnoreCase("test-staff")
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("STAFF", staff.getRole());
        org.junit.jupiter.api.Assertions.assertEquals("Maintenance", staff.getDepartment());
        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-staff\","
                                + "\"password\":\"UnitTest-Staff-1!\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedUserCanUpdateOwnProfileButCannotListUsers() throws Exception {
        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(USER_JSON))
                .andExpect(status().isOk());
        String token = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\","
                                + "\"password\":\"UnitTest-Password-1!\"}"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(put("/user/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated User\","
                                + "\"phone\":\"555-0100\",\"address\":\"Test Street\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated User"))
                .andExpect(jsonPath("$.password").value(nullValue()));

        mockMvc.perform(get("/user")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
