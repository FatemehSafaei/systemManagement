package org.example.systemmanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.repository.AppNotificationRepository;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthLifecycleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository userRepository;
    @Autowired private AppNotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private Long managerId;
    private String hrUsername;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        hrUsername = "hr_" + suffix;

        AppUser manager = new AppUser();
        manager.setUsername("mgr_" + suffix);
        manager.setFullName("Auth Manager");
        manager.setNationalId(("1" + suffix + "00").substring(0, 10));
        manager.setPasswordHash(passwordEncoder.encode("Password123!"));
        manager.setRole(UserRole.MANAGER);
        manager.setDepartment("Engineering");
        manager.setAnnualBalance(26);
        manager.setActive(true);
        manager = userRepository.save(manager);
        managerId = manager.getId();

        AppUser hr = new AppUser();
        hr.setUsername(hrUsername);
        hr.setFullName("Auth HR");
        hr.setNationalId(("2" + suffix + "00").substring(0, 10));
        hr.setPasswordHash(passwordEncoder.encode("Password123!"));
        hr.setRole(UserRole.HR);
        hr.setDepartment("Human Resources");
        hr.setAnnualBalance(26);
        hr.setActive(true);
        userRepository.save(hr);
    }

    @Test
    void selfRegisterLogsInAsEmployee() throws Exception {
        String username = "join_" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(get("/api/auth/managers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + managerId + ")]").exists());

        String nationalId = String.format("%010d", Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 1_000_000_0000L));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"%s",
                                  "password":"Password123!",
                                  "fullName":"New Joiner",
                                  "email":"%s@example.com",
                                  "nationalId":"%s",
                                  "department":"Engineering",
                                  "managerId":%d
                                }
                                """.formatted(username, username, nationalId, managerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.annualBalance").value(26))
                .andExpect(jsonPath("$.nationalId").value(nationalId))
                .andReturn();

        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.nationalId").value(nationalId));
    }

    @Test
    void forgotPasswordNotifiesHr() throws Exception {
        String employeeUsername = "emp_" + UUID.randomUUID().toString().substring(0, 8);
        AppUser employee = new AppUser();
        employee.setUsername(employeeUsername);
        employee.setFullName("Forgot User");
        employee.setEmail(employeeUsername + "@example.com");
        employee.setNationalId(("3" + UUID.randomUUID().toString().replace("-", "")).substring(0, 10));
        employee.setPasswordHash(passwordEncoder.encode("Password123!"));
        employee.setRole(UserRole.EMPLOYEE);
        employee.setManager(userRepository.findById(managerId).orElseThrow());
        employee.setAnnualBalance(26);
        employee.setActive(true);
        userRepository.save(employee);

        long before = notificationRepository.count();

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"%s"}
                                """.formatted(employeeUsername)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        assertThat(notificationRepository.count()).isGreaterThan(before);

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"Password123!"}
                                """.formatted(hrUsername)))
                .andExpect(status().isOk())
                .andReturn();
        String hrToken = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult notifs = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode arr = objectMapper.readTree(notifs.getResponse().getContentAsString());
        assertThat(arr.toString()).contains("درخواست بازیابی رمز");
    }

    @Test
    void forgotPasswordExposesResetLinkWhenMailDisabled() throws Exception {
        String employeeUsername = "rst_" + UUID.randomUUID().toString().substring(0, 8);
        AppUser employee = new AppUser();
        employee.setUsername(employeeUsername);
        employee.setFullName("Reset User");
        employee.setEmail(employeeUsername + "@example.com");
        employee.setNationalId(("4" + UUID.randomUUID().toString().replace("-", "")).substring(0, 10));
        employee.setPasswordHash(passwordEncoder.encode("Password123!"));
        employee.setRole(UserRole.EMPLOYEE);
        employee.setManager(userRepository.findById(managerId).orElseThrow());
        employee.setAnnualBalance(26);
        employee.setActive(true);
        userRepository.save(employee);

        MvcResult forgot = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"%s"}
                                """.formatted(employeeUsername)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.resetLink").isNotEmpty())
                .andReturn();

        String resetLink = objectMapper.readTree(forgot.getResponse().getContentAsString()).get("resetLink").asText();
        String token = resetLink.substring(resetLink.indexOf("resetToken=") + "resetToken=".length());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"NewPass123!"}
                                """.formatted(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"NewPass123!"}
                                """.formatted(employeeUsername)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }
}
