package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import ru.nntu.vst.studymanager.entity.*;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.core.DataManager;
import ru.nntu.vst.studymanager.security.*;
import ru.nntu.vst.studymanager.test_support.AuthenticatedAsAdmin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Service integration tests against the test HSQLDB, with actual JPQL,
 * transactions, persistence and actual Jmix role assignments.
 */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(AuthenticatedAsAdmin.class)
@Transactional
class StudyWorkflowTest {
    @Autowired UnconstrainedDataManager dataManager;
    @Autowired StudentEnrollmentService enrollments;
    @Autowired StudentSubmissionService submissions;
    @Autowired InstructorGradingService grading;
    @Autowired ProgressService progress;
    @Autowired StudentReviewService reviews;
    @Autowired CourseReviewReadService reviewReader;
    @Autowired SystemAuthenticator authenticator;
    @Autowired StudyAccountService accounts;
    @Autowired DataManager constrainedDataManager;
    @Autowired InstructorContentGuard contentGuard;
    @Autowired DatabaseUserRepository userRepository;
    private User otherInstructor;

    private User student;
    private User instructor;
    private User otherStudent;
    private Course course;
    private Lesson lesson;
    private Assignment assignment;

    @BeforeEach
    void setup() {
        student = createUser("student");
        instructor = createUser("instructor");
        otherStudent = createUser("other");
        otherInstructor = createUser("other-instructor");
        assertEquals(StudyAccountService.Result.SAVED, accounts.assignProfile(student.getId(), StudyAccountService.Profile.STUDENT));
        assertEquals(StudyAccountService.Result.SAVED, accounts.assignProfile(otherStudent.getId(), StudyAccountService.Profile.STUDENT));
        assertEquals(StudyAccountService.Result.SAVED, accounts.assignProfile(instructor.getId(), StudyAccountService.Profile.INSTRUCTOR));
        assertEquals(StudyAccountService.Result.SAVED, accounts.assignProfile(otherInstructor.getId(), StudyAccountService.Profile.INSTRUCTOR));

        CourseCategory category = dataManager.create(CourseCategory.class);
        category.setName("Test " + UUID.randomUUID());
        category.setDescription("Test category");
        category = dataManager.save(category);

        course = dataManager.create(Course.class);
        course.setTitle("Test course");
        course.setDescription("Test description");
        course.setCreatedAt(LocalDateTime.now());
        course.setDifficultyLevel(DifficultyLevel.BEGINNER);
        course.setStatus(CourseStatus.PUBLISHED);
        course.setCategory(category);
        course.setInstructor(instructor);
        course = dataManager.save(course);

        CourseModule module = dataManager.create(CourseModule.class);
        module.setTitle("Module");
        module.setOrderNumber(1);
        module.setCourse(course);
        module = dataManager.save(module);

        lesson = dataManager.create(Lesson.class);
        lesson.setTitle("Lesson");
        lesson.setOrderNumber(1);
        lesson.setModule(module);
        lesson = dataManager.save(lesson);

        assignment = dataManager.create(Assignment.class);
        assignment.setTitle("Assignment");
        assignment.setMaxScore(new BigDecimal("10.00"));
        assignment.setLesson(lesson);
        assignment = dataManager.save(assignment);
    }

    private User createUser(String prefix) {
        User user = dataManager.create(User.class);
        user.setUsername(prefix + "-" + UUID.randomUUID());
        user.setFirstName(prefix);
        user.setActive(true);
        return dataManager.save(user);
    }

    private Enrollment enrollment() {
        assertEquals(StudentEnrollmentService.Result.ENROLLED, asStudent(() -> enrollments.enroll(course.getId())));
        return loadEnrollment();
    }

    private Enrollment loadEnrollment() {
        return dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.student.id = :studentId and e.course.id = :courseId")
                .parameter("studentId", student.getId()).parameter("courseId", course.getId()).one();
    }

    private Submission loadSubmission() {
        return dataManager.load(Submission.class)
                .query("select s from Submission s where s.student.id = :studentId and s.assignment.id = :assignmentId")
                .parameter("studentId", student.getId()).parameter("assignmentId", assignment.getId()).one();
    }

    @Test
    void enrollmentIsUniqueAndCancelledEnrollmentCanBeReactivated() {
        Enrollment first = enrollment();
        assertEquals(StudentEnrollmentService.Result.ALREADY_ENROLLED, asStudent(() -> enrollments.enroll(course.getId())));
        assertEquals(StudentEnrollmentService.CancelResult.CANCELLED, asStudent(() -> enrollments.cancel(first.getId())));
        assertEquals(EnrollmentStatus.CANCELLED, loadEnrollment().getStatus());
        assertEquals(StudentEnrollmentService.CancelResult.NOT_ACTIVE, asStudent(() -> enrollments.cancel(first.getId())));
        assertEquals(StudentEnrollmentService.Result.ENROLLED, asStudent(() -> enrollments.enroll(course.getId())));
        Enrollment restored = loadEnrollment();
        assertEquals(first.getId(), restored.getId());
        assertEquals(EnrollmentStatus.ACTIVE, restored.getStatus());
        assertNull(restored.getCompletedAt());
    }

