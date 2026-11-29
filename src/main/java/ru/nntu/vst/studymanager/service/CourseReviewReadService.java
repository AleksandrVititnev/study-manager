package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.StudentRole;
import ru.nntu.vst.studymanager.security.InstructorRole;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CourseReviewReadService {
    public record ReviewItem(int rating, String text, LocalDateTime createdAt) {}
    public record Report(String title, BigDecimal average, long count,
                         Map<Integer, Long> distribution, List<ReviewItem> reviews) {}

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public CourseReviewReadService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional(readOnly = true)
    public Report load(UUID courseId) {
        if (!(authentication.getUser() instanceof User user) || !user.isEnabled()) {
            throw new AccessDeniedException("Course reviews unavailable");
        }
        var authorities = authentication.getAuthentication().getAuthorities();
        boolean student = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + StudentRole.CODE));
        boolean instructor = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE));
        if (!student && !instructor) throw new AccessDeniedException("Course reviews unavailable");

        String query = "select c from Course c where c.id = :courseId and ("
                + (student && instructor ? "c.status = 'PUBLISHED' or c.instructor.id = :userId"
                : student ? "c.status = 'PUBLISHED'" : "c.instructor.id = :userId") + ")";
        var loader = dataManager.load(Course.class).query(query).parameter("courseId", courseId)
                .fetchPlan("_instance_name");
        if (instructor) loader.parameter("userId", user.getId());
        Course course = loader.optional().orElseThrow(() -> new AccessDeniedException("Course reviews unavailable"));

        List<ReviewItem> items = dataManager.load(CourseReview.class)
                .query("select r from CourseReview r where r.course.id = :courseId order by r.createdAt desc, r.id")
                .parameter("courseId", courseId)
                .fetchPlan(b -> b.add("rating").add("reviewText").add("createdAt"))
                .list().stream()
                .map(r -> new ReviewItem(r.getRating(), r.getReviewText(), r.getCreatedAt())).toList();
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int rating = 1; rating <= 5; rating++) distribution.put(rating, 0L);
        long sum = 0;
        for (ReviewItem item : items) {
            distribution.merge(item.rating(), 1L, Long::sum);
            sum += item.rating();
        }
        BigDecimal average = items.isEmpty() ? null : BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(items.size()), 2, RoundingMode.HALF_UP);
        return new Report(course.getTitle(), average, items.size(), Map.copyOf(distribution), items);
    }
}
