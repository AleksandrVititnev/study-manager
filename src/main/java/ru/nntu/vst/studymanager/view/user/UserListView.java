package ru.nntu.vst.studymanager.view.user;

import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.main.MainView;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.Notifications;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.service.StudyAccountService;
import io.jmix.flowui.view.*;

@Route(value = "users", layout = MainView.class)
@ViewController(id = "User.list")
@ViewDescriptor(path = "user-list-view.xml")
@LookupComponent("usersDataGrid")
@DialogMode(width = "64em")
public class UserListView extends StandardListView<User> {
    @Autowired private StudyAccountService accounts;
    @Autowired private Notifications notifications;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent private DataGrid<User> usersDataGrid;
    @ViewComponent private Button assignStudentButton;
    @ViewComponent private Button assignInstructorButton;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        boolean admin = accounts.isAdministrator();
        assignStudentButton.setVisible(admin);
        assignInstructorButton.setVisible(admin);
    }

    @Subscribe("assignStudentButton")
    public void onAssignStudent(final ClickEvent<Button> event) {
        assign(StudyAccountService.Profile.STUDENT);
    }

    @Subscribe("assignInstructorButton")
    public void onAssignInstructor(final ClickEvent<Button> event) {
        assign(StudyAccountService.Profile.INSTRUCTOR);
    }

    private void assign(StudyAccountService.Profile profile) {
        User user = usersDataGrid.getSingleSelectedItem();
        if (user == null) {
            notifications.create(messageBundle.getMessage("selectAccount")).show();
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(messageBundle.getMessage(profile == StudyAccountService.Profile.STUDENT
                ? "assignStudent" : "assignInstructor"));
        dialog.setText(messageBundle.getMessage("assignConfirm") + " " + user.getUsername());
        dialog.setCancelable(true);
        dialog.setCancelText(messageBundle.getMessage("assignCancel"));
        dialog.setConfirmText(messageBundle.getMessage("assignApply"));
        dialog.addConfirmListener(e -> {
            var result = accounts.assignProfile(user.getId(), profile);
            notifications.create(messageBundle.getMessage("accountResult." + result.name())).show();
        });
        dialog.open();
    }
}
