package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.InstructorRole;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class InstructorDashboardService {
    public record CourseStats(UUID id, String title, long pending, long graded, long returned,
                              long reviewCount, BigDecimal rating) {}
    public record Dashboard(List<CourseStats> courses, long pending, long graded, long returned,
                            long reviewCount, BigDecimal rating) {}

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public InstructorDashboardService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    public boolean isInstructor() {
        return authentication.getUser() instanceof User user && user.isEnabled()
                && authentication.getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE));
    }

    @Transactional(readOnly = true)
    public Dashboard load() {
        if (!isInstructor()) throw new AccessDeniedException("Instructor role required");
        UUID instructorId = ((User) authentication.getUser()).getId();
        List<Course> courses = dataManager.load(Course.class)
                .query("select c from Course c where c.instructor.id = :instructorId order by c.title, c.id")
                .parameter("instructorId", instructorId).fetchPlan("_instance_name").list();
        Map<UUID, Counts> counts = new HashMap<>();
        for (Course course : courses) counts.put(course.getId(), new Counts());

        var submissions = dataManager.loadValues(
                "select s.assigment.lesson.module.course.id, s.status, count(s) from Submission s "
                        + "where s.assigment.lesson.module.course.instructor.id = :instructorId "
                        + "group by s.assigment.lesson.module.course.id, s.status")
                .properties("courseId", "status", "amount")
                .parameter("instructorId", instructorId).list();
        for (var row : submissions) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c == null) continue;
            Object status = row.getValue("status");
            long amount = ((Number) row.getValue("amount")).longValue();
            if (SubmissionStatus.SUBMITTED.getId().equals(status) || status == SubmissionStatus.SUBMITTED) c.pending += amount;
            else if (SubmissionStatus.GRADED.getId().equals(status) || status == SubmissionStatus.GRADED) c.graded += amount;
            else if (SubmissionStatus.RETURNED.getId().equals(status) || status == SubmissionStatus.RETURNED) c.returned += amount;
        }

        var reviews = dataManager.loadValues(
                "select r.course.id, count(r), sum(r.rating) from CourseReview r "
                        + "where r.course.instructor.id = :instructorId group by r.course.id")
                .properties("courseId", "amount", "ratingSum")
                .parameter("instructorId", instructorId).list();
        for (var row : reviews) {
            Counts c = counts.get(row.<UUID>getValue("courseId"));
            if (c == null) continue;
            c.reviews = ((Number) row.getValue("amount")).longValue();
            c.ratingSum = ((Number) row.getValue("ratingSum")).longValue();
        }

        List<CourseStats> result = courses.stream().map(course -> {
            Counts c = counts.get(course.getId());
            return new CourseStats(course.getId(), course.getTitle(), c.pending, c.graded, c.returned,
                    c.reviews, average(c.ratingSum, c.reviews));
        }).toList();
        long pending = 0, graded = 0, returned = 0, reviewCount = 0, ratingSum = 0;
        for (Counts c : counts.values()) {
            pending += c.pending;
            graded += c.graded;
            returned += c.returned;
            reviewCount += c.reviews;
            ratingSum += c.ratingSum;
        }
        return new Dashboard(result, pending, graded, returned, reviewCount, average(ratingSum, reviewCount));
    }

    private static BigDecimal average(long sum, long count) {
        return count == 0 ? null : BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private static class Counts {
        long pending, graded, returned, reviews, ratingSum;
    }
}
