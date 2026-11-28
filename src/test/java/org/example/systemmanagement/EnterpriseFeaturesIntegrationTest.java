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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EnterpriseFeaturesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private String employeeUsername;
    private String managerUsername;
    private String hrUsername;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        employeeUsername = "emp_" + suffix;
        managerUsername = "mgr_" + suffix;
        hrUsername = "hr_" + suffix;

        AppUser manager = user("Test Manager", managerUsername, "7" + suffix + "00", UserRole.MANAGER, null, 26);
        manager = userRepository.save(manager);
        userRepository.save(user("Test Employee", employeeUsername, "6" + suffix + "00", UserRole.EMPLOYEE, manager, 10));
        userRepository.save(user("Test HR", hrUsername, "5" + suffix + "00", UserRole.HR, null, 26));
    }

    @Test
    void requestInfoAndEmployeeReplyAndNotifications() throws Exception {
        String employeeToken = login(employeeUsername);
        String managerToken = login(managerUsername);
        LocalDate day = nextWeekday(LocalDate.now().plusDays(12));

        long id = submitAnnual(employeeToken, day, day);

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("New leave request"));

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/request-info")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Need handover plan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.INFO_REQUIRED.name()));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("More information required"));

        mockMvc.perform(post("/api/leave-requests/" + id + "/provide-info")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Handover documented\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.PENDING_MANAGER.name()));
    }

    @Test
    void cancelApprovedBeforeStartRestoresBalance() throws Exception {
        String employeeToken = login(employeeUsername);
        String managerToken = login(managerUsername);
        LocalDate day = nextWeekday(LocalDate.now().plusDays(20));

        long id = submitAnnual(employeeToken, day, day);

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/approve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.APPROVED.name()));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annualBalance").value(9));

        mockMvc.perform(post("/api/leave-requests/" + id + "/cancel")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.CANCELLED.name()));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annualBalance").value(10));
    }

    @Test
    void reportsAreScopedAndExportable() throws Exception {
        String employeeToken = login(employeeUsername);
        String managerToken = login(managerUsername);
        String hrToken = login(hrUsername);
        LocalDate day = nextWeekday(LocalDate.now().plusDays(25));
        submitAnnual(employeeToken, day, day);

        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + managerToken)
                        .param("status", "PENDING_MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING_MANAGER"));

        mockMvc.perform(get("/api/reports/leave-requests/export")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).contains("employeeName"));
    }

    @Test
    void hrCanRegisterEmployeeAndListUsers() throws Exception {
        String hrToken = login(hrUsername);
        String employeeToken = login(employeeUsername);
        Long managerId = userRepository.findByUsername(managerUsername).orElseThrow().getId();
        String newUsername = "new_" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"%s",
                                  "password":"Password123!",
                                  "fullName":"New Hire",
                                  "nationalId":"%s",
                                  "role":"EMPLOYEE",
                                  "department":"Engineering",
                                  "jobTitle":"Junior Dev",
                                  "email":"newhire@example.com",
                                  "managerId":%d,
                                  "annualBalance":20
                                }
                                """.formatted(newUsername, newUsername.substring(0, 10), managerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(newUsername))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.annualBalance").value(20))
                .andExpect(jsonPath("$.managerId").value(managerId));

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='%s')]".formatted(newUsername)).exists());

        mockMvc.perform(get("/api/users/managers")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='%s')]".formatted(managerUsername)).exists());
    }

    @Test
    void managerTeamCalendarReturnsTeamLeavesInRange() throws Exception {
        String employeeToken = login(employeeUsername);
        String managerToken = login(managerUsername);
        LocalDate day = nextWeekday(LocalDate.now().plusDays(30));
        submitAnnual(employeeToken, day, day);

        mockMvc.perform(get("/api/leave-requests/team-calendar")
                        .header("Authorization", "Bearer " + managerToken)
                        .param("from", day.minusDays(1).toString())
                        .param("to", day.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fromDate").value(day.toString()))
                .andExpect(jsonPath("$[0].status").value("PENDING_MANAGER"));

        mockMvc.perform(get("/api/leave-requests/team-calendar")
                        .header("Authorization", "Bearer " + employeeToken)
                        .param("from", day.toString())
                        .param("to", day.toString()))
                .andExpect(status().isForbidden());
    }

    private long submitAnnual(String token, LocalDate from, LocalDate to) throws Exception {
        MvcResult submit = mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"test"}
                                """.formatted(from, to)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(submit.getResponse().getContentAsString()).get("id").asLong();
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"Password123!"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private AppUser user(String name, String username, String nationalId, UserRole role, AppUser manager, int balance) {
        AppUser user = new AppUser();
        user.setFullName(name);
        user.setUsername(username);
        user.setNationalId(nationalId.substring(0, Math.min(10, nationalId.length())));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setManager(manager);
        user.setAnnualBalance(balance);
        user.setDepartment("Engineering");
        user.setActive(true);
        return user;
    }

    private static LocalDate nextWeekday(LocalDate date) {
        LocalDate cursor = date;
        while (cursor.getDayOfWeek() == DayOfWeek.SATURDAY || cursor.getDayOfWeek() == DayOfWeek.SUNDAY) {
            cursor = cursor.plusDays(1);
        }
        return cursor;
    }
}