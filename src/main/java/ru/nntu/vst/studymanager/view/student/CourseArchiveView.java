package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.springframework.security.access.AccessDeniedException;
import ru.nntu.vst.studymanager.service.StudentReviewService;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.MessageBundle;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Enrollment;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "course-archive", layout = MainView.class)
@ViewController(id = "Student.courseArchive")
@ViewDescriptor(path = "course-archive-view.xml")
public class CourseArchiveView extends StandardView {
    @Autowired
    private StudentReviewService reviewService;
    @Autowired
    private CurrentAuthentication authentication;

    @ViewComponent
    private CollectionLoader<Enrollment> enrollmentsDl;

    @ViewComponent
    private DataGrid<Enrollment> enrollmentsDataGrid;
    @ViewComponent
    private MessageBundle messageBundle;
    @Autowired
    private Notifications notifications;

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

    @Subscribe("reviewCourseButton")
    public void onReviewCourse(final ClickEvent<Button> event) {
        Enrollment enrollment = enrollmentsDataGrid.getSingleSelectedItem();
        if (enrollment == null) {
            notifications.create(messageBundle.getMessage("selectCourse")).show();
            return;
        }
        try {
            var existing = reviewService.load(enrollment.getId());
            Dialog dialog = new Dialog();
            dialog.setId("courseReviewDialog");
            dialog.setHeaderTitle(messageBundle.getMessage("reviewCourse") + ": " + enrollment.getCourse().getTitle());
            Select<Integer> rating = new Select<>();
            rating.setId("courseRatingField");
            rating.setLabel(messageBundle.getMessage("reviewRating"));
            rating.setItems(1, 2, 3, 4, 5);
            rating.setItemLabelGenerator(value -> "★".repeat(value) + "☆".repeat(5 - value) + " (" + value + ")");
            if (existing.rating() != null) rating.setValue(existing.rating());
            rating.setRequiredIndicatorVisible(true);
            rating.setWidthFull();
            TextArea comment = new TextArea(messageBundle.getMessage("reviewComment"));
            comment.setId("courseReviewCommentField");
            comment.setWidthFull();
            comment.setValue(existing.text() == null ? "" : existing.text());
            dialog.add(new VerticalLayout(rating, comment));
            dialog.setWidth("500px");
            dialog.setMaxWidth("95vw");
            dialog.getFooter().add(new Button(messageBundle.getMessage("reviewCancel"), e -> dialog.close()));
            Button save = new Button(messageBundle.getMessage("reviewSave"), e -> {
                if (rating.getValue() == null) {
                    rating.setInvalid(true);
                    rating.setErrorMessage(messageBundle.getMessage("reviewRatingRequired"));
                    return;
                }
                try {
                    reviewService.save(enrollment.getId(), rating.getValue(), comment.getValue());
                    dialog.close();
                    notifications.create(messageBundle.getMessage("reviewSaved")).show();
                } catch (AccessDeniedException ex) {
                    dialog.close();
                    notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
                    enrollmentsDl.load();
                }
            });
            save.setId("saveCourseReviewButton");
            dialog.getFooter().add(save);
            dialog.open();
        } catch (AccessDeniedException ex) {
            notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
            enrollmentsDl.load();
        }
    }
}
