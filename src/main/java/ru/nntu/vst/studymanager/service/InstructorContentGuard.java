package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.stereotype.Component;
import ru.nntu.vst.studymanager.entity.*;
import java.util.UUID;

@Component
public class InstructorContentGuard {
    private final UnconstrainedDataManager dataManager;
    private final CurrentAuthentication authentication;

    public InstructorContentGuard(UnconstrainedDataManager dataManager, CurrentAuthentication authentication) {
        this.dataManager = dataManager;
        this.authentication = authentication;
    }

    private UUID instructorId() {
        return ((User) authentication.getUser()).getId();
    }

    public boolean canWrite(Course course) {
        if (course.getInstructor() == null || !instructorId().equals(course.getInstructor().getId())) return false;
        return storedOwner("select c.instructor.id from Course c where c.id = :id", course.getId());
    }

    public boolean canWrite(CourseModule module) {
        return module.getCourse() != null && ownsCourse(module.getCourse())
                && storedOwner("select m.course.instructor.id from CourseModule m where m.id = :id", module.getId())
                && sameParent("select m.course.id from CourseModule m where m.id = :id", module.getId(), module.getCourse().getId())
                && allowsAddition("select m.id from CourseModule m where m.id = :id", module.getId(), module.getCourse().getId());
    }

    public boolean canWrite(Lesson lesson) {
        return lesson.getModule() != null && ownsModule(lesson.getModule())
                && storedOwner("select l.module.course.instructor.id from Lesson l where l.id = :id", lesson.getId())
                && sameParent("select l.module.id from Lesson l where l.id = :id", lesson.getId(), lesson.getModule().getId())
                && allowsAddition("select l.id from Lesson l where l.id = :id", lesson.getId(), courseId(lesson.getModule()));
    }

    public boolean canWrite(Assignment assignment) {
        if (assignment.getLesson() == null) return false;
        UUID lessonId = assignment.getLesson().getId();
        return ownsLesson(assignment.getLesson())
                && storedOwner("select a.lesson.module.course.instructor.id from Assignment a where a.id = :id", assignment.getId())
                && sameParent("select a.lesson.id from Assignment a where a.id = :id", assignment.getId(), lessonId)
                && preservesAwardedScores(assignment)
                && preservesAnswerFormat(assignment)
                && allowsAddition("select a.id from Assignment a where a.id = :id", assignment.getId(), courseId(assignment.getLesson()));
    }

    /**
     * Existing content remains editable, but a completed enrollment must not
     * acquire new required content. Resolve persisted parents by ID so that
     * shallow fetch plans do not require traversing unloaded relationships.
     */
    private boolean allowsAddition(String existingQuery, UUID entityId, UUID courseId) {
        if (dataManager.loadValue(existingQuery, UUID.class).parameter("id", entityId).optional().isPresent()) {
            return true;
        }
        return courseId != null && noReferences(
                "select count(e) from Enrollment e where e.course.id = :id and e.status = 'COMPLETED'", courseId);
    }

    private UUID courseId(CourseModule module) {
        return dataManager.loadValue("select m.course.id from CourseModule m where m.id = :id", UUID.class)
                .parameter("id", module.getId()).optional()
                .orElseGet(() -> module.getCourse() == null ? null : module.getCourse().getId());
    }

    private UUID courseId(Lesson lesson) {
        return dataManager.loadValue("select l.module.course.id from Lesson l where l.id = :id", UUID.class)
                .parameter("id", lesson.getId()).optional()
                .orElseGet(() -> lesson.getModule() == null ? null : courseId(lesson.getModule()));
    }

    /** Prevent changing the interpretation of previously submitted answers. */
    private boolean preservesAnswerFormat(Assignment assignment) {
        if (assignment.getAnswerType() == null || assignment.getProgrammingLanguage() == null) return false;
        if (noReferences("select count(s) from Submission s where s.assignment.id = :id", assignment.getId())) {
            return true;
        }
        // Do not load the entity being saved from inside its row-level write predicate.
        // A scalar query checks the stored format without merging an Assignment instance.
        return dataManager.loadValue(
                        "select count(a) from Assignment a where a.id = :id and a.answerType = :type "
                                + "and (a.answerType = 'TEXT' or a.programmingLanguage = :language)",
                        Long.class)
                .parameter("id", assignment.getId())
                .parameter("type", assignment.getAnswerType().getId())
                .parameter("language", assignment.getProgrammingLanguage().getId())
                .one() == 1;
    }

