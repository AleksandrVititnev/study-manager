package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.StudentRole;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class StudentSubmissionService {
    public enum Result { SUBMITTED, EMPTY_ANSWER, DEADLINE_PASSED, ALREADY_SUBMITTED }

    public record AssignmentItem(UUID id, String title, String description, LocalDateTime deadline,
                                 BigDecimal maxScore, String answer, SubmissionStatus status,
                                 BigDecimal score, String feedback, LocalDateTime submittedAt,
                                 boolean editable) {}

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public StudentSubmissionService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional(readOnly = true)
    public List<AssignmentItem> load(UUID enrollmentId, UUID lessonId) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, false);
        boolean belongs = dataManager.loadValue(
                "select count(l) from Lesson l where l.id = :lessonId and l.module.course.id = :courseId", Long.class)
                .parameter("lessonId", lessonId)
                .parameter("courseId", enrollment.getCourse().getId()).one() > 0;
        if (!belongs) throw new AccessDeniedException("Lesson unavailable");
        List<Assignment> assignments = dataManager.load(Assignment.class)
                .query("select a from Assignment a where a.lesson.id = :lessonId order by a.title, a.id")
                .parameter("lessonId", lessonId).list();
        Map<UUID, Submission> submissions = dataManager.load(Submission.class)
                .query("select s from Submission s where s.student.id = :studentId and s.assigment.lesson.id = :lessonId")
                .parameter("studentId", student.getId()).parameter("lessonId", lessonId)
                .fetchPlan(b -> b.addFetchPlan("_base").add("assigment", "_instance_name"))
                .list().stream().collect(Collectors.toMap(s -> s.getAssigment().getId(), s -> s));
        LocalDateTime now = LocalDateTime.now();
        return assignments.stream().map(a -> toItem(a, submissions.get(a.getId()), enrollment, now)).toList();
    }

    /** Loads all assignment summaries for one authorized enrollment in a constant number of queries. */
    @Transactional(readOnly = true)
    public Map<UUID, List<AssignmentItem>> loadCourseAssignments(UUID enrollmentId) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, false);
        UUID courseId = enrollment.getCourse().getId();
        List<Assignment> assignments = dataManager.load(Assignment.class)
                .query("select a from Assignment a where a.lesson.module.course.id = :courseId order by a.title, a.id")
                .parameter("courseId", courseId)
                .fetchPlan(b -> b.addFetchPlan("_base").add("lesson", "_instance_name")).list();
        Map<UUID, Submission> submissions = dataManager.load(Submission.class)
                .query("select s from Submission s where s.student.id = :studentId and s.assigment.lesson.module.course.id = :courseId")
                .parameter("studentId", student.getId()).parameter("courseId", courseId)
                .fetchPlan(b -> b.addFetchPlan("_base").add("assigment", "_instance_name"))
                .list().stream().collect(Collectors.toMap(s -> s.getAssigment().getId(), s -> s));
        LocalDateTime now = LocalDateTime.now();
        Map<UUID, List<AssignmentItem>> result = new LinkedHashMap<>();
        for (Assignment assignment : assignments) {
            result.computeIfAbsent(assignment.getLesson().getId(), id -> new ArrayList<>())
                    .add(toItem(assignment, submissions.get(assignment.getId()), enrollment, now));
        }
        result.replaceAll((id, items) -> List.copyOf(items));
        return Collections.unmodifiableMap(result);
    }

    private AssignmentItem toItem(Assignment a, Submission s, Enrollment enrollment, LocalDateTime now) {
        boolean editable = enrollment.getStatus() == EnrollmentStatus.ACTIVE
                && (s == null || s.getStatus() == SubmissionStatus.RETURNED)
                && (a.getDeadline() == null || !now.isAfter(a.getDeadline()));
        return new AssignmentItem(a.getId(), a.getTitle(), a.getDescription(), a.getDeadline(),
                a.getMaxScore(), s == null ? null : s.getAnswer(), s == null ? null : s.getStatus(),
                s == null ? null : s.getScore(), s == null ? null : s.getFeedback(),
                s == null ? null : s.getSubmittedAt(), editable);
    }

    @Transactional
    public Result submit(UUID enrollmentId, UUID assignmentId, String answer) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, true);
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new AccessDeniedException("Active enrollment required");
        }
        Assignment assignment = dataManager.load(Assignment.class)
                .query("select a from Assignment a where a.id = :id and a.lesson.module.course.id = :courseId")
                .parameter("id", assignmentId).parameter("courseId", enrollment.getCourse().getId())
                .optional().orElseThrow(() -> new AccessDeniedException("Assignment unavailable"));
        if (answer == null || answer.isBlank()) return Result.EMPTY_ANSWER;
        LocalDateTime now = LocalDateTime.now();
        if (assignment.getDeadline() != null && now.isAfter(assignment.getDeadline())) {
            return Result.DEADLINE_PASSED;
        }
        Submission submission = dataManager.load(Submission.class)
                .query("select s from Submission s where s.student.id = :studentId and s.assigment.id = :assignmentId")
                .parameter("studentId", student.getId()).parameter("assignmentId", assignmentId)
                .lockMode(LockModeType.PESSIMISTIC_WRITE).optional().orElse(null);
        if (submission != null && submission.getStatus() != SubmissionStatus.RETURNED) {
            return Result.ALREADY_SUBMITTED;
        }
        if (submission == null) {
            submission = dataManager.create(Submission.class);
            submission.setStudent(student);
            submission.setAssigment(assignment);
        }
        submission.setAnswer(answer.strip());
        submission.setSubmittedAt(now);
        submission.setStatus(SubmissionStatus.SUBMITTED);
        submission.setScore(null);
        submission.setGradedAt(null);
        submission.setGradedBy(null);
        submission.setFeedback(null);
        dataManager.save(submission);
        return Result.SUBMITTED;
    }

    private Enrollment requireEnrollment(UUID id, User student, boolean lock) {
        var loader = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.id = :id and e.student.id = :studentId and e.status in ('ACTIVE', 'COMPLETED')")
                .parameter("id", id).parameter("studentId", student.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("course", "_instance_name"));
        if (lock) loader.lockMode(LockModeType.PESSIMISTIC_WRITE);
        return loader.optional().orElseThrow(() -> new AccessDeniedException("Enrollment unavailable"));
    }

    private User requireStudent() {
        if (!(authentication.getUser() instanceof User student) || !student.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE))) {
            throw new AccessDeniedException("Student role required");
        }
        return student;
    }
}
