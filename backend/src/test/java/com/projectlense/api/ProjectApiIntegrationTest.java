package com.projectlense.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.projectlense.api.entity.SubmissionType;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.entity.AuthSessionEntity;
import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.StudentGroupApprovalEntity;
import com.projectlense.api.notification.NotificationEventProcessor;
import com.projectlense.api.repository.AuthSessionRepository;
import com.projectlense.api.repository.EvaluationRubricRepository;
import com.projectlense.api.repository.RubricCriterionRepository;
import com.projectlense.api.repository.UserRepository;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import com.projectlense.api.repository.StudentGroupApprovalRepository;
import com.projectlense.api.service.EvaluationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectApiIntegrationTest {
    private static final String TEST_DB;
    static {
        try { TEST_DB = Files.createTempDirectory("projectlense-test-").resolve("projects.json").toString(); }
        catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:projectlense;MODE=MySQL;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("projectlense.legacy-db-file", () -> "");
        registry.add("projectlense.admin-token", () -> "test-admin-token");
        registry.add("projectlense.upload-dir", () -> Path.of(TEST_DB).getParent().resolve("uploads").toString());
        registry.add("projectlense.extract-dir", () -> Path.of(TEST_DB).getParent().resolve("extracted").toString());
        registry.add("GEMINI_API_KEY", () -> "");
        registry.add("OPENAI_API_KEY", () -> "");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired StudentGroupAllocationRepository allocations;
    @Autowired StudentGroupApprovalRepository studentApprovals;
    @Autowired AuthSessionRepository sessions;
    @Autowired EvaluationRubricRepository rubricRepository;
    @Autowired RubricCriterionRepository criterionRepository;
    @Autowired NotificationEventProcessor notificationProcessor;
    @Autowired com.projectlense.api.notification.NotificationService notificationService;

    @Test
    void notificationInboxIsPrivateAndRetainsReadAndArchiveState() throws Exception {
        String route = "/api/notifications";
        String key = "test-" + UUID.randomUUID();
        var type = com.projectlense.api.notification.NotificationType.ANNOUNCEMENT;
        var category = com.projectlense.api.notification.NotificationCategory.ANNOUNCEMENT;
        var priority = com.projectlense.api.notification.NotificationPriority.NORMAL;
        String title = "Private announcement " + key;
        for (int attempt = 0; attempt < 2; attempt++) {
            notificationService.users(key, type, List.of(faculty.getId()), admin.getId(), title,
                    "A notification for the assigned guide.", null, priority, category, null);
        }
        notificationProcessor.processPending();
        mvc.perform(get(route)).andExpect(status().isUnauthorized());
        String list = mvc.perform(get(route).with(as(faculty)).param("query", key).param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements", is(1)))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(list).path("content").get(0).path("id").asLong();
        mvc.perform(get(route + "/" + id).with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(patch(route + "/" + id + "/archive").with(as(otherFaculty))).andExpect(status().isNotFound());
        mvc.perform(get(route + "/unread-count").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count", is(1)));
        mvc.perform(patch(route + "/read-all").with(as(faculty))).andExpect(status().isNoContent());
        mvc.perform(get(route + "/" + id).with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.read", is(true)));
        mvc.perform(patch(route + "/" + id + "/unread").with(as(faculty))).andExpect(status().isOk());
        mvc.perform(patch(route + "/" + id + "/archive").with(as(faculty))).andExpect(status().isOk());
        mvc.perform(get(route + "/unread-count").with(as(faculty))).andExpect(jsonPath("$.count", is(0)));
        mvc.perform(get(route).with(as(faculty)).param("status", "ARCHIVED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].archived", is(true)));
        mvc.perform(patch(route + "/" + id + "/restore").with(as(faculty))).andExpect(status().isOk());
        mvc.perform(get(route + "/unread-count").with(as(faculty))).andExpect(jsonPath("$.count", is(1)));
        mvc.perform(get(route + "/stream")).andExpect(status().isUnauthorized());
        var stream = mvc.perform(get(route + "/stream").with(as(faculty)))
                .andExpect(request().asyncStarted()).andReturn();
        org.junit.jupiter.api.Assertions.assertTrue(stream.getResponse().getContentAsString().contains("event:notifications"));
        stream.getRequest().getAsyncContext().complete();
    }
    @MockitoBean EvaluationService evaluator;

    private UserEntity student;
    private UserEntity faculty;
    private UserEntity otherFaculty;
    private UserEntity admin;
    private static final java.util.concurrent.atomic.AtomicInteger TEST_ROLL = new java.util.concurrent.atomic.AtomicInteger(100);

    @Autowired com.projectlense.api.notification.AnnouncementService announcementScheduler;

    @Test
    void groupAnnouncementsStayPrivateUntilPublishedAndDoNotSendTwice() throws Exception {
        var allocation = allocations.findByStudentUser_Id(student.getId()).getFirst();
        allocation.setGroupNumber(9301);
        allocations.save(allocation);
        String title = "Notice " + UUID.randomUUID();
        Map<String, Object> draft = new java.util.LinkedHashMap<>(Map.of(
                "title", title, "message", "Bring the signed review checklist.",
                "category", "ANNOUNCEMENT", "priority", "HIGH", "audience", "GROUP",
                "academicYear", "2025-2026", "division", "C", "groupNumber", 9301));
        String payload = mapper.writeValueAsString(draft);
        mvc.perform(post("/api/admin/announcements").with(as(faculty))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/announcements/accounts").queryParam("query", student.getEmail()).with(as(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id", is(student.getId())));
        String body = mvc.perform(post("/api/admin/announcements").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status", is("DRAFT")))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(body).path("id").asLong();
        notificationProcessor.processPending();
        assertAnnouncementCount(student, title, 0);

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post("/api/admin/announcements/{id}/publish", id).with(as(admin)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("PUBLISHED")))
                    .andExpect(jsonPath("$.recipientCount", is(2)));
            notificationProcessor.processPending();
        }
        assertAnnouncementCount(student, title, 1);
        assertAnnouncementCount(faculty, title, 1);
        assertAnnouncementCount(otherFaculty, title, 0);

        String expiredTitle = "Expired notice " + UUID.randomUUID();
        draft.put("title", expiredTitle);
        draft.put("publishAt", java.time.Instant.now().plusSeconds(3600).toString());
        draft.put("expiresAt", java.time.Instant.now().plusSeconds(7200).toString());
        body = mvc.perform(post("/api/admin/announcements").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(draft)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long scheduledId = mapper.readTree(body).path("id").asLong();
        mvc.perform(post("/api/admin/announcements/{id}/publish", scheduledId).with(as(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("SCHEDULED")));
        notificationProcessor.processPending();
        assertAnnouncementCount(student, expiredTitle, 0);
        jdbc.update("update notification_announcements set publish_at = ?, expires_at = ? where id = ?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(7200)),
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(3600)), scheduledId);
        announcementScheduler.publishDue();
        org.junit.jupiter.api.Assertions.assertEquals("EXPIRED", jdbc.queryForObject(
                "select status from notification_announcements where id = ?", String.class, scheduledId));
        notificationProcessor.processPending();
        assertAnnouncementCount(student, expiredTitle, 0);
    }

    private void assertAnnouncementCount(UserEntity recipient, String title, int count) throws Exception {
        mvc.perform(get("/api/notifications").queryParam("category", "ANNOUNCEMENT")
                        .queryParam("query", title).with(as(recipient)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements", is(count)));
    }

    @BeforeEach
    void prepareUsersAndSeedRubrics() {
        String unique = UUID.randomUUID().toString();
        student = users.save(new UserEntity(UUID.randomUUID().toString(), "Test Student", "student-" + unique + "@example.test", "unused", "student", "Engineering"));
        faculty = users.save(new UserEntity(UUID.randomUUID().toString(), "Test Faculty", "faculty-" + unique + "@example.test", "unused", "faculty", "Engineering"));
        otherFaculty = users.save(new UserEntity(UUID.randomUUID().toString(), "Other Faculty", "other-" + unique + "@example.test", "unused", "faculty", "Engineering"));
        admin = users.save(new UserEntity(UUID.randomUUID().toString(), "Test Admin", "admin-" + unique + "@example.test", "unused", "admin", "Administration"));
        createSession(student); createSession(faculty); createSession(otherFaculty); createSession(admin);
        StudentGroupAllocationEntity existingGroup = new StudentGroupAllocationEntity();
        existingGroup.setRollNumber(String.format("BECO2526C%03d", TEST_ROLL.getAndIncrement()));
        existingGroup.setStudentName(student.getName()); existingGroup.setStudentUser(student);
        existingGroup.setDivision("C"); existingGroup.setBranch("Engineering"); existingGroup.setAcademicYear("2025-2026");
        existingGroup.setGroupNumber(900); existingGroup.setFacultyGuideName(faculty.getName()); existingGroup.setFacultyGuide(faculty);
        existingGroup = allocations.save(existingGroup);
        StudentGroupApprovalEntity approved = new StudentGroupApprovalEntity(existingGroup, student);
        approved.decide("APPROVED"); studentApprovals.save(approved);

        if (jdbc.queryForObject("SELECT COUNT(*) FROM project_review_stages", Integer.class) == 0) {
            jdbc.update("INSERT INTO project_review_stages (review_name, max_marks, is_active) VALUES ('Project Review 1', 15.00, TRUE), ('Project Review 2', 15.00, TRUE), ('Project Review 3 & 4', 20.00, TRUE)");
        }
        seedReviewCriteria();
        seedRubric(SubmissionType.PDF, "PDF Test Rubric");
        seedRubric(SubmissionType.ZIP, "ZIP Test Rubric");
    }

    @Test
    void facultySignupRequiresAdministratorDecisionBeforeLogin() throws Exception {
        String email = "request-" + UUID.randomUUID() + "@example.test";
        String password = "StrongFacultyPassword12";
        String signup = mapper.writeValueAsString(Map.of("name", "New Faculty", "email", email,
                "department", "Computer Engineering", "password", password));
        String response = mvc.perform(post("/api/auth/faculty-requests").contentType(MediaType.APPLICATION_JSON).content(signup))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status", is("PENDING")))
                .andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(response).get("id").asText();
        String credentials = mapper.writeValueAsString(Map.of("email", email, "password", password));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/faculty-requests").contentType(MediaType.APPLICATION_JSON).content(signup))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/admin/faculty-requests").with(as(faculty))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/faculty-requests").with(as(admin))).andExpect(status().isOk());
        mvc.perform(post("/api/admin/faculty-requests/" + id + "/approve").with(as(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("APPROVED")));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role", is("faculty")));
        mvc.perform(post("/api/admin/faculty-requests/" + id + "/reject").with(as(admin)))
                .andExpect(status().isConflict());

        String rejectedEmail = "reject-" + UUID.randomUUID() + "@example.test";
        String rejectedSignup = mapper.writeValueAsString(Map.of("name", "Rejected Faculty", "email", rejectedEmail,
                "department", "Engineering", "password", password));
        String rejectedResponse = mvc.perform(post("/api/auth/faculty-requests").contentType(MediaType.APPLICATION_JSON).content(rejectedSignup))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String rejectedId = mapper.readTree(rejectedResponse).get("id").asText();
        mvc.perform(post("/api/admin/faculty-requests/" + rejectedId + "/reject").with(as(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("REJECTED")));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", rejectedEmail, "password", password))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void routesRequireAuthenticationAndUnknownProjectIsHidden() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(jsonPath("$.service", is("ProjectLense AI Evaluation API")));
        mvc.perform(get("/api/projects/missing")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/projects/missing").with(as(admin)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail", is("Project not found")));
        UserEntity unassigned = users.save(new UserEntity(UUID.randomUUID().toString(), "Unassigned Student",
                "unassigned-" + UUID.randomUUID() + "@example.test", "unused", "student", "Engineering"));
        createSession(unassigned);
        mvc.perform(get("/api/auth/me").with(as(unassigned))).andExpect(status().isOk());
        mvc.perform(get("/api/student/approval-status").with(as(unassigned)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("UNASSIGNED")));
        mvc.perform(get("/api/projects").with(as(unassigned))).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").with(as(unassigned))).andExpect(status().isNoContent());
        StudentGroupAllocationEntity missingRequest = new StudentGroupAllocationEntity();
        missingRequest.setRollNumber(String.format("BECO2425C%03d", TEST_ROLL.getAndIncrement()));
        missingRequest.setStudentName(student.getName()); missingRequest.setStudentUser(student);
        missingRequest.setDivision("C"); missingRequest.setBranch("Engineering"); missingRequest.setAcademicYear("2024-2025");
        missingRequest.setGroupNumber(901); missingRequest.setFacultyGuideName("Unavailable Guide");
        allocations.save(missingRequest);
        mvc.perform(get("/api/student/approval-status").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("UNASSIGNED")));
        mvc.perform(get("/api/projects").with(as(student))).andExpect(status().isForbidden());
    }

    @Test
    void allocationsRequireAdminAndPreserveGroupAndGuideRules() throws Exception {
        String year = "2026-2027";
        String first = mapper.writeValueAsString(Map.of("rollNumber", "BECO2627C023", "studentName", "Test Student",
                "division", "C", "branch", "Computer Engineering", "academicYear", year,
                "groupNumber", 43, "facultyGuideName", faculty.getName(), "facultyGuideId", faculty.getId(),
                "studentUserId", student.getId()));
        mvc.perform(post("/api/admin/student-allocations").with(as(student)).contentType(MediaType.APPLICATION_JSON).content(first))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/student-allocations").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(first))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.groupNumber", is(43)));
        mvc.perform(post("/api/admin/student-allocations").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(first))
                .andExpect(status().isConflict());
        String conflicting = mapper.writeValueAsString(Map.of("rollNumber", "BECO2627C024", "studentName", "Another Student",
                "division", "C", "branch", "Computer Engineering", "academicYear", year,
                "groupNumber", 43, "facultyGuideName", otherFaculty.getName()));
        mvc.perform(post("/api/admin/student-allocations").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(conflicting))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/groups/43/students").with(as(admin)).param("academicYear", year).param("division", "C"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].rollNumber", is("BECO2627C023")));
        String queued = mvc.perform(get("/api/faculty/student-approvals").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long queuedId = 0;
        for (JsonNode item : mapper.readTree(queued)) {
            if ("BECO2627C023".equals(item.path("rollNumber").asText())) queuedId = item.path("id").asLong();
        }
        org.junit.jupiter.api.Assertions.assertTrue(queuedId > 0);
        mvc.perform(post("/api/faculty/student-approvals/" + queuedId + "/approve").with(as(faculty)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/student/my-allocation").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].groupNumber", org.hamcrest.Matchers.hasItem(43)));
        mvc.perform(get("/api/faculty/my-groups").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].studentName", is("Test Student")));
        String project = mapper.writeValueAsString(Map.of("title", "Allocated Project " + UUID.randomUUID(),
                "academicYear", "2099-2100", "facultyGuide", otherFaculty.getId(), "department", "Wrong Department"));
        String projectResponse = mvc.perform(post("/api/projects").with(as(student))
                .contentType(MediaType.APPLICATION_JSON).content(project))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.project.group_number", is("43")))
                .andExpect(jsonPath("$.project.academic_year", is(year)))
                .andExpect(jsonPath("$.project.faculty_id", is(faculty.getId())))
                .andExpect(jsonPath("$.project.department", is("Computer Engineering")))
                .andReturn().getResponse().getContentAsString();
        String projectId = mapper.readTree(projectResponse).path("project").path("id").asText();
        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM project_members WHERE project_id = ? AND student_id = ?", Integer.class, projectId, student.getId()));
        String validImportRow = mapper.writeValueAsString(Map.of("rollNumber", "BECO2627C099", "studentName", "Second Student",
                "division", "C", "branch", "Computer Engineering", "academicYear", year,
                "groupNumber", 44, "facultyGuideName", faculty.getName()));
        mvc.perform(post("/api/admin/student-allocations/import").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"records\":[" + validImportRow + "," + validImportRow.replace("BECO2627C099", "BECO2627") + "]}"))
                .andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM student_group_allocation WHERE roll_number = 'BECO2627C099'", Integer.class));
        mvc.perform(post("/api/admin/student-allocations/import").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"records\":[" + validImportRow + "]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imported", is(1)));
    }

    @Test
    void studentSignupLinksOfficialGroupAndOnlyAssignedGuideCanDecide() throws Exception {
        String year = "2026-2027";
        String roll = "BECO2627C888";
        String allocation = mapper.writeValueAsString(Map.of("rollNumber", roll, "studentName", "New Group Student",
                "division", "C", "branch", "Computer Engineering", "academicYear", year,
                "groupNumber", 88, "facultyGuideName", faculty.getName(), "facultyGuideId", faculty.getId()));
        mvc.perform(post("/api/admin/student-allocations").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(allocation))
                .andExpect(status().isCreated());
        String signup = mapper.writeValueAsString(Map.of("name", "New Group Student", "email", "new-group-" + UUID.randomUUID() + "@example.test",
                "password", "StrongStudentPassword12", "department", "Computer Engineering", "rollNumber", roll, "academicYear", year));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(signup.replace(roll, "BECO2627C990"))).andExpect(status().isBadRequest());
        String registration = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(signup.replace("New Group Student", "Preferred Student Name")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role", is("student")))
                .andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(registration).path("token").asText();
        mvc.perform(get("/api/student/approval-status").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.groupNumber", is(88)))
                .andExpect(jsonPath("$.status", is("PENDING")));
        mvc.perform(get("/api/student/my-allocation").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        String project = mapper.writeValueAsString(Map.of("title", "Approval gated project " + UUID.randomUUID()));
        mvc.perform(post("/api/projects").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(project)).andExpect(status().isForbidden());
        String response = mvc.perform(get("/api/faculty/student-approvals").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].groupNumber", is(88)))
                .andExpect(jsonPath("$[0].studentName", is("Preferred Student Name")))
                .andExpect(jsonPath("$[0].officialStudentName", is("New Group Student")))
                .andExpect(jsonPath("$[0].nameMatchesAllocation", is(false)))
                .andReturn().getResponse().getContentAsString();
        long approvalId = mapper.readTree(response).get(0).path("id").asLong();
        mvc.perform(get("/api/faculty/student-approvals").with(as(otherFaculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.empty()));
        mvc.perform(post("/api/faculty/student-approvals/" + approvalId + "/approve").with(as(otherFaculty)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/faculty/student-approvals/" + approvalId + "/approve").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("APPROVED")));
        mvc.perform(get("/api/student/my-allocation").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].groupNumber", is(88)));
        mvc.perform(post("/api/faculty/student-approvals/" + approvalId + "/reject").with(as(faculty)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/projects").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(project)).andExpect(status().isCreated());

        String rejectedRoll = "BECO2627C889";
        mvc.perform(post("/api/admin/student-allocations").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                .content(allocation.replace(roll, rejectedRoll).replace("New Group Student", "Rejected Group Student")))
                .andExpect(status().isCreated());
        String rejectedSignup = signup.replace(roll, rejectedRoll).replace("New Group Student", "Rejected Group Student")
                .replace("new-group-", "rejected-group-");
        String rejectedRegistration = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(rejectedSignup))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String rejectedToken = mapper.readTree(rejectedRegistration).path("token").asText();
        String pending = mvc.perform(get("/api/faculty/student-approvals").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long rejectedApprovalId = mapper.readTree(pending).get(0).path("id").asLong();
        mvc.perform(post("/api/faculty/student-approvals/" + rejectedApprovalId + "/reject").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("REJECTED")));
        mvc.perform(post("/api/projects").header("Authorization", "Bearer " + rejectedToken)
                .contentType(MediaType.APPLICATION_JSON).content(project)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/groups/88/guide").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("academicYear", year, "division", "C",
                        "facultyGuideName", otherFaculty.getName(), "facultyGuideId", otherFaculty.getId()))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/faculty/student-approvals").with(as(otherFaculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status", is("PENDING")));
        mvc.perform(post("/api/faculty/student-approvals/" + approvalId + "/approve").with(as(faculty)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminImportApiRequiresConfiguredTokenAndExistingImportStillWorks() throws Exception {
        mvc.perform(get("/api/v1/admin/excel-imports/missing")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/excel-imports/missing").header("X-Admin-Token", "test-admin-token"))
                .andExpect(status().isNotFound());

        MockMultipartFile workbook = new MockMultipartFile("file", "registration.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", sampleWorkbook());
        String response = mvc.perform(multipart("/api/v1/admin/excel-imports").file(workbook)
                        .header("X-Admin-Token", "test-admin-token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRecords", is(1)))
                .andExpect(jsonPath("$.validRecords", is(1))).andReturn().getResponse().getContentAsString();
        String jobId = mapper.readTree(response).path("jobId").asText();
        mvc.perform(get("/api/v1/admin/excel-imports/" + jobId + "/preview").header("X-Admin-Token", "test-admin-token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.records[0].title", is("Imported Test Project")));
        mvc.perform(post("/api/v1/admin/excel-imports/" + jobId + "/approve").header("X-Admin-Token", "test-admin-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"corrections\":{}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imported", is(1)));
        mvc.perform(get("/api/projects").with(as(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].title", is("Imported Test Project")));
    }

    @Test
    void pdfWorkflowIsGatedByThreeGroupReviewsAndRequiresFacultyApproval() throws Exception {
        String id = createProject("PDF workflow " + UUID.randomUUID());
        upload(id, new MockMultipartFile("file", "sample.pdf", "application/pdf", samplePdf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.submissionType", is("PDF")));
        notificationProcessor.processPending();
        mvc.perform(get("/api/notifications").param("category", "PROJECT_TITLE").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("PROJECT_TITLE_SUBMITTED")))
                .andExpect(jsonPath("$.content[0].actionUrl", is("/faculty/projects/" + id)));
        for (UserEntity recipient : List.of(student, faculty)) {
            mvc.perform(get("/api/notifications").param("category", "PROJECT_SUBMISSION").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("SUBMISSION_UPLOADED")))
                    .andExpect(jsonPath("$.content[0].message", org.hamcrest.Matchers.containsString("PDF report")));
        }
        mvc.perform(get("/api/projects/" + id + "/submissions").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].submissionType", is("PDF")));

        JsonNode stages = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("all be completed")));
        int firstStageId = stages.get(0).path("id").asInt();
        mvc.perform(put("/api/admin/review-stages/" + firstStageId).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxMarks\":25}"))
                .andExpect(status().isConflict());
        var invalidSheet = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(stages.get(0), 1));
        ((com.fasterxml.jackson.databind.node.ObjectNode) invalidSheet.path("criterionMarks").get(0))
                .put("awardedMarks", 4);
        mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty)).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(invalidSheet)))
                .andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertEquals(3, stages.size());
        for (JsonNode stage : stages) {
            mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty)).contentType(MediaType.APPLICATION_JSON)
                            .content(reviewPayload(stage, 1)))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":" + firstStageId + ",\"marksObtained\":1}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/review-stages/" + firstStageId).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxMarks\":0.50}"))
                .andExpect(status().isConflict());

        mockValidLlm(SubmissionType.PDF, 88);
        String evaluationResponse = mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.submissionType", is("PDF")))
                .andExpect(jsonPath("$.rubricName", is("PDF Test Rubric")))
                .andExpect(jsonPath("$.totalMarks", is(88.0)))
                .andExpect(jsonPath("$.reviewMarks", is(16.0)))
                .andExpect(jsonPath("$.finalMarks", is(69.33)))
                .andReturn().getResponse().getContentAsString();
        int evaluationId = mapper.readTree(evaluationResponse).path("evaluationId").asInt();
        notificationProcessor.processPending();
        mvc.perform(get("/api/notifications").param("category", "AI_EVALUATION").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("AI_COMPLETED")))
                .andExpect(jsonPath("$.content[0].message", org.hamcrest.Matchers.endsWith("is complete and awaits faculty approval.")))
                .andExpect(jsonPath("$.content[0].totalMarks").doesNotExist());
        mvc.perform(get("/api/projects").with(as(faculty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].ai_evaluation.overall_score").value(org.hamcrest.Matchers.hasItem(88.0)));
        mvc.perform(get("/api/evaluations/" + evaluationId).with(as(student))).andExpect(status().isNotFound());
        mvc.perform(post("/api/evaluations/" + evaluationId + "/approve").with(as(otherFaculty)))
                .andExpect(status().isForbidden());
        String scoreEdit = "{\"aiScore\":90,\"finalScore\":75.5,\"reason\":\"Faculty moderation after presentation\"}";
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(student))
                .contentType(MediaType.APPLICATION_JSON).content(scoreEdit)).andExpect(status().isForbidden());
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(otherFaculty))
                .contentType(MediaType.APPLICATION_JSON).content(scoreEdit)).andExpect(status().isForbidden());
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content(scoreEdit)).andExpect(status().isForbidden());
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aiScore\":90,\"finalScore\":75.5}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aiScore\":101,\"finalScore\":75.5,\"reason\":\"Invalid range\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(scoreEdit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalMarks", is(90)))
                .andExpect(jsonPath("$.finalMarks", is(75.5)))
                .andExpect(jsonPath("$.generatedTotalMarks", is(88.0)))
                .andExpect(jsonPath("$.generatedFinalMarks", is(69.33)))
                .andExpect(jsonPath("$.details[0].awardedMarks", is(88.0)));
        mvc.perform(get("/api/evaluations/" + evaluationId + "/score-history").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].oldAiMarks", is(88.0)))
                .andExpect(jsonPath("$[0].newFinalMarks", is(75.5)));
        mvc.perform(post("/api/evaluations/" + evaluationId + "/approve").with(as(faculty))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"feedback\":\"Approved after review\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("APPROVED")));
        notificationProcessor.processPending();
        for (UserEntity recipient : List.of(student, faculty, admin)) {
            mvc.perform(get("/api/notifications").param("category", "FINAL_RESULT").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("FINAL_RESULT_PUBLISHED")));
        }
        mvc.perform(put("/api/evaluations/" + evaluationId + "/scores").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(scoreEdit)).andExpect(status().isConflict());
        mvc.perform(get("/api/projects/" + id + "/evaluation").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("APPROVED")))
                .andExpect(jsonPath("$.totalMarks", is(90.0)))
                .andExpect(jsonPath("$.finalMarks", is(75.5)))
                .andExpect(jsonPath("$.details[0].awardedMarks", is(88.0)));
        JsonNode currentReviews = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        var revisedFirst = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(currentReviews.get(0), 1));
        ((com.fasterxml.jackson.databind.node.ObjectNode) revisedFirst.path("criterionMarks").get(0)).put("awardedMarks", 2);
        revisedFirst.put("updateReason", "More evidence reviewed");
        mvc.perform(put("/api/projects/" + id + "/reviews/" + currentReviews.get(0).path("recordId").asInt())
                .with(as(faculty)).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(revisedFirst)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/projects/" + id + "/evaluation").with(as(student))).andExpect(status().isNotFound());
        mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewMarks", is(17.0)))
                .andExpect(jsonPath("$.finalMarks", is(70.0)));
        upload(id, new MockMultipartFile("file", "updated.pdf", "application/pdf", samplePdf()))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/projects/" + id + "/evaluation").with(as(student))).andExpect(status().isNotFound());

        var rubric = rubricRepository.findBySubmissionTypeOrderByVersionDesc(SubmissionType.PDF).get(0);
        String update = "{\"name\":\"Changed PDF rubric\",\"submissionType\":\"PDF\",\"description\":\"Updated\",\"totalMarks\":100,\"active\":true,\"criteria\":[{\"name\":\"Overall quality\",\"description\":\"Changed content\",\"maxMarks\":100,\"subcriteria\":[]}]}";
        mvc.perform(put("/api/rubrics/" + rubric.getId()).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isConflict());
    }

    @Test
    void groupReviewDraftCompletionHistoryAndPdfAreSharedWithMembers() throws Exception {
        String id = createProject("Group review " + UUID.randomUUID());
        UserEntity member = users.save(new UserEntity(UUID.randomUUID().toString(), "Second Member",
                "second-" + UUID.randomUUID() + "@example.test", "unused", "student", "Engineering"));
        createSession(member);
        StudentGroupAllocationEntity row = new StudentGroupAllocationEntity();
        row.setRollNumber(String.format("BECO2526C%03d", TEST_ROLL.getAndIncrement()));
        row.setStudentName(member.getName()); row.setStudentUser(member);
        row.setDivision("C"); row.setBranch("Engineering"); row.setAcademicYear("2025-2026");
        row.setGroupNumber(900); row.setFacultyGuideName(faculty.getName()); row.setFacultyGuide(faculty);
        row = allocations.save(row);
        StudentGroupApprovalEntity memberApproval = new StudentGroupApprovalEntity(row, member);
        memberApproval.decide("APPROVED"); studentApprovals.save(memberApproval);
        mvc.perform(multipart("/api/projects/" + id + "/submissions")
                .file(new MockMultipartFile("file", "sample.pdf", "application/pdf", samplePdf())).with(as(member)))
                .andExpect(status().isForbidden());

        JsonNode stages = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].groupMembers").isArray())
                .andReturn().getResponse().getContentAsString());
        JsonNode first = stages.get(0);
        var draft = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(first, 2));
        draft.put("status", "DRAFT");
        int recordId = mapper.readTree(mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(draft)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.marksObtained", is(10)))
                .andReturn().getResponse().getContentAsString()).path("recordId").asInt();
        mvc.perform(get("/api/projects/" + id + "/reviews").with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status", is("PENDING")))
                .andExpect(jsonPath("$[0].marksObtained").value(org.hamcrest.Matchers.nullValue()));
        mvc.perform(put("/api/projects/" + id + "/reviews/" + recordId).with(as(otherFaculty))
                .contentType(MediaType.APPLICATION_JSON).content(reviewPayload(first, 2)))
                .andExpect(status().isForbidden());
        notificationProcessor.processPending();
        for (UserEntity recipient : List.of(student, member, otherFaculty)) {
            mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements", is(0)));
        }
        mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("REVIEW_DRAFT_SAVED")));
        var completed = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(first, 2));
        completed.put("updateReason", "Final review confirmed");
        mvc.perform(put("/api/projects/" + id + "/reviews/" + recordId).with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(completed)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status", is("COMPLETED")));
        mvc.perform(get("/api/projects/" + id + "/reviews").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].marksObtained", is(10.0)));
        mvc.perform(get("/api/projects/" + id + "/reviews").with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].marksObtained", is(10.0)));
        notificationProcessor.processPending();
        String firstRecipientNotice = mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("REVIEW_MARKS_PUBLISHED")))
                .andExpect(jsonPath("$.content[0].message", org.hamcrest.Matchers.containsString("10/15")))
                .andReturn().getResponse().getContentAsString();
        long noticeId = mapper.readTree(firstRecipientNotice).path("content").get(0).path("id").asLong();
        mvc.perform(patch("/api/notifications/" + noticeId + "/read").with(as(student)))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").param("status", "UNREAD").with(as(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements", is(0)));
        mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").param("status", "UNREAD").with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("REVIEW_MARKS_PUBLISHED")))
                .andExpect(jsonPath("$.content[0].read", is(false)));
        var updated = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(first, 2));
        ((com.fasterxml.jackson.databind.node.ObjectNode) updated.path("criterionMarks").get(0)).put("awardedMarks", 3);
        updated.put("updateReason", "Additional supporting evidence");
        mvc.perform(put("/api/projects/" + id + "/reviews/" + recordId).with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(updated)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.marksObtained", is(11)));
        mvc.perform(get("/api/projects/" + id + "/reviews/" + recordId + "/history").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].oldMarks", is(2.0)))
                .andExpect(jsonPath("$[0].newMarks", is(3.0)));
        notificationProcessor.processPending();
        for (UserEntity recipient : List.of(student, member, admin)) {
            mvc.perform(get("/api/notifications").param("category", "REVIEW_MARKS").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("REVIEW_MARKS_UPDATED")))
                    .andExpect(jsonPath("$.content[0].message", org.hamcrest.Matchers.containsString("10/15 to 11/15")));
        }
        byte[] pdf = mvc.perform(get("/api/projects/" + id + "/reviews/" + recordId + "/sheet").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        org.junit.jupiter.api.Assertions.assertTrue(pdf.length > 100);
        org.junit.jupiter.api.Assertions.assertEquals("%PDF", new String(pdf, 0, 4));
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
            String sheetText = new org.apache.pdfbox.text.PDFTextStripper().getText(document);
            org.junit.jupiter.api.Assertions.assertTrue(sheetText.contains("Problem Definition and Scope of the Project"));
            org.junit.jupiter.api.Assertions.assertTrue(sheetText.contains("Second Member"));
            org.junit.jupiter.api.Assertions.assertFalse(sheetText.contains("Student Signature"));
        }
    }

    @Test
    void updatedGroupMarksPreventApprovalOfAnOldAiRecommendation() throws Exception {
        String id = createProject("Outdated recommendation " + UUID.randomUUID());
        upload(id, new MockMultipartFile("file", "sample.pdf", "application/pdf", samplePdf()))
                .andExpect(status().isCreated());
        JsonNode stages = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andReturn().getResponse().getContentAsString());
        for (JsonNode stage : stages) mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content(reviewPayload(stage, 1)))
                .andExpect(status().isCreated());
        mockValidLlm(SubmissionType.PDF, 80);
        int oldEvaluationId = mapper.readTree(mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("evaluationId").asInt();
        JsonNode saved = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andReturn().getResponse().getContentAsString());
        var revised = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(reviewPayload(saved.get(0), 1));
        ((com.fasterxml.jackson.databind.node.ObjectNode) revised.path("criterionMarks").get(0)).put("awardedMarks", 2);
        revised.put("updateReason", "Updated supporting evidence");
        mvc.perform(put("/api/projects/" + id + "/reviews/" + saved.get(0).path("recordId").asInt())
                .with(as(faculty)).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(revised)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/evaluations/" + oldEvaluationId + "/approve").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void zipSubmissionSelectsZipRubricAndMalformedLlmResponseIsRejected() throws Exception {
        String id = createProject("ZIP workflow " + UUID.randomUUID());
        upload(id, new MockMultipartFile("file", "project.zip", "application/zip", sampleZip()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.submissionType", is("ZIP")));
        notificationProcessor.processPending();
        mvc.perform(get("/api/notifications").param("category", "PROJECT_SUBMISSION").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("SUBMISSION_UPLOADED")))
                .andExpect(jsonPath("$.content[0].message", org.hamcrest.Matchers.containsString("ZIP archive")));
        JsonNode stages = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        for (JsonNode stage : stages) {
            mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty)).contentType(MediaType.APPLICATION_JSON)
                            .content(reviewPayload(stage, 1)))
                    .andExpect(status().isCreated());
        }

        doAnswer(invocation -> "not valid JSON")
                .when(evaluator).evaluateRubricPrompt(anyString());
        mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail", org.hamcrest.Matchers.containsString("valid rubric evaluation")));
        notificationProcessor.processPending();
        for (UserEntity recipient : List.of(student, faculty, admin)) {
            mvc.perform(get("/api/notifications").param("category", "ERROR").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].type", is("AI_FAILED")))
                    .andExpect(jsonPath("$.content[0].message",
                            org.hamcrest.Matchers.endsWith("could not be completed. The assigned guide can retry it.")));
        }

        mockValidLlm(SubmissionType.ZIP, 91);
        mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.submissionType", is("ZIP")))
                .andExpect(jsonPath("$.rubricName", is("ZIP Test Rubric"))).andExpect(jsonPath("$.totalMarks", is(91.0)));
    }

    @Test
    void unassignedFacultyCannotEnterReviewsAndInvalidProjectFieldsAreRejected() throws Exception {
        String id = createProject("Access workflow " + UUID.randomUUID());
        UserEntity sameNameFaculty = users.save(new UserEntity(UUID.randomUUID().toString(), faculty.getName(),
                "same-name-" + UUID.randomUUID() + "@example.test", "unused", "faculty", "Engineering"));
        createSession(sameNameFaculty);
        mvc.perform(get("/api/projects/" + id).with(as(sameNameFaculty))).andExpect(status().isNotFound());
        mvc.perform(post("/api/projects/" + id + "/reviews").with(as(otherFaculty)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":1,\"marksObtained\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/projects").with(as(student)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.detail").isArray());
        mvc.perform(get("/api/rubrics").with(as(student))).andExpect(status().isForbidden());
        mvc.perform(get("/api/rubrics").with(as(admin))).andExpect(status().isOk());
        mvc.perform(post("/api/projects/" + id + "/approve").with(as(faculty)))
                .andExpect(status().isGone());
    }

    @Test
    void completedEvaluationCannotBeApprovedAfterNewSubmission() throws Exception {
        String id = createProject("Stale evaluation " + UUID.randomUUID());
        upload(id, new MockMultipartFile("file", "first.pdf", "application/pdf", samplePdf()))
                .andExpect(status().isCreated());
        JsonNode stages = mapper.readTree(mvc.perform(get("/api/projects/" + id + "/reviews").with(as(faculty)))
                .andReturn().getResponse().getContentAsString());
        for (JsonNode stage : stages) {
            mvc.perform(post("/api/projects/" + id + "/reviews").with(as(faculty))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(reviewPayload(stage, 1)))
                    .andExpect(status().isCreated());
        }
        mockValidLlm(SubmissionType.PDF, 80);
        int evaluationId = mapper.readTree(mvc.perform(post("/api/projects/" + id + "/evaluate").with(as(faculty)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("evaluationId").asInt();
        upload(id, new MockMultipartFile("file", "newer.pdf", "application/pdf", samplePdf()))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/evaluations/" + evaluationId + "/approve").with(as(faculty))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void administratorCanCreateAndEditAnUnusedRubricVersion() throws Exception {
        String create = "{\"name\":\"Draft PDF rubric\",\"submissionType\":\"PDF\",\"description\":\"Draft rubric\",\"totalMarks\":100,\"active\":false,\"criteria\":[{\"name\":\"Overall quality\",\"description\":\"Evidence-supported quality\",\"maxMarks\":100,\"subcriteria\":[]}]}";
        String created = mvc.perform(post("/api/rubrics").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version", is(2))).andReturn().getResponse().getContentAsString();
        int rubricId = mapper.readTree(created).path("id").asInt();
        String update = "{\"name\":\"Draft PDF rubric\",\"submissionType\":\"PDF\",\"description\":\"Updated draft description\",\"totalMarks\":100,\"active\":false,\"criteria\":[{\"name\":\"Overall quality\",\"description\":\"Updated criterion description\",\"maxMarks\":100,\"subcriteria\":[]}]}";
        mvc.perform(put("/api/rubrics/" + rubricId).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description", is("Updated draft description")))
                .andExpect(jsonPath("$.criteria[0].description", is("Updated criterion description")));
    }

    @Test
    void legacyUploadRejectsUnsupportedFileTypesWithoutBypassingSubmissionRules() throws Exception {
        MockMultipartFile bad = new MockMultipartFile("report", "sample.txt", "text/plain", "x".getBytes());
        mvc.perform(multipart("/api/projects/upload").file(bad).with(as(student))
                        .param("title", "Invalid format " + UUID.randomUUID()).param("description", "Test")
                        .param("academic_year", "2026-27").param("faculty_guide", faculty.getId()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").exists());
        notificationProcessor.processPending();
        for (UserEntity recipient : List.of(student, faculty)) {
            mvc.perform(get("/api/notifications").param("category", "PROJECT_TITLE").with(as(recipient)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements", is(0)));
        }
        mvc.perform(multipart("/api/projects/upload").with(as(student)))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.detail").isArray());
        mvc.perform(multipart("/api/projects/upload")
                        .file(new MockMultipartFile("report", "sample.pdf", "application/pdf", samplePdf()))
                        .with(as(student)).param("title", "Automatic guide upload " + UUID.randomUUID())
                        .param("description", "Evidence for the assigned guide"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.faculty_id", is(faculty.getId())))
                .andExpect(jsonPath("$.project.academic_year", is("2025-2026")))
                .andExpect(jsonPath("$.project.department", is("Engineering")));
    }

    private String createProject(String title) throws Exception {
        String body = mapper.writeValueAsString(Map.of("title", title, "description", "An academic project test.",
                "department", "Engineering", "academicYear", "2026-27", "facultyGuide", faculty.getId()));
        String response = mvc.perform(post("/api/projects").with(as(student)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).path("project").path("id").asText();
    }

    private org.springframework.test.web.servlet.ResultActions upload(String projectId, MockMultipartFile file) throws Exception {
        return mvc.perform(multipart("/api/projects/" + projectId + "/submissions").file(file).with(as(student)));
    }

    private RequestPostProcessor as(UserEntity user) {
        return request -> { request.addHeader("Authorization", "Bearer " + tokenFor(user)); return request; };
    }

    private final java.util.Map<String, String> tokens = new java.util.HashMap<>();
    private void createSession(UserEntity user) {
        String token = UUID.randomUUID().toString();
        tokens.put(user.getId(), token);
        sessions.save(new AuthSessionEntity(sha256(token), user, java.time.Instant.now().plusSeconds(3600)));
    }
    private String tokenFor(UserEntity user) { return tokens.get(user.getId()); }
    private static String sha256(String value) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private void seedRubric(SubmissionType type, String name) {
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM evaluation_rubrics WHERE submission_type = ?", Integer.class, type.name());
        if (existing != null && existing > 0) return;
        jdbc.update("INSERT INTO evaluation_rubrics (rubric_name, submission_type, description, total_marks, `version`, is_active, created_at, updated_at) VALUES (?, ?, ?, 100.00, 1, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", name, type.name(), "Integration test rubric");
        Integer rubricId = jdbc.queryForObject("SELECT rubric_id FROM evaluation_rubrics WHERE submission_type = ? AND `version` = 1", Integer.class, type.name());
        jdbc.update("INSERT INTO rubric_criteria (rubric_id, criterion_name, description, max_marks, display_order) VALUES (?, ?, ?, 100.00, 1)", rubricId, "Overall quality", "Measures the quality supported by submission evidence.");
    }

    private void mockValidLlm(SubmissionType type, int awardedMarks) throws Exception {
        doAnswer(invocation -> {
            var rubric = rubricRepository.findBySubmissionTypeAndActiveTrueOrderByVersionDesc(type).get(0);
            var criteria = criterionRepository.findByRubric_IdOrderByDisplayOrderAscIdAsc(rubric.getId());
            List<Map<String, Object>> rows = new ArrayList<>();
            for (var criterion : criteria) rows.add(Map.of("criterionId", criterion.getId(), "awardedMarks", awardedMarks,
                    "justification", "The submitted evidence supports this mark.", "improvementSuggestions", "Add more measured validation."));
            return mapper.writeValueAsString(Map.of("evaluation", rows, "overallFeedback", "The project has evidence-backed strengths and clear next steps."));
        }).when(evaluator).evaluateRubricPrompt(anyString());
    }

    private byte[] sampleZip() throws Exception {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("src/Main.java")); zip.write("class Main {\n}\n".getBytes()); zip.closeEntry();
            zip.putNextEntry(new ZipEntry("README.md")); zip.write("# Demo\n".getBytes()); zip.closeEntry();
            zip.finish(); return bytes.toByteArray();
        }
    }

    private String reviewPayload(JsonNode stage, int mark) throws Exception {
        List<Map<String, Object>> criterionMarks = new ArrayList<>();
        for (JsonNode criterion : stage.path("criteria")) {
            criterionMarks.add(Map.of("criterionId", criterion.path("criterionId").asInt(),
                    "awardedMarks", mark, "remarks", "Supported by the submitted work"));
        }
        return mapper.writeValueAsString(Map.of("reviewId", stage.path("id").asInt(),
                "criterionMarks", criterionMarks, "status", "COMPLETED",
                "synopsisSubmitted", true, "fieldVisitDone", true,
                "researchPapersReviewed", 12, "feedback", "Progress recorded"));
    }

    private void seedReviewCriteria() {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM project_review_criteria", Integer.class) != 0) return;
        String[][] rows = {
                {"Project Review 1", "problemDefinition", "Problem Definition and Scope of the Project", "3"},
                {"Project Review 1", "existingSystems", "Study of the Existing Systems", "3"},
                {"Project Review 1", "methodology", "Methodology of the Proposed Work", "3"},
                {"Project Review 1", "feasibility", "Feasibility of Project Proposal", "3"},
                {"Project Review 1", "attendance", "Attendance", "3"},
                {"Project Review 2", "literatureReview", "Literature Review and Research Gap", "3"},
                {"Project Review 2", "designDiagrams", "Design Diagrams", "3"},
                {"Project Review 2", "papersReviewed", "No. of Papers Reviewed (10-15 Papers)", "3"},
                {"Project Review 2", "fieldVisit", "Field Visit Done", "3"},
                {"Project Review 2", "projectWorkbook", "Project Workbook", "3"},
                {"Project Review 3 & 4", "domainAnalysis", "Domain Analysis, Problem Categorization and Stakeholder Identification", "3"},
                {"Project Review 3 & 4", "requirements", "Requirement Specification and Traceability", "4"},
                {"Project Review 3 & 4", "architecture", "System Architecture and Module Integration", "3"},
                {"Project Review 3 & 4", "modeling", "Structural and Behavioral Modeling", "4"},
                {"Project Review 3 & 4", "presentation", "Project Presentation, Demonstration, Teamwork and Communication Skill", "3"},
                {"Project Review 3 & 4", "documentation", "Documentation, Workbook and Project Report", "3"}
        };
        int[] order = {0, 0, 0};
        for (String[] row : rows) {
            int stage = row[0].endsWith("1") ? 0 : row[0].endsWith("2") ? 1 : 2;
            Integer stageId = jdbc.queryForObject("SELECT review_id FROM project_review_stages WHERE review_name = ?", Integer.class, row[0]);
            jdbc.update("INSERT INTO project_review_criteria (review_id, criterion_code, criterion_name, max_marks, display_order) VALUES (?, ?, ?, ?, ?)",
                    stageId, row[1], row[2], Integer.parseInt(row[3]), ++order[stage]);
        }
    }

    private byte[] sampleWorkbook() throws Exception {
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Project Registration List");
            sheet.createRow(0).createCell(0).setCellValue("Department of Computer Engineering");
            sheet.createRow(1).createCell(0).setCellValue("Academic Year: 2026-2027");
            var header = sheet.createRow(3);
            String[] columns = {"Group No.", "Roll No.", "Student Name", "Guide Name", "Title of Project"};
            for (int i = 0; i < columns.length; i++) header.createCell(i).setCellValue(columns[i]);
            var row = sheet.createRow(4);
            row.createCell(0).setCellValue("G-TEST"); row.createCell(1).setCellValue("TEST-001");
            row.createCell(2).setCellValue("Test Student"); row.createCell(3).setCellValue("Test Guide");
            row.createCell(4).setCellValue("Imported Test Project");
            workbook.write(output); return output.toByteArray();
        }
    }

    private byte[] samplePdf() throws Exception {
        try (org.apache.pdfbox.pdmodel.PDDocument document = new org.apache.pdfbox.pdmodel.PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var page = new org.apache.pdfbox.pdmodel.PDPage(); document.addPage(page);
            try (var content = new org.apache.pdfbox.pdmodel.PDPageContentStream(document, page)) {
                content.beginText(); content.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700); content.showText("Abstract Problem Definition Methodology Implementation Results Literature Review"); content.endText();
            }
            document.save(output); return output.toByteArray();
        }
    }
}
