package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.StudentRole;

import java.math.BigDecimal;
import java.util.*;

@Service
public class StudentDashboardService {
    public record CourseStats(UUID enrollmentId, String title, EnrollmentStatus status,
                              long completedLessons, long totalLessons, long pending,
                              long graded, long returned, BigDecimal points, BigDecimal maxPoints) {
        public int percent() {
            return totalLessons == 0 ? 0 : (int) (100L * completedLessons / totalLessons);
        }
    }
    public record Dashboard(List<CourseStats> courses, long active, long completed,
                            long pending, long graded, long returned) {}

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public StudentDashboardService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    public boolean isStudent() {
        return authentication.getUser() instanceof User student && student.isEnabled()
                && authentication.getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE));
    }

    @Transactional(readOnly = true)
    public Dashboard load() {
        if (!isStudent()) throw new AccessDeniedException("Student role required");
        UUID studentId = ((User) authentication.getUser()).getId();
        List<Enrollment> enrollments = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.student.id = :studentId and e.status in ('ACTIVE', 'COMPLETED') order by e.enrolledAt desc")
                .parameter("studentId", studentId)
                .fetchPlan(b -> b.addFetchPlan("_base").add("course", "_instance_name")).list();
        if (enrollments.isEmpty()) return new Dashboard(List.of(), 0, 0, 0, 0, 0);
        Map<UUID, Counts> counts = new HashMap<>();
        for (Enrollment e : enrollments) counts.put(e.getCourse().getId(), new Counts());
        Set<UUID> courseIds = counts.keySet();
        var lessons = dataManager.loadValues("select l.module.course.id, count(l) from Lesson l "
                        + "where l.module.course.id in :courseIds group by l.module.course.id")
                .properties("courseId", "amount").parameter("courseIds", courseIds).list();
        for (var row : lessons) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c != null) c.total = ((Number) row.getValue("amount")).longValue();
        }
        var progress = dataManager.loadValues("select p.lesson.module.course.id, count(p) from Progress p "
                        + "where p.student.id = :studentId and p.completed = true and p.lesson.module.course.id in :courseIds "
                        + "group by p.lesson.module.course.id")
                .properties("courseId", "amount").parameter("studentId", studentId)
                .parameter("courseIds", courseIds).list();
        for (var row : progress) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c != null) c.done = ((Number) row.getValue("amount")).longValue();
        }
        var assignments = dataManager.loadValues("select a.lesson.module.course.id, sum(a.maxScore) from Assignment a "
                        + "where a.lesson.module.course.id in :courseIds group by a.lesson.module.course.id")
                .properties("courseId", "maximum").parameter("courseIds", courseIds).list();
        for (var row : assignments) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c != null) c.maximum = row.getValue("maximum");
        }
        var submissions = dataManager.loadValues("select s.assigment.lesson.module.course.id, s.status, count(s), sum(s.score) "
                        + "from Submission s where s.student.id = :studentId and s.assigment.lesson.module.course.id in :courseIds "
                        + "group by s.assigment.lesson.module.course.id, s.status")
                .properties("courseId", "status", "amount", "points").parameter("studentId", studentId)
                .parameter("courseIds", courseIds).list();
        for (var row : submissions) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c == null) continue;
            Object status = row.getValue("status");
            long amount = ((Number) row.getValue("amount")).longValue();
            if (SubmissionStatus.SUBMITTED.getId().equals(status) || status == SubmissionStatus.SUBMITTED) c.pending += amount;
            else if (SubmissionStatus.RETURNED.getId().equals(status) || status == SubmissionStatus.RETURNED) c.returned += amount;
            else if (SubmissionStatus.GRADED.getId().equals(status) || status == SubmissionStatus.GRADED) {
                c.graded += amount;
                BigDecimal points = row.getValue("points");
                if (points != null) c.points = c.points.add(points);
            }
        }
        List<CourseStats> rows = enrollments.stream().map(e -> {
            Counts c = counts.get(e.getCourse().getId());
            return new CourseStats(e.getId(), e.getCourse().getTitle(), e.getStatus(), c.done, c.total,
                    c.pending, c.graded, c.returned, c.points, c.maximum);
        }).toList();
        return new Dashboard(rows,
                rows.stream().filter(r -> r.status() == EnrollmentStatus.ACTIVE).count(),
                rows.stream().filter(r -> r.status() == EnrollmentStatus.COMPLETED).count(),
                rows.stream().mapToLong(CourseStats::pending).sum(),
                rows.stream().mapToLong(CourseStats::graded).sum(),
                rows.stream().mapToLong(CourseStats::returned).sum());
    }

    private static class Counts {
        long done, total, pending, graded, returned;
        BigDecimal points = BigDecimal.ZERO, maximum = BigDecimal.ZERO;
    }
}