    @Test
    void draftCourseCannotBeEnrolled() {
        course.setStatus(CourseStatus.DRAFT);
        dataManager.save(course);
        assertEquals(StudentEnrollmentService.Result.UNAVAILABLE, asStudent(() -> enrollments.enroll(course.getId())));
    }

    @Test
    void blankAndLateAnswersAreRejected() {
        UUID id = enrollment().getId();
        assertEquals(StudentSubmissionService.Result.EMPTY_ANSWER, submit(id, "  "));
        assignment.setDeadline(LocalDateTime.now().minusDays(1));
        dataManager.save(assignment);
        assertEquals(StudentSubmissionService.Result.DEADLINE_PASSED, submit(id, "Answer"));
    }

    @Test
    void gradingValidatesScoreAndAllowsRevision() {
        UUID id = enrollment().getId();
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submit(id, "  First answer  "));
        Submission first = loadSubmission();
        assertEquals("First answer", first.getAnswer());
        assertEquals(StudentSubmissionService.Result.ALREADY_SUBMITTED, submit(id, "Duplicate"));
        assertEquals(InstructorGradingService.Result.INVALID_SCORE,
                grade(first.getId(), first.getVersion(), new BigDecimal("10.01"), null, false));
        assertEquals(InstructorGradingService.Result.INVALID_SCORE,
                grade(first.getId(), first.getVersion(), new BigDecimal("-1"), null, false));
        assertEquals(InstructorGradingService.Result.FEEDBACK_REQUIRED,
                grade(first.getId(), first.getVersion(), null, " ", true));
        assertEquals(InstructorGradingService.Result.SAVED,
                grade(first.getId(), first.getVersion(), null, "Try again", true));
        assertEquals(SubmissionStatus.RETURNED, loadSubmission().getStatus());
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submit(id, "Second answer"));
        Submission revised = loadSubmission();
        assertEquals(first.getId(), revised.getId());
        assertNull(revised.getFeedback());
        assertEquals(InstructorGradingService.Result.SAVED,
                grade(revised.getId(), revised.getVersion(), BigDecimal.ZERO, "Checked", false));
        Submission graded = loadSubmission();
        assertEquals(SubmissionStatus.GRADED, graded.getStatus());
        assertEquals(0, graded.getScore().compareTo(BigDecimal.ZERO));
        assertNotNull(graded.getGradedAt());
    }

    @Test
    void completedCourseCanBeReviewedAndRatingIsUpdatedWithoutDuplicate() {
        UUID id = enrollment().getId();
        asStudent(() -> progress.completeLesson(id, lesson.getId()));
        submit(id, "Answer");
        Submission submitted = loadSubmission();
        assertEquals(InstructorGradingService.Result.SAVED,
                grade(submitted.getId(), submitted.getVersion(), BigDecimal.TEN, null, false));
        var completed = asStudent(() -> progress.completeCourse(id));
        assertTrue(completed.archived());
        assertEquals(100, completed.percent());
        assertEquals(EnrollmentStatus.COMPLETED, loadEnrollment().getStatus());
        assertNotNull(loadEnrollment().getCompletedAt());

        asStudent(() -> { reviews.save(id, 5, " Excellent "); return null; });
        assertEquals("Excellent", asStudent(() -> reviews.load(id)).text());
        asStudent(() -> { reviews.save(id, 3, "Updated"); return null; });
        var rating = asStudent(reviews::publishedRatings).get(course.getId());
        assertEquals(1L, rating.count());
        assertEquals(new BigDecimal("3.00"), rating.average());
        var report = asStudent(() -> reviewReader.load(course.getId()));
        assertEquals(1L, report.count());
        assertEquals(1L, report.distribution().get(3).longValue());
        assertEquals(new BigDecimal("3.00"), report.average());
    }

    @Test
    void unfinishedCourseCannotBeCompleted() {
        UUID id = enrollment().getId();
        assertThrows(ProgressService.PendingLessonsException.class, () -> asStudent(() -> progress.completeCourse(id)));
    }

    @Test
    void ungradedAssignmentPreventsCompletion() {
        UUID id = enrollment().getId();
        asStudent(() -> progress.completeLesson(id, lesson.getId()));
        var error = assertThrows(ProgressService.UngradedAssignmentsException.class, () -> asStudent(() -> progress.completeCourse(id)));
        assertEquals(java.util.List.of(assignment.getTitle()), error.getPendingTitles());
    }

    @Test
    void activeEnrollmentCannotBeReviewed() {
        UUID id = enrollment().getId();
        assertThrows(AccessDeniedException.class, () -> asStudent(() -> { reviews.save(id, 5, "Too soon"); return null; }));
    }

    @Test
    void anotherStudentCannotAccessEnrollment() {
        UUID id = enrollment().getId();
        assertEquals(StudentEnrollmentService.CancelResult.NOT_ACTIVE, authenticator.withUser(otherStudent.getUsername(), () -> enrollments.cancel(id)));
        assertThrows(AccessDeniedException.class, () -> authenticator.withUser(otherStudent.getUsername(), () -> progress.load(id)));
    }

    @Test
    void anotherInstructorCannotGradeSubmission() {
        UUID id = enrollment().getId();
        submit(id, "Answer");
        Submission submitted = loadSubmission();
        assertThrows(AccessDeniedException.class,
                () -> authenticator.withUser(otherInstructor.getUsername(), () -> grading.review(submitted.getId(), submitted.getVersion(), BigDecimal.TEN, null, false)));
    }

    @Test
    void assignmentMaximumCannotInvalidateExistingGrades() {
        UUID id = enrollment().getId();
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submit(id, "Answer"));
        Submission submitted = loadSubmission();
        assertEquals(InstructorGradingService.Result.SAVED,
                grade(submitted.getId(), submitted.getVersion(), new BigDecimal("8.50"), null, false));

        Assignment edited = dataManager.load(Assignment.class).id(assignment.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("lesson", "_instance_name")).one();
        edited.setMaxScore(new BigDecimal("8.49"));
        assertFalse(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
        edited.setMaxScore(new BigDecimal("8.50"));
        assertTrue(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
        edited.setMaxScore(new BigDecimal("12.00"));
        assertTrue(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
        authenticator.withUser(instructor.getUsername(), () -> constrainedDataManager.save(edited));
        assertEquals(0, new BigDecimal("12.00").compareTo(
                dataManager.load(Assignment.class).id(assignment.getId()).one().getMaxScore()));
    }

    @Test
    void completedEnrollmentProtectsCurriculumFromNewRequiredContent() {
        UUID id = enrollment().getId();
        CourseModule existingModule = dataManager.load(CourseModule.class)
                .query("select m from CourseModule m where m.course.id = :id")
                .parameter("id", course.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("course", "_instance_name")).one();

        CourseModule newModule = dataManager.create(CourseModule.class);
        newModule.setCourse(course);
        newModule.setTitle("Additional module");
        newModule.setOrderNumber(2);

        Lesson newLesson = dataManager.create(Lesson.class);
        newLesson.setModule(existingModule);
        newLesson.setTitle("Additional lesson");
        newLesson.setOrderNumber(2);

        Assignment newAssignment = dataManager.create(Assignment.class);
        newAssignment.setLesson(lesson);
        newAssignment.setTitle("Additional assignment");
        newAssignment.setMaxScore(BigDecimal.TEN);

        authenticator.withUser(instructor.getUsername(), () -> {
            assertTrue(contentGuard.canWrite(newModule));
            assertTrue(contentGuard.canWrite(newLesson));
            assertTrue(contentGuard.canWrite(newAssignment));
            return null;
        });

        asStudent(() -> progress.completeLesson(id, lesson.getId()));
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submit(id, "Answer"));
        Submission submitted = loadSubmission();
        assertEquals(InstructorGradingService.Result.SAVED,
                grade(submitted.getId(), submitted.getVersion(), BigDecimal.TEN, null, false));
        assertTrue(asStudent(() -> progress.completeCourse(id)).archived());

        Lesson existingLesson = dataManager.load(Lesson.class).id(lesson.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("module", "_instance_name")).one();
        Assignment existingAssignment = dataManager.load(Assignment.class).id(assignment.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("lesson", "_instance_name")).one();
        existingLesson.setTitle("Corrected lesson title");
        existingAssignment.setDescription("Clarified assignment");
        authenticator.withUser(instructor.getUsername(), () -> {
            assertFalse(contentGuard.canWrite(newModule));
            assertFalse(contentGuard.canWrite(newLesson));
            assertFalse(contentGuard.canWrite(newAssignment));
            assertTrue(contentGuard.canWrite(existingModule));
            assertTrue(contentGuard.canWrite(existingLesson));
            assertTrue(contentGuard.canWrite(existingAssignment));
            constrainedDataManager.save(existingLesson);
            constrainedDataManager.save(existingAssignment);
            return null;
        });
        assertEquals("Corrected lesson title", dataManager.load(Lesson.class).id(lesson.getId()).one().getTitle());
        assertEquals(100, asStudent(() -> progress.load(id)).percent());
    }

    @Test
    void incompleteStudyProfileHasNoAuthoritiesUntilRepaired() {
        var row = dataManager.load(io.jmix.securitydata.entity.RoleAssignmentEntity.class)
                .query("select r from sec_RoleAssignmentEntity r where r.username = :username and r.roleCode = :code")
                .parameter("username", instructor.getUsername())
                .parameter("code", InstructorRowLevelRole.CODE).one();
        dataManager.remove(row);
        assertTrue(userRepository.loadUserByUsername(instructor.getUsername()).getAuthorities().isEmpty());

        assertEquals(StudyAccountService.Result.SAVED,
                accounts.assignProfile(instructor.getId(), StudyAccountService.Profile.INSTRUCTOR));
        assertEquals(3, userRepository.loadUserByUsername(instructor.getUsername()).getAuthorities().size());
        assertTrue(authenticator.withUser(instructor.getUsername(),
                () -> constrainedDataManager.load(Course.class).id(course.getId()).optional().isPresent()));
    }

    @Test
    void mixedStudyProfileHasNoAuthorities() {
        var role = dataManager.create(io.jmix.securitydata.entity.RoleAssignmentEntity.class);
        role.setUsername(student.getUsername());
        role.setRoleCode(InstructorRole.CODE);
        role.setRoleType(io.jmix.security.role.assignment.RoleAssignmentRoleType.RESOURCE);
        dataManager.save(role);
        assertTrue(userRepository.loadUserByUsername(student.getUsername()).getAuthorities().isEmpty());
        assertEquals(StudyAccountService.Result.CONFLICTING_ROLES,
                accounts.assignProfile(student.getId(), StudyAccountService.Profile.STUDENT));
    }

    @Test
    void submittedCodeKeepsItsFormatAndWhitespace() {
        assignment.setAnswerType(AnswerType.CODE);
        assignment.setProgrammingLanguage(ProgrammingLanguage.PYTHON);
        dataManager.save(assignment);
        UUID id = enrollment().getId();
        String source = "    print(42)\n";
        assertEquals(StudentSubmissionService.Result.EMPTY_ANSWER, submit(id, " \n "));
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submit(id, source));
        assertEquals(source, loadSubmission().getAnswer());
        var item = asStudent(() -> submissions.load(id, lesson.getId())).getFirst();
        assertEquals(AnswerType.CODE, item.answerType());
        assertEquals(ProgrammingLanguage.PYTHON, item.programmingLanguage());
        Assignment edited = dataManager.load(Assignment.class).id(assignment.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("lesson", "_instance_name")).one();
        edited.setProgrammingLanguage(ProgrammingLanguage.JAVA);
        assertFalse(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
        edited.setProgrammingLanguage(ProgrammingLanguage.PYTHON);
        edited.setAnswerType(AnswerType.TEXT);
        assertFalse(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
        edited.setAnswerType(AnswerType.CODE);
        assertTrue(authenticator.withUser(instructor.getUsername(), () -> contentGuard.canWrite(edited)));
    }

    private <T> T asStudent(java.util.function.Supplier<T> action) {
        return authenticator.withUser(student.getUsername(), action::get);
    }

    private StudentSubmissionService.Result submit(UUID enrollmentId, String answer) {
        return asStudent(() -> submissions.submit(enrollmentId, assignment.getId(), answer));
    }

    private InstructorGradingService.Result grade(UUID id, Integer version, BigDecimal score,
                                                   String feedback, boolean returned) {
        return authenticator.withUser(instructor.getUsername(),
                () -> grading.review(id, version, score, feedback, returned));
    }

    @Test
    void studentRowLevelPolicyHidesAnotherStudentsEnrollment() {
        UUID id = enrollment().getId();
        assertTrue(asStudent(() -> constrainedDataManager.load(Enrollment.class).id(id).optional().isPresent()));
        assertTrue(authenticator.withUser(otherStudent.getUsername(),
                () -> constrainedDataManager.load(Enrollment.class).id(id).optional().isEmpty()));
    }

    @Test
    void instructorRowLevelPolicyHidesForeignCourse() {
        assertTrue(authenticator.withUser(instructor.getUsername(),
                () -> constrainedDataManager.load(Course.class).id(course.getId()).optional().isPresent()));
        assertTrue(authenticator.withUser(otherInstructor.getUsername(),
                () -> constrainedDataManager.load(Course.class).id(course.getId()).optional().isEmpty()));
    }

    @Test
    void instructorCannotAssignRolesToExistingUser() {
        assertThrows(AccessDeniedException.class, () -> authenticator.withUser(instructor.getUsername(),
                () -> accounts.assignProfile(otherStudent.getId(), StudyAccountService.Profile.INSTRUCTOR)));
    }

    @Test
    void studentCannotCreateAnotherStudent() {
        assertThrows(AccessDeniedException.class, () -> asStudent(
                () -> accounts.createStudent("test-" + UUID.randomUUID(), "Test", "", "temporary123")));
    }
}
