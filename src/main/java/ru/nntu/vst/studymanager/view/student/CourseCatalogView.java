package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.Route;
import ru.nntu.vst.studymanager.view.common.CourseReviewsDialog;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.service.StudentReviewService;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.service.StudentEnrollmentService;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "course-catalog", layout = MainView.class)
@ViewController(id = "Course.catalog")
@ViewDescriptor(path = "course-catalog-view.xml")
public class CourseCatalogView extends StandardView {
    @Autowired private CourseReviewsDialog courseReviewsDialog;
    @Autowired
    private StudentReviewService reviewService;
    private Map<UUID, StudentReviewService.Rating> ratings = Map.of();

    @ViewComponent
    private DataGrid<Course> coursesDataGrid;
    @ViewComponent
    private MessageBundle messageBundle;
    @Autowired
    private StudentEnrollmentService enrollmentService;
    @Autowired
    private Notifications notifications;

    @Autowired
    private CurrentAuthentication authentication;
    @ViewComponent
    private CollectionLoader<Course> coursesDl;

    @Subscribe
    public void onInit(final InitEvent event) {
        coursesDataGrid.addColumn(course -> {
            var rating = ratings.get(course.getId());
            return rating == null ? messageBundle.getMessage("noCourseRating")
                    : "★ " + rating.average().toPlainString() + " / 5 (" + rating.count() + ")";
        }).setHeader(messageBundle.getMessage("catalogRating")).setAutoWidth(true);
    }

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        User student = (User) authentication.getUser();
        ratings = reviewService.publishedRatings();
        coursesDl.setParameter("studentId", student.getId());
        coursesDl.load();
    }

    @Subscribe("enrollButton")
    public void onEnroll(final ClickEvent<Button> event) {
        Course course = coursesDataGrid.getSingleSelectedItem();
        if (course == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        String message = switch (enrollmentService.enroll(course.getId())) {
            case ENROLLED -> "enrolled";
            case ALREADY_ENROLLED -> "alreadyEnrolled";
            case UNAVAILABLE -> "unavailable";
        };
        notifications.create(messageBundle.getMessage(message)).show();
        coursesDl.load();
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
