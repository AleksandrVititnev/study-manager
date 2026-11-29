package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.JpqlRowLevelPolicy;
import io.jmix.security.role.annotation.PredicateRowLevelPolicy;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelBiPredicate;
import org.springframework.context.ApplicationContext;
import ru.nntu.vst.studymanager.service.InstructorContentGuard;
import io.jmix.security.role.annotation.RowLevelRole;
import ru.nntu.vst.studymanager.entity.*;

@RowLevelRole(name = "Instructor: own courses and submissions", code = InstructorRowLevelRole.CODE)
public interface InstructorRowLevelRole {
    String CODE = "instructor-own-data";

    @JpqlRowLevelPolicy(entityClass = Course.class, where = "{E}.instructor.id = :current_user_id")
    void course();

    @JpqlRowLevelPolicy(entityClass = CourseModule.class, where = "{E}.course.instructor.id = :current_user_id")
    void module();

    @JpqlRowLevelPolicy(entityClass = Lesson.class, where = "{E}.module.course.instructor.id = :current_user_id")
    void lesson();

    @JpqlRowLevelPolicy(entityClass = Assignment.class, where = "{E}.lesson.module.course.instructor.id = :current_user_id")
    void assignment();

    @JpqlRowLevelPolicy(entityClass = Submission.class, where = "{E}.assignment.lesson.module.course.instructor.id = :current_user_id")
    void submission();
    @PredicateRowLevelPolicy(entityClass = Course.class, actions = {RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE})
    default RowLevelBiPredicate<Course, ApplicationContext> writeCourse() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canWrite(entity);
    }

    @PredicateRowLevelPolicy(entityClass = CourseModule.class, actions = {RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE})
    default RowLevelBiPredicate<CourseModule, ApplicationContext> writeModule() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canWrite(entity);
    }

    @PredicateRowLevelPolicy(entityClass = Lesson.class, actions = {RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE})
    default RowLevelBiPredicate<Lesson, ApplicationContext> writeLesson() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canWrite(entity);
    }

    @PredicateRowLevelPolicy(entityClass = Assignment.class, actions = {RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE})
    default RowLevelBiPredicate<Assignment, ApplicationContext> writeAssignment() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canWrite(entity);
    }

    @PredicateRowLevelPolicy(entityClass = CourseModule.class, actions = RowLevelPolicyAction.DELETE)
    default RowLevelBiPredicate<CourseModule, ApplicationContext> deleteCourseModule() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canDelete(entity);
    }

    @PredicateRowLevelPolicy(entityClass = Lesson.class, actions = RowLevelPolicyAction.DELETE)
    default RowLevelBiPredicate<Lesson, ApplicationContext> deleteLesson() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canDelete(entity);
    }

    @PredicateRowLevelPolicy(entityClass = Assignment.class, actions = RowLevelPolicyAction.DELETE)
    default RowLevelBiPredicate<Assignment, ApplicationContext> deleteAssignment() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canDelete(entity);
    }

    @PredicateRowLevelPolicy(entityClass = CourseCategory.class, actions = RowLevelPolicyAction.DELETE)
    default RowLevelBiPredicate<CourseCategory, ApplicationContext> deleteCategory() {
        return (entity, context) -> context.getBean(InstructorContentGuard.class).canDelete(entity);
    }
}