    /** Existing grades must remain valid when an instructor changes the assignment maximum. */
    private boolean preservesAwardedScores(Assignment assignment) {
        if (assignment.getMaxScore() == null || assignment.getMaxScore().signum() <= 0) {
            return false;
        }
        return dataManager.loadValue(
                        "select count(s) from Submission s where s.assignment.id = :id and s.score > :maximum",
                        Long.class)
                .parameter("id", assignment.getId())
                .parameter("maximum", assignment.getMaxScore())
                .one() == 0;
    }

    private boolean ownsLesson(Lesson lesson) {
        return dataManager.loadValue("select l.module.course.instructor.id from Lesson l where l.id = :id", UUID.class)
                .parameter("id", lesson.getId()).optional().map(instructorId()::equals)
                .orElseGet(() -> lesson.getModule() != null && ownsModule(lesson.getModule()));
    }

    private boolean ownsCourse(Course course) {
        return dataManager.loadValue("select c.instructor.id from Course c where c.id = :id", UUID.class)
                .parameter("id", course.getId()).optional().map(instructorId()::equals)
                .orElseGet(() -> course.getInstructor() != null && instructorId().equals(course.getInstructor().getId()));
    }

    private boolean ownsModule(CourseModule module) {
        return dataManager.loadValue("select m.course.instructor.id from CourseModule m where m.id = :id", UUID.class)
                .parameter("id", module.getId()).optional().map(instructorId()::equals)
                .orElseGet(() -> module.getCourse() != null && ownsCourse(module.getCourse()));
    }

    private boolean storedOwner(String query, UUID id) {
        return dataManager.loadValue(query, UUID.class).parameter("id", id)
                .optional().map(instructorId()::equals).orElse(true);
    }

    private boolean sameParent(String query, UUID id, UUID parentId) {
        return dataManager.loadValue(query, UUID.class).parameter("id", id)
                .optional().map(parentId::equals).orElse(true);
    }
    public boolean canDelete(CourseModule module) {
        return mayDelete("select m.course.id from CourseModule m where m.id = :id and m.course.instructor.id = :instructorId and m.course.status = 'DRAFT'", module.getId())
                && noReferences("select count(p) from Progress p where p.lesson.module.id = :id", module.getId())
                && noReferences("select count(s) from Submission s where s.assignment.lesson.module.id = :id", module.getId());
    }

    public boolean canDelete(Lesson lesson) {
        return mayDelete("select l.module.course.id from Lesson l where l.id = :id and l.module.course.instructor.id = :instructorId and l.module.course.status = 'DRAFT'", lesson.getId())
                && noReferences("select count(p) from Progress p where p.lesson.id = :id", lesson.getId())
                && noReferences("select count(s) from Submission s where s.assignment.lesson.id = :id", lesson.getId());
    }

    public boolean canDelete(Assignment assignment) {
        return mayDelete("select a.lesson.module.course.id from Assignment a where a.id = :id and a.lesson.module.course.instructor.id = :instructorId and a.lesson.module.course.status = 'DRAFT'", assignment.getId())
                && noReferences("select count(s) from Submission s where s.assignment.id = :id", assignment.getId());
    }

    private boolean mayDelete(String query, UUID id) {
        return dataManager.loadValue(query, UUID.class)
                .parameter("id", id).parameter("instructorId", instructorId()).optional()
                .filter(courseId -> noReferences("select count(e) from Enrollment e where e.course.id = :id", courseId))
                .filter(courseId -> noReferences("select count(r) from CourseReview r where r.course.id = :id", courseId))
                .isPresent();
    }

    public boolean canDelete(CourseCategory category) {
        return noReferences("select count(c) from Course c where c.category.id = :id", category.getId());
    }

    private boolean noReferences(String query, UUID id) {
        return dataManager.loadValue(query, Long.class).parameter("id", id).one() == 0;
    }
}
