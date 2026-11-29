package ru.nntu.vst.studymanager.security;

import io.jmix.security.model.SecurityScope;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.role.annotation.ResourceRole;
import io.jmix.security.role.annotation.EntityPolicy;
import io.jmix.security.role.annotation.EntityAttributePolicy;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import ru.nntu.vst.studymanager.entity.*;

@ResourceRole(name = "InstructorRole", code = InstructorRole.CODE, scope = SecurityScope.UI)
public interface InstructorRole {
    String CODE = "instructor-role";

    @MenuPolicy(menuIds = {"Instructor.courses", "Instructor.submissions", "Assignment.list", "CourseCategory.list", "Instructor.createStudent"})
    @ViewPolicy(viewIds = {"Instructor.courses", "Instructor.submissions", "Instructor.progress", "Instructor.createStudent", "Course.detail", "CourseModule.detail", "Lesson.detail", "Lesson.list", "CourseModule.list", "Course.list", "CourseCategory.list", "CourseCategory.detail", "Assignment.list", "Assignment.detail"})
    void screens();

    @EntityPolicy(entityClass = Course.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE})
    @EntityAttributePolicy(entityClass = Course.class, attributes = {"title", "category", "difficultyLevel", "status", "createdAt", "instructor"}, action = EntityAttributePolicyAction.VIEW)
    @EntityAttributePolicy(entityClass = Course.class, attributes = {"title", "description", "category", "difficultyLevel", "status", "modules"}, action = EntityAttributePolicyAction.MODIFY)
    void course();

    @EntityPolicy(entityClass = CourseCategory.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.CREATE, EntityPolicyAction.DELETE})
    @EntityAttributePolicy(entityClass = CourseCategory.class, attributes = {"name", "description"}, action = EntityAttributePolicyAction.MODIFY)
    void category();

    @EntityPolicy(entityClass = CourseModule.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE, EntityPolicyAction.DELETE})
    @EntityAttributePolicy(entityClass = CourseModule.class, attributes = {"title", "course"}, action = EntityAttributePolicyAction.VIEW)
    @EntityAttributePolicy(entityClass = CourseModule.class, attributes = {"title", "description", "orderNumber", "course", "lessons"}, action = EntityAttributePolicyAction.MODIFY)
    void module();

    @EntityPolicy(entityClass = Lesson.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE, EntityPolicyAction.DELETE})
    @EntityAttributePolicy(entityClass = Lesson.class, attributes = {"title", "module"}, action = EntityAttributePolicyAction.VIEW)
    @EntityAttributePolicy(entityClass = Lesson.class, attributes = {"title", "description", "videoUrl", "material", "orderNumber", "module", "assignments"}, action = EntityAttributePolicyAction.MODIFY)
    void lesson();

    @EntityPolicy(entityClass = Assignment.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE, EntityPolicyAction.DELETE})
    @EntityAttributePolicy(entityClass = Assignment.class, attributes = {"title", "description", "lesson", "maxScore", "deadline", "answerType", "programmingLanguage"}, action = EntityAttributePolicyAction.VIEW)
    @EntityAttributePolicy(entityClass = Assignment.class, attributes = {"title", "description", "lesson", "maxScore", "deadline", "answerType", "programmingLanguage"}, action = EntityAttributePolicyAction.MODIFY)
    void assignment();

    @EntityPolicy(entityClass = User.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = User.class, attributes = {"firstName", "lastName", "username", "displayName"}, action = EntityAttributePolicyAction.VIEW)
    void user();

    @EntityPolicy(entityClass = Submission.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Submission.class, attributes = {"student", "assignment", "answer", "status", "score", "submittedAt", "gradedAt", "feedback", "gradedBy"}, action = EntityAttributePolicyAction.VIEW)
    void submission();
}
