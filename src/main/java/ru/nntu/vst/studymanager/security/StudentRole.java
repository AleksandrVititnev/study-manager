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

@ResourceRole(name = "StudentRole", code = StudentRole.CODE, scope = SecurityScope.UI)
public interface StudentRole {
    String CODE = "student-role";

    @MenuPolicy(menuIds = {"Course.catalog", "Student.myCourses", "Student.courseArchive"})
    @ViewPolicy(viewIds = {"Course.catalog", "Student.myCourses", "Student.courseArchive", "Student.course"})
    void screens();

    @EntityPolicy(entityClass = Course.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Course.class, attributes = {"title", "description", "difficultyLevel", "category", "instructor", "status", "createdAt"}, action = EntityAttributePolicyAction.VIEW)
    void course();

    @EntityPolicy(entityClass = CourseCategory.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = CourseCategory.class, attributes = {"name"}, action = EntityAttributePolicyAction.VIEW)
    void category();

    @EntityPolicy(entityClass = User.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = User.class, attributes = {"firstName", "lastName", "username", "displayName"}, action = EntityAttributePolicyAction.VIEW)
    void instructor();

    @EntityPolicy(entityClass = Enrollment.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Enrollment.class, attributes = {"course", "student", "status", "enrolledAt", "completedAt"}, action = EntityAttributePolicyAction.VIEW)
    void enrollment();
}
