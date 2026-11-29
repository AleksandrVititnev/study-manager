package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.InstructorRole;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class InstructorProgressService {
    public record StudentProgress(UUID studentId, String studentName, EnrollmentStatus status,
                                  LocalDateTime enrolledAt, LocalDateTime completedAt,
                                  long completedLessons, long totalLessons,
                                  long submittedAssignments, long gradedAssignments, long totalAssignments,
                                  BigDecimal score, BigDecimal maxScore) {
        public int percent() {
            return totalLessons == 0 ? 0 : (int) (100L * completedLessons / totalLessons);
        }
    }

    public record CourseReport(String title, List<StudentProgress> students) {}

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public InstructorProgressService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional(readOnly = true)
    public CourseReport load(UUID courseId) {
        if (!(authentication.getUser() instanceof User instructor) || !instructor.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE))) {
            throw new AccessDeniedException("Instructor role required");
        }
        Course course = dataManager.load(Course.class)
                .query("select c from Course c where c.id = :courseId and c.instructor.id = :instructorId")
                .parameter("courseId", courseId).parameter("instructorId", instructor.getId())
                .fetchPlan("_instance_name").optional()
                .orElseThrow(() -> new AccessDeniedException("Course unavailable"));

        List<Enrollment> enrollments = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.course.id = :courseId order by e.enrolledAt desc")
                .parameter("courseId", courseId)
                .fetchPlan(b -> b.addFetchPlan("_base").add("student", "_instance_name")).list();
        long totalLessons = dataManager.loadValue(
                "select count(l) from Lesson l where l.module.course.id = :courseId", Long.class)
                .parameter("courseId", courseId).one();
        List<BigDecimal> maximums = dataManager.loadValue(
                "select a.maxScore from Assignment a where a.lesson.module.course.id = :courseId", BigDecimal.class)
                .parameter("courseId", courseId).list();
        BigDecimal maxScore = maximums.stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Progress> progress = dataManager.load(Progress.class)
                .query("select p from Progress p where p.lesson.module.course.id = :courseId and p.completed = true")
                .parameter("courseId", courseId)
                .fetchPlan(b -> b.add("student", "_instance_name")).list();
        Map<UUID, Long> lessonCounts = new HashMap<>();
        for (Progress item : progress) {
            lessonCounts.merge(item.getStudent().getId(), 1L, Long::sum);
        }

        List<Submission> submissions = dataManager.load(Submission.class)
                .query("select s from Submission s where s.assigment.lesson.module.course.id = :courseId")
                .parameter("courseId", courseId)
                .fetchPlan(b -> b.add("student", "_instance_name").add("status").add("score")).list();
        Map<UUID, Long> submitted = new HashMap<>();
        Map<UUID, Long> graded = new HashMap<>();
        Map<UUID, BigDecimal> scores = new HashMap<>();
        for (Submission item : submissions) {
            UUID id = item.getStudent().getId();
            if (item.getStatus() == SubmissionStatus.SUBMITTED || item.getStatus() == SubmissionStatus.GRADED) {
                submitted.merge(id, 1L, Long::sum);
            }
            if (item.getStatus() == SubmissionStatus.GRADED && item.getScore() != null) {
                graded.merge(id, 1L, Long::sum);
                scores.merge(id, item.getScore(), BigDecimal::add);
            }
        }
        List<StudentProgress> rows = enrollments.stream().map(e -> {
            UUID id = e.getStudent().getId();
            return new StudentProgress(id, e.getStudent().getDisplayName(), e.getStatus(),
                    e.getEnrolledAt(), e.getCompletedAt(), lessonCounts.getOrDefault(id, 0L),
                    totalLessons, submitted.getOrDefault(id, 0L), graded.getOrDefault(id, 0L),
                    maximums.size(), scores.getOrDefault(id, BigDecimal.ZERO), maxScore);
        }).toList();
        return new CourseReport(course.getTitle(), rows);
    }
}
