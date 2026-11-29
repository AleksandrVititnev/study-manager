package ru.nntu.vst.studymanager.instructor;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.security.CurrentStudyUser;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

import ru.nntu.vst.studymanager.view.instructor.InstructorCoursesView;
import ru.nntu.vst.studymanager.view.instructor.InstructorCreateStudentView;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.security.StudentRole;
import ru.nntu.vst.studymanager.security.StudentRowLevelRole;
import ru.nntu.vst.studymanager.security.UiMinimalRole;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.button.Button;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.UUID;
import java.util.Set;
import java.util.stream.Collectors;

@UiTest(authenticator = StudyUiTestAuthenticator.Instructor.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
class InstructorCabinetUiTest {
    @Autowired ViewNavigators navigators;
    @Autowired CurrentStudyUser currentUser;
    @Autowired UnconstrainedDataManager dataManager;
    @Autowired SystemAuthenticator authenticator;
    @Autowired PasswordEncoder passwordEncoder;
    private final String username = "ui-student-" + UUID.randomUUID();

    @Test
    void instructorCanOpenCourses() {
        assertTrue(currentUser.isInstructor());
        assertFalse(currentUser.isStudent());
        navigators.view(UiTestUtils.getCurrentView(), InstructorCoursesView.class).navigate();
        assertInstanceOf(InstructorCoursesView.class, UiTestUtils.getCurrentView());
    }

    @Test
    void instructorCreatesStudentWithExactlyStudentRoles() {
        InstructorCreateStudentView view = openForm();
        fillForm(view, "temporary123", "temporary123");
        Button create = UiTestUtils.getComponent(view, "createStudentButton");
        create.click();

        User student = dataManager.load(User.class)
                .query("select u from User u where u.username = :username")
                .parameter("username", username).one();
        assertEquals("Test", student.getFirstName());
        assertTrue(Boolean.TRUE.equals(student.getPasswordChangeRequired()));
        assertTrue(passwordEncoder.matches("temporary123", student.getPassword()));
        var roles = dataManager.load(RoleAssignmentEntity.class)
                .query("select r from sec_RoleAssignmentEntity r where r.username = :username")
                .parameter("username", username).list();
        assertEquals(3, roles.size());
        assertEquals(Set.of(StudentRole.CODE, StudentRowLevelRole.CODE, UiMinimalRole.CODE),
                roles.stream().map(RoleAssignmentEntity::getRoleCode).collect(Collectors.toSet()));
    }

    @Test
    void mismatchedPasswordsDoNotCreateStudent() {
        InstructorCreateStudentView view = openForm();
        fillForm(view, "temporary123", "different123");
        Button create = UiTestUtils.getComponent(view, "createStudentButton");
        create.click();
        assertTrue(dataManager.load(User.class)
                .query("select u from User u where u.username = :username")
                .parameter("username", username).optional().isEmpty());
    }

    private InstructorCreateStudentView openForm() {
        navigators.view(UiTestUtils.getCurrentView(), InstructorCreateStudentView.class).navigate();
        return UiTestUtils.getCurrentView();
    }

    private void fillForm(InstructorCreateStudentView view, String password, String confirmation) {
        TextField login = UiTestUtils.getComponent(view, "usernameField");
        TextField firstName = UiTestUtils.getComponent(view, "firstNameField");
        TextField lastName = UiTestUtils.getComponent(view, "lastNameField");
        PasswordField pass = UiTestUtils.getComponent(view, "passwordField");
        PasswordField confirm = UiTestUtils.getComponent(view, "confirmPasswordField");
        login.setValue(username);
        firstName.setValue("Test");
        lastName.setValue("Student");
        pass.setValue(password);
        confirm.setValue(confirmation);
    }

    @AfterEach
    void cleanup() {
        authenticator.begin("admin");
        try {
            StudyUiTestAuthenticator.removeAccount(dataManager, username);
        } finally {
            authenticator.end();
        }
    }
}
