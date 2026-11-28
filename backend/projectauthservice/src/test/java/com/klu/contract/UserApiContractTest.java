package com.klu.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.klu.controller.UserController;
import com.klu.entity.User;
import com.klu.repository.UserRepository;
import com.klu.service.UserService;

class UserApiContractTest {

    private UserService userService;
    private UserRepository userRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        userRepository = mock(UserRepository.class);
        UserController controller = new UserController(userService, userRepository);
        ReflectionTestUtils.setField(controller, "adminSetupKey", "test-only-key");
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void signupContractIsJsonRequestAndStringSuccessResponse() throws Exception {
        when(userService.signup(any(User.class)))
                .thenReturn("User registered successfully");

        mockMvc.perform(post("/user/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Contract User\","
                                + "\"username\":\"contract-user\","
                                + "\"email\":\"contract@example.test\","
                                + "\"password\":\"test-only-password\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("User registered successfully"));
    }

    @Test
    void loginContractReturnsTokenAsStringAndInvalidCredentialsAs401()
            throws Exception {
        when(userService.login(any(User.class))).thenReturn("contract-jwt");

        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"contract-user\","
                                + "\"password\":\"test-only-password\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("contract-jwt"));

        when(userService.login(any(User.class)))
                .thenReturn("Invalid username/email or password");
        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"unknown\","
                                + "\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void setupAdminContractRequiresHeaderAndReturnsCreated() throws Exception {
        when(userService.createAdmin(any(User.class)))
                .thenReturn("ADMIN account created successfully");

        mockMvc.perform(post("/user/setup-admin")
                        .header("X-SETUP-KEY", "test-only-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Admin\","
                                + "\"username\":\"test-admin\","
                                + "\"email\":\"test-admin@example.test\","
                                + "\"password\":\"test-only-password\"}"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("ADMIN account created successfully"));
    }

    @Test
    void adminCanCreateStaffAndRoleIsDerivedFromRequestAuthentication()
            throws Exception {
        when(userService.createStaff(any(User.class)))
                .thenReturn("STAFF account created successfully");
        var admin = new UsernamePasswordAuthenticationToken(
                "test-admin", null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        mockMvc.perform(post("/user/create-staff")
                        .principal(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Staff\","
                                + "\"username\":\"test-staff\","
                                + "\"email\":\"staff@example.test\","
                                + "\"password\":\"test-only-password\","
                                + "\"department\":\"Maintenance\"}"))
                .andExpect(status().isCreated())
                .andExpect(content().string("STAFF account created successfully"));
    }

    @Test
    void profileContractDoesNotExposePassword() throws Exception {
        User user = new User();
        user.setId(5L);
        user.setUsername("contract-user");
        user.setName("Contract User");
        user.setEmail("contract@example.test");
        user.setRole("USER");
        user.setPassword("must-not-be-returned");
        when(userRepository.findByUsername("contract-user"))
                .thenReturn(Optional.of(user));
        var principal = new UsernamePasswordAuthenticationToken(
                "contract-user", null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));

        mockMvc.perform(get("/user/me").principal(principal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").value(nullValue()));
    }
}
