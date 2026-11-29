package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.StudentRole;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class StudentEnrollmentService {
    public enum Result { ENROLLED, ALREADY_ENROLLED, UNAVAILABLE }

    public enum CancelResult { CANCELLED, NOT_ACTIVE }

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public StudentEnrollmentService(UnconstrainedDataManager dataManager,
                                    CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional
    public Result enroll(UUID courseId) {
        User student = requireStudent();
        // Serialize enrollment creation for the same student, including when no enrollment exists yet.
        dataManager.load(User.class).id(student.getId())
                .fetchPlan("_instance_name").lockMode(LockModeType.PESSIMISTIC_WRITE).one();
        Course course = dataManager.load(Course.class).id(courseId).optional().orElse(null);
        if (course == null || course.getStatus() != CourseStatus.PUBLISHED) {
            return Result.UNAVAILABLE;
        }
        Enrollment enrollment = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.student.id = :studentId and e.course.id = :courseId")
                .parameter("studentId", student.getId())
                .parameter("courseId", courseId)
                .lockMode(LockModeType.PESSIMISTIC_WRITE).optional().orElse(null);
        if (enrollment != null && enrollment.getStatus() != EnrollmentStatus.CANCELLED) {
            return Result.ALREADY_ENROLLED;
        }
        if (enrollment == null) {
            enrollment = dataManager.create(Enrollment.class);
        }
        enrollment.setStudent(student);
        enrollment.setCourse(course);
        enrollment.setEnrolledAt(LocalDateTime.now());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setCompletedAt(null);
        dataManager.save(enrollment);
        return Result.ENROLLED;
    }

    @Transactional
    public CancelResult cancel(UUID enrollmentId) {
        User student = requireStudent();
        Enrollment enrollment = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.id = :id and e.student.id = :studentId")
                .parameter("id", enrollmentId)
                .parameter("studentId", student.getId())
                .lockMode(LockModeType.PESSIMISTIC_WRITE).optional().orElse(null);
        if (enrollment == null || enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            return CancelResult.NOT_ACTIVE;
        }
        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setCompletedAt(null);
        dataManager.save(enrollment);
        return CancelResult.CANCELLED;
    }

    private User requireStudent() {
        if (!(authentication.getUser() instanceof User student)
                || !student.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE))) {
            throw new AccessDeniedException("Student role required");
        }
        return student;
    }
}
