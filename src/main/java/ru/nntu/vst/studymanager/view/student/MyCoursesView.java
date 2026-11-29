package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.grid.DataGrid;
import ru.nntu.vst.studymanager.entity.EnrollmentStatus;
import ru.nntu.vst.studymanager.service.StudentEnrollmentService;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Enrollment;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "my-courses", layout = MainView.class)
@ViewController(id = "Student.myCourses")
@ViewDescriptor(path = "my-courses-view.xml")
public class MyCoursesView extends StandardView {
    @Autowired
    private CurrentAuthentication authentication;
    @ViewComponent
    private CollectionLoader<Enrollment> enrollmentsDl;

    @Autowired
    private StudentEnrollmentService enrollmentService;
    @Autowired
    private Notifications notifications;
    @ViewComponent
    private MessageBundle messageBundle;
    @ViewComponent
    private DataGrid<Enrollment> enrollmentsDataGrid;

    @Subscribe("cancelEnrollmentButton")
    public void onCancelEnrollment(final ClickEvent<Button> event) {
        Enrollment enrollment = enrollmentsDataGrid.getSingleSelectedItem();
        if (enrollment == null) {
            notifications.create(messageBundle.getMessage("selectActiveEnrollment")).show();
            return;
        }
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            notifications.create(messageBundle.getMessage("enrollmentNotActive")).show();
            enrollmentsDl.load();
            return;
        }

        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(messageBundle.getMessage("cancelEnrollmentButton"));
        dialog.setText(messageBundle.getMessage("cancelEnrollmentConfirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(messageBundle.getMessage("keepEnrollment"));
        dialog.setConfirmText(messageBundle.getMessage("cancelEnrollmentButton"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(confirm -> {
            StudentEnrollmentService.CancelResult result = enrollmentService.cancel(enrollment.getId());
            notifications.create(messageBundle.getMessage(
                    result == StudentEnrollmentService.CancelResult.CANCELLED
                            ? "enrollmentCancelled" : "enrollmentNotActive")).show();
            enrollmentsDl.load();
        });
        dialog.open();
    }

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        User user = (User) authentication.getUser();
        enrollmentsDl.setParameter("studentId", user.getId());
        enrollmentsDl.load();
    }

    @Subscribe("openCourseButton")
    public void onOpenCourse(final ClickEvent<Button> event) {
        Enrollment enrollment = enrollmentsDataGrid.getSingleSelectedItem();
        if (enrollment == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        getUI().ifPresent(ui -> ui.navigate(StudentCourseView.class,
                new RouteParameters("enrollmentId", enrollment.getId().toString())));
    }
}
