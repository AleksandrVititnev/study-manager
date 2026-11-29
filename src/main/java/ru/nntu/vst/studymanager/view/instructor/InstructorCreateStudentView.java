package ru.nntu.vst.studymanager.view.instructor;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.PasswordField;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.service.StudyAccountService;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "instructor-create-student", layout = MainView.class)
@ViewController(id = "Instructor.createStudent")
@ViewDescriptor(path = "instructor-create-student-view.xml")
public class InstructorCreateStudentView extends StandardView {
    @Autowired private StudyAccountService accounts;
    @Autowired private Notifications notifications;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent private TextField usernameField;
    @ViewComponent private TextField firstNameField;
    @ViewComponent private TextField lastNameField;
    @ViewComponent private PasswordField passwordField;
    @ViewComponent private PasswordField confirmPasswordField;

    @Subscribe("createStudentButton")
    public void onCreateStudent(final ClickEvent<Button> event) {
        if (!passwordField.getValue().equals(confirmPasswordField.getValue())) {
            notifications.create(messageBundle.getMessage("studentPasswordsMismatch")).show();
            return;
        }
        var result = accounts.createStudent(usernameField.getValue().strip(), firstNameField.getValue(),
                lastNameField.getValue(), passwordField.getValue());
        passwordField.clear();
        confirmPasswordField.clear();
        notifications.create(messageBundle.getMessage("accountResult." + result.name())).show();
        if (result == StudyAccountService.Result.SAVED) {
            usernameField.clear();
            firstNameField.clear();
            lastNameField.clear();
        }
    }
}
