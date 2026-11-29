package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.InstructorRole;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class InstructorGradingService {
    public enum Result { SAVED, INVALID_SCORE, FEEDBACK_REQUIRED, NOT_SUBMITTED, STALE, COURSE_COMPLETED }

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public InstructorGradingService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional
    public Result review(UUID submissionId, Integer expectedVersion, BigDecimal score,
                         String feedback, boolean returnForRevision) {
        if (!(authentication.getUser() instanceof User instructor) || !instructor.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE))) {
            throw new AccessDeniedException("Instructor role required");
        }
        Submission initial = dataManager.load(Submission.class)
                .query("select s from Submission s where s.id = :id and s.assigment.lesson.module.course.instructor.id = :instructorId")
                .parameter("id", submissionId).parameter("instructorId", instructor.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("student", "_instance_name")
                        .add("assigment", a -> a.addFetchPlan("_base").add("lesson", l -> l.add("module", m -> m.add("course", "_instance_name")))))
                .optional().orElseThrow(() -> new AccessDeniedException("Submission unavailable"));
        UUID courseId = initial.getAssigment().getLesson().getModule().getCourse().getId();
        Enrollment enrollment = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.course.id = :courseId and e.student.id = :studentId")
                .parameter("courseId", courseId).parameter("studentId", initial.getStudent().getId())
                .lockMode(LockModeType.PESSIMISTIC_WRITE).optional().orElse(null);
        Submission submission = dataManager.load(Submission.class)
                .query("select s from Submission s where s.id = :id and s.assigment.lesson.module.course.instructor.id = :instructorId")
                .parameter("id", submissionId).parameter("instructorId", instructor.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("assigment", "_base"))
                .lockMode(LockModeType.PESSIMISTIC_WRITE)
                .optional().orElseThrow(() -> new AccessDeniedException("Submission unavailable"));
        if (!java.util.Objects.equals(expectedVersion, submission.getVersion())) return Result.STALE;
        if (submission.getStatus() != SubmissionStatus.SUBMITTED) return Result.NOT_SUBMITTED;
        if (returnForRevision && enrollment != null && enrollment.getStatus() == EnrollmentStatus.COMPLETED) {
            return Result.COURSE_COMPLETED;
        }
        if (returnForRevision) {
            if (feedback == null || feedback.isBlank()) return Result.FEEDBACK_REQUIRED;
            submission.setStatus(SubmissionStatus.RETURNED);
            submission.setScore(null);
            submission.setGradedAt(null);
        } else {
            if (score == null || score.signum() < 0 || score.scale() > 2
                    || score.compareTo(submission.getAssigment().getMaxScore()) > 0) return Result.INVALID_SCORE;
            submission.setStatus(SubmissionStatus.GRADED);
            submission.setScore(score);
            submission.setGradedAt(LocalDateTime.now());
        }
        submission.setGradedBy(instructor);
        submission.setFeedback(feedback == null || feedback.isBlank() ? null : feedback.strip());
        dataManager.save(submission);
        return Result.SAVED;
    }
}
