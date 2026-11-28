package org.example.systemmanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LeaveRequestFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private String employeeUsername;
    private String managerUsername;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        employeeUsername = "emp_" + suffix;
        managerUsername = "mgr_" + suffix;

        AppUser manager = new AppUser();
        manager.setUsername(managerUsername);
        manager.setFullName("Test Manager");
        manager.setNationalId(("9" + suffix).substring(0, 10));
        manager.setPasswordHash(passwordEncoder.encode("Password123!"));
        manager.setRole(UserRole.MANAGER);
        manager.setAnnualBalance(26);
        manager = userRepository.save(manager);

        AppUser employee = new AppUser();
        employee.setUsername(employeeUsername);
        employee.setFullName("Test Employee");
        employee.setNationalId(("8" + suffix).substring(0, 10));
        employee.setPasswordHash(passwordEncoder.encode("Password123!"));
        employee.setRole(UserRole.EMPLOYEE);
        employee.setManager(manager);
        employee.setAnnualBalance(26);
        userRepository.save(employee);
    }

    @Test
    void employeeSubmitsAndManagerApprovesDeductsAnnualBalance() throws Exception {
        String employeeToken = login(employeeUsername, "Password123!");
        String managerToken = login(managerUsername, "Password123!");
        LocalDate from = LocalDate.now().plusDays(10);
        LocalDate to = from.plusDays(1);

        MvcResult submit = mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"trip"}
                                """.formatted(from, to)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.PENDING_MANAGER.name()))
                .andReturn();

        long id = objectMapper.readTree(submit.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/approve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.APPROVED.name()));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annualBalance").value(24));
    }

    @Test
    void managerRejectRequiresCommentAndKeepsBalance() throws Exception {
        String employeeToken = login(employeeUsername, "Password123!");
        String managerToken = login(managerUsername, "Password123!");
        LocalDate day = LocalDate.now().plusDays(20);

        MvcResult submit = mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"x"}
                                """.formatted(day, day)))
                .andExpect(status().isOk())
                .andReturn();

        long id = objectMapper.readTree(submit.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/reject")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"workload\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.REJECTED.name()));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annualBalance").value(26));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
        assertThat(token).isNotBlank();
        return token;
    }
}
