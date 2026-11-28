package org.example.systemmanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.repository.AppNotificationRepository;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.repository.LeaveAuditEventRepository;
import org.example.systemmanagement.repository.LeaveRequestRepository;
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
class ReportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AppUserRepository userRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private LeaveAuditEventRepository leaveAuditEventRepository;
    @Autowired private AppNotificationRepository appNotificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private String managerAToken;
    private String managerBToken;
    private String hrToken;
    private String employeeAToken;
    private Long employeeAId;
    private Long employeeBId;
    private LocalDate leaveDay;

    @BeforeEach
    void setUp() throws Exception {
        appNotificationRepository.deleteAll();
        leaveAuditEventRepository.deleteAll();
        leaveRequestRepository.deleteAll();
        userRepository.deleteAll();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        AppUser managerA = saveUser("mgrA_" + suffix, "Manager A", UserRole.MANAGER, null, "Engineering", 26);
        AppUser managerB = saveUser("mgrB_" + suffix, "Manager B", UserRole.MANAGER, null, "Sales", 26);
        AppUser hr = saveUser("hrR_" + suffix, "HR Reporter", UserRole.HR, null, "HR", 26);
        AppUser employeeA = saveUser("empA_" + suffix, "Employee A", UserRole.EMPLOYEE, managerA, "Engineering", 12);
        AppUser employeeB = saveUser("empB_" + suffix, "Employee B", UserRole.EMPLOYEE, managerB, "Sales", 12);
        employeeAId = employeeA.getId();
        employeeBId = employeeB.getId();

        managerAToken = login(managerA.getUsername());
        managerBToken = login(managerB.getUsername());
        hrToken = login(hr.getUsername());
        employeeAToken = login(employeeA.getUsername());
        String employeeBToken = login(employeeB.getUsername());

        leaveDay = nextWeekday(LocalDate.now().plusDays(18));
        submitAnnual(employeeAToken, leaveDay, leaveDay);
        submitAnnual(employeeBToken, leaveDay, leaveDay);
    }

    @Test
    void employeeCannotAccessReports() throws Exception {
        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + employeeAToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reports/leave-requests/export")
                        .header("Authorization", "Bearer " + employeeAToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerSeesOnlyOwnTeamAndCannotFilterOutsideScope() throws Exception {
        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + managerAToken)
                        .param("status", "PENDING_MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].employeeId").value(employeeAId))
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + managerAToken)
                        .param("employeeId", String.valueOf(employeeBId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void filtersByDepartmentStatusEmployeeAndDateRange() throws Exception {
        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + hrToken)
                        .param("department", "Engineering")
                        .param("status", "PENDING_MANAGER")
                        .param("employeeId", String.valueOf(employeeAId))
                        .param("fromDate", leaveDay.toString())
                        .param("toDate", leaveDay.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(employeeAId))
                .andExpect(jsonPath("$[0].department").value("Engineering"));

        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + hrToken)
                        .param("department", "Engineering")
                        .param("fromDate", leaveDay.plusDays(30).toString())
                        .param("toDate", leaveDay.plusDays(40).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + hrToken)
                        .param("fromDate", "2026-12-20")
                        .param("toDate", "2026-12-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void csvExportMatchesFilteredResults() throws Exception {
        MvcResult jsonResult = mockMvc.perform(get("/api/reports/leave-requests")
                        .header("Authorization", "Bearer " + hrToken)
                        .param("department", "Sales")
                        .param("status", "PENDING_MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(employeeBId))
                .andReturn();

        String employeeName = objectMapper.readTree(jsonResult.getResponse().getContentAsString())
                .get(0).get("employeeName").asText();

        MvcResult csvResult = mockMvc.perform(get("/api/reports/leave-requests/export")
                        .header("Authorization", "Bearer " + hrToken)
                        .param("department", "Sales")
                        .param("status", "PENDING_MANAGER"))
                .andExpect(status().isOk())
                .andReturn();

        String csv = csvResult.getResponse().getContentAsString();
        assertThat(csv).contains("employeeName");
        assertThat(csv).contains(employeeName);
        assertThat(csv).contains("Sales");
        assertThat(csv).doesNotContain("Employee A");
        long dataLines = csv.lines().skip(1).filter(line -> !line.isBlank()).count();
        assertThat(dataLines).isEqualTo(1);
    }

    private AppUser saveUser(
            String username,
            String fullName,
            UserRole role,
            AppUser manager,
            String department,
            int balance
    ) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setNationalId(UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setManager(manager);
        user.setDepartment(department);
        user.setAnnualBalance(balance);
        user.setActive(true);
        return userRepository.save(user);
    }

    private void submitAnnual(String token, LocalDate from, LocalDate to) throws Exception {
        mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"report-test"}
                                """.formatted(from, to)))
                .andExpect(status().isOk());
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

    private static LocalDate nextWeekday(LocalDate date) {
        LocalDate cursor = date;
        while (cursor.getDayOfWeek() == DayOfWeek.SATURDAY || cursor.getDayOfWeek() == DayOfWeek.SUNDAY) {
            cursor = cursor.plusDays(1);
        }
        return cursor;
    }
}
