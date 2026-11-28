-- =============================================================================
-- sample-data.sql
-- Standalone MySQL script for manual testing (NOT loaded by Spring Boot).
-- Targets schema: management_system (same as spring.datasource.url).
-- Safe: does not DROP tables; only updates known demo users and inserts/replaces
-- rows tagged with reason prefix 'SAMPLE:'.
--
-- IMPORTANT (DataGrip / IntelliJ):
--   Prefer connecting to database "management_system".
--   This script uses fully-qualified names so a wrong default schema still works.
--   Do NOT run it against empty schema leave_management (no tables there).
--
-- CLI:
--   mysql -u root -p management_system < sample-data.sql
--
-- Demo logins (password hashes unchanged):
--   emp01 / manager01 / hr01 / admin  →  Password123!
-- =============================================================================

SET @emp := (SELECT id FROM management_system.users WHERE username = 'emp01');
SET @mgr := (SELECT id FROM management_system.users WHERE username = 'manager01');
SET @hr  := (SELECT id FROM management_system.users WHERE username = 'hr01');
SET @adm := (SELECT id FROM management_system.users WHERE username = 'admin');

SELECT IF(@emp IS NULL OR @mgr IS NULL OR @hr IS NULL,
          'ERROR: emp01/manager01/hr01 not found in management_system.users',
          'OK: demo users resolved') AS precondition;

UPDATE management_system.users
SET department = 'Engineering',
    email = 'emp01@example.com',
    job_title = 'Software Engineer',
    annual_balance = 26,
    manager_id = @mgr
WHERE id = @emp;

UPDATE management_system.users
SET department = 'Engineering',
    email = 'manager01@example.com',
    job_title = 'Engineering Manager',
    annual_balance = 26
WHERE id = @mgr;

UPDATE management_system.users
SET department = 'Human Resources',
    email = 'hr01@example.com',
    job_title = 'HR Specialist',
    annual_balance = 26
WHERE id = @hr;

UPDATE management_system.users
SET department = 'Administration',
    email = 'admin@example.com',
    job_title = 'System Admin',
    annual_balance = 26
WHERE id = @adm;

DELETE n FROM management_system.app_notifications n
INNER JOIN management_system.leave_requests lr ON n.leave_request_id = lr.id
WHERE lr.reason LIKE 'SAMPLE:%';

DELETE a FROM management_system.leave_audit_events a
INNER JOIN management_system.leave_requests lr ON a.leave_request_id = lr.id
WHERE lr.reason LIKE 'SAMPLE:%';

DELETE FROM management_system.leave_requests WHERE reason LIKE 'SAMPLE:%';

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'ANNUAL', '2026-12-14', '2026-12-16', NULL, NULL,
    'SAMPLE: Family travel (pending manager)', 'PENDING_MANAGER',
    '2026-11-28 10:00:00.000000', NULL, NULL, NULL
);

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'ANNUAL', '2026-12-21', '2026-12-22', NULL, NULL,
    'SAMPLE: Personal errands', 'INFO_REQUIRED',
    '2026-11-27 09:15:00.000000', @mgr,
    'Please clarify coverage plan for your tickets', '2026-11-27 11:00:00.000000'
);

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'ANNUAL', '2026-12-07', '2026-12-08', NULL, NULL,
    'SAMPLE: Approved short break', 'APPROVED',
    '2026-11-20 08:30:00.000000', @mgr,
    'Approved for coverage plan', '2026-11-20 16:00:00.000000'
);

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'ANNUAL', '2026-11-10', '2026-11-11', NULL, NULL,
    'SAMPLE: Conference travel', 'REJECTED',
    '2026-11-01 12:00:00.000000', @mgr,
    'Team blackout / delivery week', '2026-11-02 09:00:00.000000'
);

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'SICK', '2026-12-02', '2026-12-03', NULL, NULL,
    'SAMPLE: Flu symptoms', 'PENDING_HR',
    '2026-11-28 14:20:00.000000', @mgr,
    'Manager approved; waiting HR', '2026-11-28 15:00:00.000000'
);

INSERT INTO management_system.leave_requests (
    employee_id, leave_type, from_date, to_date, from_time, to_time,
    reason, status, created_at, decided_by_id, decision_note, decided_at
) VALUES (
    @emp, 'HALF_DAY', '2026-12-29', '2026-12-29', NULL, NULL,
    'SAMPLE: Half-day (cancelled)', 'CANCELLED',
    '2026-11-25 10:00:00.000000', @emp,
    'Cancelled by employee', '2026-11-25 18:00:00.000000'
);

UPDATE management_system.users
SET annual_balance = 24
WHERE id = @emp;

INSERT INTO management_system.leave_audit_events (leave_request_id, actor_id, action, from_status, to_status, comment, created_at)
SELECT lr.id, @emp, 'SUBMITTED', NULL, 'PENDING_MANAGER', 'SAMPLE seed submit', lr.created_at
FROM management_system.leave_requests lr WHERE lr.reason LIKE 'SAMPLE:%';

INSERT INTO management_system.leave_audit_events (leave_request_id, actor_id, action, from_status, to_status, comment, created_at)
SELECT lr.id, @mgr, 'MANAGER_APPROVED', 'PENDING_MANAGER', 'APPROVED', lr.decision_note, lr.decided_at
FROM management_system.leave_requests lr
WHERE lr.reason = 'SAMPLE: Approved short break';

INSERT INTO management_system.leave_audit_events (leave_request_id, actor_id, action, from_status, to_status, comment, created_at)
SELECT lr.id, @mgr, 'MANAGER_REJECTED', 'PENDING_MANAGER', 'REJECTED', lr.decision_note, lr.decided_at
FROM management_system.leave_requests lr
WHERE lr.reason = 'SAMPLE: Conference travel';

INSERT INTO management_system.leave_audit_events (leave_request_id, actor_id, action, from_status, to_status, comment, created_at)
SELECT lr.id, @mgr, 'INFO_REQUESTED', 'PENDING_MANAGER', 'INFO_REQUIRED', lr.decision_note, lr.decided_at
FROM management_system.leave_requests lr
WHERE lr.reason = 'SAMPLE: Personal errands';

INSERT INTO management_system.app_notifications (user_id, title, message, read_flag, leave_request_id, created_at)
SELECT @mgr, 'New leave request', 'emp01 submitted SAMPLE pending leave', b'0', lr.id, NOW(6)
FROM management_system.leave_requests lr WHERE lr.reason = 'SAMPLE: Family travel (pending manager)';

INSERT INTO management_system.app_notifications (user_id, title, message, read_flag, leave_request_id, created_at)
SELECT @emp, 'More information required', 'Manager asked for coverage plan on SAMPLE personal errands', b'0', lr.id, NOW(6)
FROM management_system.leave_requests lr WHERE lr.reason = 'SAMPLE: Personal errands';

INSERT INTO management_system.app_notifications (user_id, title, message, read_flag, leave_request_id, created_at)
SELECT @emp, 'Leave approved', 'SAMPLE short break was approved', b'0', lr.id, NOW(6)
FROM management_system.leave_requests lr WHERE lr.reason = 'SAMPLE: Approved short break';

SELECT 'Sample data loaded into management_system' AS result;
SELECT username, role, department, annual_balance, manager_id
FROM management_system.users
WHERE username IN ('emp01','manager01','hr01','admin');
SELECT id, leave_type, status, from_date, to_date, reason
FROM management_system.leave_requests
WHERE reason LIKE 'SAMPLE:%'
ORDER BY id;