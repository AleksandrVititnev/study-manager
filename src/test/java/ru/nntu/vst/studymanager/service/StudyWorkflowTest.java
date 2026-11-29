package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.CurrentStudyUser;
import ru.nntu.vst.studymanager.test_support.AuthenticatedAsAdmin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Service integration tests against the test HSQLDB, with actual JPQL,
 * transactions and persistence. The authenticated application user is mocked;
 * resource/row-level role enforcement is covered separately.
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
    @MockitoBean CurrentStudyUser currentUser;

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
        when(currentUser.requireStudent()).thenReturn(student);
        when(currentUser.requireInstructor()).thenReturn(instructor);
        when(currentUser.requireActiveUser()).thenReturn(student);
        when(currentUser.isStudent()).thenReturn(true);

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
        assertEquals(StudentEnrollmentService.Result.ENROLLED, enrollments.enroll(course.getId()));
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
        assertEquals(StudentEnrollmentService.Result.ALREADY_ENROLLED, enrollments.enroll(course.getId()));
        assertEquals(StudentEnrollmentService.CancelResult.CANCELLED, enrollments.cancel(first.getId()));
        assertEquals(EnrollmentStatus.CANCELLED, loadEnrollment().getStatus());
        assertEquals(StudentEnrollmentService.CancelResult.NOT_ACTIVE, enrollments.cancel(first.getId()));
        assertEquals(StudentEnrollmentService.Result.ENROLLED, enrollments.enroll(course.getId()));
        Enrollment restored = loadEnrollment();
        assertEquals(first.getId(), restored.getId());
        assertEquals(EnrollmentStatus.ACTIVE, restored.getStatus());
        assertNull(restored.getCompletedAt());
    }

    @Test
    void draftCourseCannotBeEnrolled() {
        course.setStatus(CourseStatus.DRAFT);
        dataManager.save(course);
        assertEquals(StudentEnrollmentService.Result.UNAVAILABLE, enrollments.enroll(course.getId()));
    }

    @Test
    void blankAndLateAnswersAreRejected() {
        UUID id = enrollment().getId();
        assertEquals(StudentSubmissionService.Result.EMPTY_ANSWER, submissions.submit(id, assignment.getId(), "  "));
        assignment.setDeadline(LocalDateTime.now().minusDays(1));
        dataManager.save(assignment);
        assertEquals(StudentSubmissionService.Result.DEADLINE_PASSED, submissions.submit(id, assignment.getId(), "Answer"));
    }

    @Test
    void gradingValidatesScoreAndAllowsRevision() {
        UUID id = enrollment().getId();
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submissions.submit(id, assignment.getId(), "  First answer  "));
        Submission first = loadSubmission();
        assertEquals("First answer", first.getAnswer());
        assertEquals(StudentSubmissionService.Result.ALREADY_SUBMITTED, submissions.submit(id, assignment.getId(), "Duplicate"));
        assertEquals(InstructorGradingService.Result.INVALID_SCORE,
                grading.review(first.getId(), first.getVersion(), new BigDecimal("10.01"), null, false));
        assertEquals(InstructorGradingService.Result.INVALID_SCORE,
                grading.review(first.getId(), first.getVersion(), new BigDecimal("-1"), null, false));
        assertEquals(InstructorGradingService.Result.FEEDBACK_REQUIRED,
                grading.review(first.getId(), first.getVersion(), null, " ", true));
        assertEquals(InstructorGradingService.Result.SAVED,
                grading.review(first.getId(), first.getVersion(), null, "Try again", true));
        assertEquals(SubmissionStatus.RETURNED, loadSubmission().getStatus());
        assertEquals(StudentSubmissionService.Result.SUBMITTED, submissions.submit(id, assignment.getId(), "Second answer"));
        Submission revised = loadSubmission();
        assertEquals(first.getId(), revised.getId());
        assertNull(revised.getFeedback());
        assertEquals(InstructorGradingService.Result.SAVED,
                grading.review(revised.getId(), revised.getVersion(), BigDecimal.ZERO, "Checked", false));
        Submission graded = loadSubmission();
        assertEquals(SubmissionStatus.GRADED, graded.getStatus());
        assertEquals(0, graded.getScore().compareTo(BigDecimal.ZERO));
        assertNotNull(graded.getGradedAt());
    }

    @Test
    void completedCourseCanBeReviewedAndRatingIsUpdatedWithoutDuplicate() {
        UUID id = enrollment().getId();
        progress.completeLesson(id, lesson.getId());
        submissions.submit(id, assignment.getId(), "Answer");
        Submission submitted = loadSubmission();
        assertEquals(InstructorGradingService.Result.SAVED,
                grading.review(submitted.getId(), submitted.getVersion(), BigDecimal.TEN, null, false));
        var completed = progress.completeCourse(id);
        assertTrue(completed.archived());
        assertEquals(100, completed.percent());
        assertEquals(EnrollmentStatus.COMPLETED, loadEnrollment().getStatus());
        assertNotNull(loadEnrollment().getCompletedAt());

        reviews.save(id, 5, " Excellent ");
        assertEquals("Excellent", reviews.load(id).text());
        reviews.save(id, 3, "Updated");
        var rating = reviews.publishedRatings().get(course.getId());
        assertEquals(1L, rating.count());
        assertEquals(new BigDecimal("3.00"), rating.average());
        var report = reviewReader.load(course.getId());
        assertEquals(1L, report.count());
        assertEquals(1L, report.distribution().get(3).longValue());
        assertEquals(new BigDecimal("3.00"), report.average());
    }

    @Test
    void unfinishedCourseCannotBeCompleted() {
        UUID id = enrollment().getId();
        assertThrows(ProgressService.PendingLessonsException.class, () -> progress.completeCourse(id));
    }

    @Test
    void ungradedAssignmentPreventsCompletion() {
        UUID id = enrollment().getId();
        progress.completeLesson(id, lesson.getId());
        var error = assertThrows(ProgressService.UngradedAssignmentsException.class, () -> progress.completeCourse(id));
        assertEquals(java.util.List.of(assignment.getTitle()), error.getPendingTitles());
    }

    @Test
    void activeEnrollmentCannotBeReviewed() {
        UUID id = enrollment().getId();
        assertThrows(AccessDeniedException.class, () -> reviews.save(id, 5, "Too soon"));
    }

    @Test
    void anotherStudentCannotAccessEnrollment() {
        UUID id = enrollment().getId();
        when(currentUser.requireStudent()).thenReturn(otherStudent);
        assertEquals(StudentEnrollmentService.CancelResult.NOT_ACTIVE, enrollments.cancel(id));
        assertThrows(AccessDeniedException.class, () -> progress.load(id));
    }

    @Test
    void anotherInstructorCannotGradeSubmission() {
        UUID id = enrollment().getId();
        submissions.submit(id, assignment.getId(), "Answer");
        Submission submitted = loadSubmission();
        when(currentUser.requireInstructor()).thenReturn(otherStudent);
        assertThrows(AccessDeniedException.class,
                () -> grading.review(submitted.getId(), submitted.getVersion(), BigDecimal.TEN, null, false));
    }
}
