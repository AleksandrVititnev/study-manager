package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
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

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public StudentEnrollmentService(UnconstrainedDataManager dataManager,
                                    CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional
    public Result enroll(UUID courseId) {
        if (!(authentication.getUser() instanceof User student)
                || !student.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE))) {
            throw new AccessDeniedException("Student role required");
        }
        Course course = dataManager.load(Course.class).id(courseId).optional().orElse(null);
        if (course == null || course.getStatus() != CourseStatus.PUBLISHED) {
            return Result.UNAVAILABLE;
        }
        boolean exists = dataManager.loadValue(
                "select count(e) from Enrollment e where e.student.id = :studentId and e.course.id = :courseId",
                Long.class)
                .parameter("studentId", student.getId())
                .parameter("courseId", courseId)
                .one() > 0;
        if (exists) {
            return Result.ALREADY_ENROLLED;
        }
        Enrollment enrollment = dataManager.create(Enrollment.class);
        enrollment.setStudent(student);
        enrollment.setCourse(course);
        enrollment.setEnrolledAt(LocalDateTime.now());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        dataManager.save(enrollment);
        return Result.ENROLLED;
    }
}
