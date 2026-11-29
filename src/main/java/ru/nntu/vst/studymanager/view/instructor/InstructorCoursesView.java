package ru.nntu.vst.studymanager.view.instructor;

import com.vaadin.flow.router.Route;
import ru.nntu.vst.studymanager.view.common.CourseReviewsDialog;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "instructor-courses", layout = MainView.class)
@ViewController(id = "Instructor.courses")
@ViewDescriptor(path = "instructor-courses-view.xml")
public class InstructorCoursesView extends StandardView {
    @Autowired private CourseReviewsDialog courseReviewsDialog;
    @Autowired private CurrentAuthentication authentication;
    @Autowired private Notifications notifications;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent private CollectionLoader<Course> coursesDl;
    @ViewComponent private DataGrid<Course> coursesDataGrid;

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        coursesDl.setParameter("instructorId", ((User) authentication.getUser()).getId());
        coursesDl.load();
    }

    @Subscribe("openSubmissionsButton")
    public void onOpenSubmissions(final ClickEvent<Button> event) {
        Course course = coursesDataGrid.getSingleSelectedItem();
        if (course == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        getUI().ifPresent(ui -> ui.navigate(InstructorSubmissionsView.class,
                new com.vaadin.flow.router.QueryParameters(java.util.Map.of("courseId",
                        java.util.List.of(course.getId().toString())))));
    }

    @Subscribe("openProgressButton")
    public void onOpenProgress(final ClickEvent<Button> event) {
        Course course = coursesDataGrid.getSingleSelectedItem();
        if (course == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        getUI().ifPresent(ui -> ui.navigate(InstructorProgressView.class,
                new RouteParameters("courseId", course.getId().toString())));
    }

    @Subscribe("openReviewsButton")
    public void onOpenReviews(final ClickEvent<Button> event) {
        Course course = coursesDataGrid.getSingleSelectedItem();
        if (course == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        courseReviewsDialog.open(course.getId());
    }
}
