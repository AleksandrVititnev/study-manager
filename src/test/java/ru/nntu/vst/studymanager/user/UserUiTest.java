package ru.nntu.vst.studymanager.user;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.user.UserDetailView;
import ru.nntu.vst.studymanager.view.user.UserListView;
import io.jmix.core.DataManager;
import io.jmix.core.security.CurrentAuthentication;
import ru.nntu.vst.studymanager.test_support.AdminUiTestAuthenticator;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.textfield.JmixPasswordField;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.data.grid.DataGridItems;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Sample UI integration test for the User entity.
 */
@UiTest(authenticator = AdminUiTestAuthenticator.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
public class UserUiTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewNavigators viewNavigators;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired CurrentAuthentication currentAuthentication;
    private final String username = "test-user-" + UUID.randomUUID();

    @Test
    void test_createUser() {
        Assertions.assertEquals("admin", currentAuthentication.getUser().getUsername());
        // Navigate to user list view
        viewNavigators.view(UiTestUtils.getCurrentView(), UserListView.class).navigate();

        UserListView userListView = UiTestUtils.getCurrentView();

        // click "Create" button
        JmixButton createBtn = UiTestUtils.getComponent(userListView, "createButton");
        createBtn.click();

        // Get detail view
        UserDetailView userDetailView = UiTestUtils.getCurrentView();

        // Set username and password in the fields
        TypedTextField<String> usernameField = UiTestUtils.getComponent(userDetailView, "usernameField");
        usernameField.setValue(username);
        TypedTextField<String> firstNameField = UiTestUtils.getComponent(userDetailView, "firstNameField");
        firstNameField.setValue("Test");

        JmixPasswordField passwordField = UiTestUtils.getComponent(userDetailView, "passwordField");
        passwordField.setValue("test-passwd");

        JmixPasswordField confirmPasswordField = UiTestUtils.getComponent(userDetailView, "confirmPasswordField");
        confirmPasswordField.setValue("test-passwd");

        // Click "OK"
        JmixButton commitAndCloseBtn = UiTestUtils.getComponent(userDetailView, "saveAndCloseButton");
        commitAndCloseBtn.click();

        // Get navigated user list view
        userListView = UiTestUtils.getCurrentView();

        // Check the created user is shown in the table
        DataGrid<User> usersDataGrid = UiTestUtils.getComponent(userListView, "usersDataGrid");

        DataGridItems<User> usersDataGridItems = usersDataGrid.getItems();
        Assertions.assertNotNull(usersDataGridItems);

        usersDataGridItems.getItems().stream()
                .filter(u -> u.getUsername().equals(username))
                .findFirst()
                .orElseThrow();
        User saved = dataManager.load(User.class).query("select u from User u where u.username = :username")
                .parameter("username", username).one();
        Assertions.assertEquals("Test", saved.getFirstName());
        Assertions.assertTrue(passwordEncoder.matches("test-passwd", saved.getPassword()));
    }

    @AfterEach
    void tearDown() {
        dataManager.load(User.class)
                .query("select u from User u where u.username = :username")
                .parameter("username", username)
                .list()
                .forEach(u -> dataManager.remove(u));
    }
}
