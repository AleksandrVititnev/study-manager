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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class StudentReviewService {
    public record Review(Integer rating, String text) {}
    public record Rating(BigDecimal average, long count) {}
    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public StudentReviewService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    private User requireStudent() {
        if (!(authentication.getUser() instanceof User student) || !student.isEnabled()
                || authentication.getAuthentication().getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE))) {
            throw new AccessDeniedException("Student role required");
        }
        return student;
    }

    private Enrollment requireCompleted(UUID enrollmentId, User student, boolean lock) {
        var loader = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.id = :id and e.student.id = :studentId and e.status = 'COMPLETED'")
                .parameter("id", enrollmentId).parameter("studentId", student.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("course", "_instance_name"));
        if (lock) loader.lockMode(LockModeType.PESSIMISTIC_WRITE);
        return loader.optional().orElseThrow(() -> new AccessDeniedException("Completed enrollment required"));
    }

    private Optional<CourseReview> findReview(User student, Course course) {
        return dataManager.load(CourseReview.class)
                .query("select r from CourseReview r where r.student.id = :studentId and r.course.id = :courseId")
                .parameter("studentId", student.getId()).parameter("courseId", course.getId())
                .fetchPlan("_base").optional();
    }

    @Transactional(readOnly = true)
    public Review load(UUID enrollmentId) {
        User student = requireStudent();
        Enrollment enrollment = requireCompleted(enrollmentId, student, false);
        return findReview(student, enrollment.getCourse())
                .map(r -> new Review(r.getRating(), r.getReviewText())).orElse(new Review(null, null));
    }

    @Transactional
    public void save(UUID enrollmentId, Integer rating, String text) {
        User student = requireStudent();
        Enrollment enrollment = requireCompleted(enrollmentId, student, true);
        if (rating == null || rating < 1 || rating > 5) throw new IllegalArgumentException("Rating must be 1 to 5");
        CourseReview review = findReview(student, enrollment.getCourse()).orElseGet(() -> {
            CourseReview created = dataManager.create(CourseReview.class);
            created.setStudent(student);
            created.setCourse(enrollment.getCourse());
            created.setCreatedAt(LocalDateTime.now());
            return created;
        });
        review.setRating(rating);
        review.setReviewText(text == null || text.isBlank() ? null : text.strip());
        dataManager.save(review);
    }

    @Transactional(readOnly = true)
    public Map<UUID, Rating> publishedRatings() {
        requireStudent();
        var rows = dataManager.loadValues(
                "select r.course.id, count(r), sum(r.rating) from CourseReview r "
                        + "where r.course.status = 'PUBLISHED' group by r.course.id")
                .properties("courseId", "amount", "ratingSum").list();
        Map<UUID, Rating> result = new HashMap<>();
        for (var row : rows) {
            long count = ((Number) row.getValue("amount")).longValue();
            long sum = ((Number) row.getValue("ratingSum")).longValue();
            result.put(row.<UUID>getValue("courseId"), new Rating(BigDecimal.valueOf(sum)
                    .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP), count));
        }
        return Map.copyOf(result);
    }
}
