package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.security.StudentRole;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

@Service
public class ProgressService {
    public record LessonItem(UUID id, int number, String title, String description,
                             String material, String videoUrl, boolean completed) {}
    public record ModuleItem(String title, int number, List<LessonItem> lessons) {}
    public record CourseProgress(String title, boolean archived, List<ModuleItem> modules,
                                 int completed, int total) {
        public int percent() {
            return total == 0 ? 0 : (int) (100L * completed / total);
        }
    }

    public static class PendingAssignmentsException extends RuntimeException {}
    public static class PendingLessonsException extends RuntimeException {}
    public static class UngradedAssignmentsException extends RuntimeException {
        private final List<String> pendingTitles;

        public UngradedAssignmentsException(List<String> pendingTitles) {
            this.pendingTitles = List.copyOf(pendingTitles);
        }

        public List<String> getPendingTitles() {
            return pendingTitles;
        }
    }

    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public ProgressService(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    @Transactional(readOnly = true)
    public CourseProgress load(UUID enrollmentId) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, false);
        return snapshot(enrollment, student);
    }

    @Transactional
    public CourseProgress completeLesson(UUID enrollmentId, UUID lessonId) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, true);
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new AccessDeniedException("Active enrollment required");
        }
        Lesson lesson = dataManager.load(Lesson.class)
                .query("select l from Lesson l where l.id = :id and l.module.course.id = :courseId")
                .parameter("id", lessonId)
                .parameter("courseId", enrollment.getCourse().getId())
                .optional().orElseThrow(() -> new AccessDeniedException("Lesson unavailable"));

        Progress progress = dataManager.load(Progress.class)
                .query("select p from Progress p where p.student.id = :studentId and p.lesson.id = :lessonId")
                .parameter("studentId", student.getId())
                .parameter("lessonId", lessonId)
                .optional().orElse(null);
        if (progress == null) {
            progress = dataManager.create(Progress.class);
            progress.setStudent(student);
            progress.setLesson(lesson);
        }
        if (!Boolean.TRUE.equals(progress.getCompleted())) {
            progress.setCompleted(true);
            progress.setCompletedAt(LocalDateTime.now());
            dataManager.save(progress);
        }
        return snapshot(enrollment, student);
    }

    @Transactional
    public CourseProgress completeCourse(UUID enrollmentId) {
        User student = requireStudent();
        Enrollment enrollment = requireEnrollment(enrollmentId, student, true);
        CourseProgress result = snapshot(enrollment, student);
        if (enrollment.getStatus() == EnrollmentStatus.COMPLETED) return result;
        if (result.total() == 0 || result.completed() != result.total()) {
            throw new PendingLessonsException();
        }
        List<String> pending = pendingAssignments(enrollment, student);
        if (!pending.isEmpty()) {
            throw new UngradedAssignmentsException(pending);
        }
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        enrollment.setCompletedAt(LocalDateTime.now());
        dataManager.save(enrollment);
        return new CourseProgress(result.title(), true, result.modules(), result.completed(), result.total());
    }

    private List<String> pendingAssignments(Enrollment enrollment, User student) {
        UUID courseId = enrollment.getCourse().getId();
        List<Assignment> assignments = dataManager.load(Assignment.class)
                .query("select a from Assignment a where a.lesson.module.course.id = :courseId order by a.title")
                .parameter("courseId", courseId).list();
        Set<UUID> gradedIds = new HashSet<>(dataManager.loadValue(
                "select s.assigment.id from Submission s where s.student.id = :studentId and s.assigment.lesson.module.course.id = :courseId and s.status = :status and s.score is not null",
                UUID.class).parameter("studentId", student.getId())
                .parameter("courseId", courseId)
                .parameter("status", SubmissionStatus.GRADED.getId()).list());
        return assignments.stream().filter(a -> !gradedIds.contains(a.getId()))
                .map(Assignment::getTitle).toList();
    }

    private CourseProgress snapshot(Enrollment enrollment, User student) {
        UUID courseId = enrollment.getCourse().getId();
        List<CourseModule> modules = dataManager.load(CourseModule.class)
                .query("select m from CourseModule m where m.course.id = :courseId order by m.orderNumber, m.id")
                .parameter("courseId", courseId)
                .fetchPlan(builder -> builder.addFetchPlan("_base")
                        .add("lessons", lesson -> lesson.addFetchPlan("_base")))
                .list();
        Set<UUID> completedIds = new HashSet<>(dataManager.loadValue(
                        "select p.lesson.id from Progress p where p.student.id = :studentId and p.lesson.module.course.id = :courseId and p.completed = true",
                        UUID.class)
                .parameter("studentId", student.getId())
                .parameter("courseId", courseId)
                .list());
        List<ModuleItem> items = modules.stream().map(module -> new ModuleItem(
                module.getTitle(), module.getOrderNumber(), module.getLessons().stream()
                .sorted(java.util.Comparator.comparingInt(Lesson::getOrderNumber).thenComparing(Lesson::getId))
                .map(l -> new LessonItem(l.getId(), l.getOrderNumber(), l.getTitle(),
                        l.getDescription(), l.getMaterial(), l.getVideoUrl(), completedIds.contains(l.getId())))
                .toList())).toList();
        int total = items.stream().mapToInt(m -> m.lessons().size()).sum();
        int completed = (int) items.stream().flatMap(m -> m.lessons().stream())
                .filter(LessonItem::completed).count();
        return new CourseProgress(enrollment.getCourse().getTitle(),
                enrollment.getStatus() == EnrollmentStatus.COMPLETED, items, completed, total);
    }

    private Enrollment requireEnrollment(UUID id, User student, boolean lock) {
        var loader = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.id = :id and e.student.id = :studentId and e.status in ('ACTIVE', 'COMPLETED')")
                .parameter("id", id)
                .parameter("studentId", student.getId())
                .fetchPlan(builder -> builder.addFetchPlan("_base").add("course", "_instance_name"));
        if (lock) {
            loader.lockMode(LockModeType.PESSIMISTIC_WRITE);
        }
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
