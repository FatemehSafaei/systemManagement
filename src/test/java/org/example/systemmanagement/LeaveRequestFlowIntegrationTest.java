package org.example.systemmanagement;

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
        manager.setNationalId(("9" + suffix + "00").substring(0, 10));
        manager.setPasswordHash(passwordEncoder.encode("Password123!"));
        manager.setRole(UserRole.MANAGER);
        manager.setAnnualBalance(26);
        manager = userRepository.save(manager);

        AppUser employee = new AppUser();
        employee.setUsername(employeeUsername);
        employee.setFullName("Test Employee");
        employee.setNationalId(("8" + suffix + "00").substring(0, 10));
        employee.setPasswordHash(passwordEncoder.encode("Password123!"));
        employee.setRole(UserRole.EMPLOYEE);
        employee.setManager(manager);
        employee.setAnnualBalance(5);
        userRepository.save(employee);
    }

    @Test
    void submitReservesBalanceApproveDeductsAndWritesAudit() throws Exception {
        String employeeToken = login(employeeUsername, "Password123!");
        String managerToken = login(managerUsername, "Password123!");

        LocalDate from = nextWeekday(LocalDate.now().plusDays(14));
        LocalDate to = nextWeekday(from.plusDays(1));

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
        int duration = objectMapper.readTree(submit.getResponse().getContentAsString()).get("durationDays").asInt();

        mockMvc.perform(get("/api/balances/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingReserved").value(duration))
                .andExpect(jsonPath("$.available").value(5 - duration));

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/approve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.APPROVED.name()))
                .andExpect(jsonPath("$.decidedByName").isNotEmpty())
                .andExpect(jsonPath("$.decidedAt").isNotEmpty());

        mockMvc.perform(get("/api/balances/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingReserved").value(0))
                .andExpect(jsonPath("$.annualBalance").value(5 - duration));

        mockMvc.perform(get("/api/leave-requests/" + id + "/audit")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("SUBMITTED"))
                .andExpect(jsonPath("$[1].action").value("MANAGER_APPROVED"));
    }

    @Test
    void rejectsOverlapAndRejectWithoutComment() throws Exception {
        String employeeToken = login(employeeUsername, "Password123!");
        String managerToken = login(managerUsername, "Password123!");
        LocalDate day = nextWeekday(LocalDate.now().plusDays(21));

        MvcResult first = mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"a"}
                                """.formatted(day, day)))
                .andExpect(status().isOk())
                .andReturn();
        long id = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"b"}
                                """.formatted(day, day)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/reject")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/leave-requests/" + id + "/manager/reject")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"workload\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(LeaveStatus.REJECTED.name()));

        mockMvc.perform(get("/api/balances/me").header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingReserved").value(0))
                .andExpect(jsonPath("$.annualBalance").value(5));
    }

    @Test
    void doubleBookingBlockedByReservation() throws Exception {
        String employeeToken = login(employeeUsername, "Password123!");
        // Balance is 5. Request 5 weekdays, then another 1 day should fail.
        LocalDate from = nextWeekday(LocalDate.now().plusDays(40));
        LocalDate to = from;
        int added = 0;
        while (added < 4) {
            to = to.plusDays(1);
            if (to.getDayOfWeek() != DayOfWeek.SATURDAY && to.getDayOfWeek() != DayOfWeek.SUNDAY) {
                added++;
            }
        }

        mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"big"}
                                """.formatted(from, to)))
                .andExpect(status().isOk());

        LocalDate other = nextWeekday(to.plusDays(3));
        mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leaveType":"ANNUAL","fromDate":"%s","toDate":"%s","reason":"extra"}
                                """.formatted(other, other)))
                .andExpect(status().isBadRequest());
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

    private static LocalDate nextWeekday(LocalDate date) {
        LocalDate cursor = date;
        while (cursor.getDayOfWeek() == DayOfWeek.SATURDAY || cursor.getDayOfWeek() == DayOfWeek.SUNDAY) {
            cursor = cursor.plusDays(1);
        }
        return cursor;
    }
}