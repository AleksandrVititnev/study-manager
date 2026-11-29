package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import org.springframework.stereotype.Component;
import ru.nntu.vst.studymanager.entity.*;
import java.util.UUID;
import java.util.Objects;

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
                && sameParent("select m.course.id from CourseModule m where m.id = :id", module.getId(), module.getCourse().getId());
    }

    public boolean canWrite(Lesson lesson) {
        return lesson.getModule() != null && ownsModule(lesson.getModule())
                && storedOwner("select l.module.course.instructor.id from Lesson l where l.id = :id", lesson.getId())
                && sameParent("select l.module.id from Lesson l where l.id = :id", lesson.getId(), lesson.getModule().getId());
    }

    public boolean canWrite(Assignment assignment) {
        if (assignment.getLesson() == null) return false;
        UUID lessonId = assignment.getLesson().getId();
        return ownsLesson(assignment.getLesson())
                && storedOwner("select a.lesson.module.course.instructor.id from Assignment a where a.id = :id", assignment.getId())
                && sameParent("select a.lesson.id from Assignment a where a.id = :id", assignment.getId(), lessonId);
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
}
