package com.leadflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadflow.audit.AuditLogRepository;
import com.leadflow.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private com.leadflow.TestDbCleaner testDbCleaner;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User admin;
    private User marketingManager;
    private User salesAgent;

    @BeforeEach
    void setUp() {
        testDbCleaner.cleanAll();

        admin = saveUser("Admin", "admin@leadflow.test", Role.ADMIN, null);
        marketingManager = saveUser("Marketing Manager", "mm@leadflow.test", Role.MARKETING_MANAGER, null);
        salesAgent = saveUser("Sales Agent", "agent@leadflow.test", Role.SALES_AGENT, marketingManager);
    }

    @Test
    void adminAndMarketingManagerCreateUsersWithHierarchyAndAuditLogs() throws Exception {
        String adminToken = jwtService.generateToken(admin);
        String mmToken = jwtService.generateToken(marketingManager);

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Priya UW",
                                  "email": "uw.new@leadflow.test",
                                  "password": "Password@123",
                                  "role": "UNDERWRITER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("UNDERWRITER"))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Rohan CM",
                                  "email": "cm.new@leadflow.test",
                                  "password": "Password@123",
                                  "role": "CAMPAIGN_MANAGER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CAMPAIGN_MANAGER"))
                .andExpect(jsonPath("$.managerId").value(marketingManager.getId()));

        // Marketing Manager cannot create ADMIN or UNDERWRITER
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Blocked UW",
                                  "email": "uw.blocked@leadflow.test",
                                  "password": "Password@123",
                                  "role": "UNDERWRITER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROLE_CREATION_FORBIDDEN"));

        // Marketing Manager directory lists only CAMPAIGN_MANAGER & SALES_AGENT
        MvcResult mmList = mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mmItems = objectMapper.readTree(mmList.getResponse().getContentAsString()).get("items");
        assertThat(mmItems).hasSize(2);
        assertThat(mmItems).noneMatch(node -> node.get("role").asText().equals("ADMIN"));

        assertThat(auditLogRepository.findAll()).hasSize(2);
    }

    @Test
    void deactivatedUserCannotLoginOrUseExistingJwt() throws Exception {
        String adminToken = jwtService.generateToken(admin);
        String agentToken = jwtService.generateToken(salesAgent);

        mockMvc.perform(patch("/api/users/" + salesAgent.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Existing JWT is immediately rejected
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isUnauthorized());

        // Login is blocked
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"agent@leadflow.test","password":"Password@123"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));

        assertThat(auditLogRepository.findAll())
                .anyMatch(log -> log.getAction().equals("USER_STATUS_CHANGED"));
    }

    @Test
    void marketingManagerCannotChangeStatusOrViewAdminRecord() throws Exception {
        String mmToken = jwtService.generateToken(marketingManager);

        mockMvc.perform(get("/api/users/" + admin.getId())
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/users/" + salesAgent.getId() + "/status")
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isForbidden());
    }

    private User saveUser(String name, String email, Role role, User manager) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password@123"));
        u.setRole(role);
        u.setManager(manager);
        u.setActive(true);
        return userRepository.save(u);
    }
}
