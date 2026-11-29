package ru.nntu.vst.studymanager.view.instructor;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.core.DataManager;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.service.InstructorGradingService;
import ru.nntu.vst.studymanager.view.common.AnswerEditor;
import ru.nntu.vst.studymanager.view.main.MainView;
import java.util.UUID;

@Route(value = "instructor-submissions", layout = MainView.class)
@ViewController(id = "Instructor.submissions")
@ViewDescriptor(path = "instructor-submissions-view.xml")
public class InstructorSubmissionsView extends StandardView implements BeforeEnterObserver {
    @Autowired private CurrentAuthentication authentication;
    @Autowired private DataManager dataManager;
    @Autowired private InstructorGradingService gradingService;
    @Autowired private Notifications notifications;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent private CollectionLoader<Submission> submissionsDl;
    @ViewComponent private DataGrid<Submission> submissionsDataGrid;
    @ViewComponent private Span courseScope;
    private UUID courseId;

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        courseId = null;
        var values = event.getLocation().getQueryParameters().getParameters().get("courseId");
        if (values != null && !values.isEmpty()) {
            try { courseId = UUID.fromString(values.getFirst()); }
            catch (IllegalArgumentException ex) {
                event.rerouteTo(InstructorCoursesView.class);
                return;
            }
        }
        super.beforeEnter(event);
    }

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        reload();
    }

    private void reload() {
        UUID instructorId = ((User) authentication.getUser()).getId();
        submissionsDl.setParameter("instructorId", instructorId);
        submissionsDl.setParameter("allCourses", courseId == null);
        submissionsDl.setParameter("courseId", courseId == null ? new UUID(0, 0) : courseId);
        if (courseId == null) {
            courseScope.setText(messageBundle.getMessage("allCourses"));
        } else {
            String title = dataManager.load(Course.class)
                    .query("select c from Course c where c.id = :id and c.instructor.id = :instructorId")
                    .parameter("id", courseId).parameter("instructorId", instructorId)
                    .fetchPlan("_instance_name").optional().map(Course::getTitle)
                    .orElse(messageBundle.getMessage("courseUnavailable"));
            courseScope.setText(messageBundle.formatMessage("selectedCourse", title));
        }
        submissionsDl.setFirstResult(0);
        submissionsDl.load();
    }

    @Subscribe("allCoursesButton")
    public void onAllCourses(final ClickEvent<Button> event) {
        if (courseId != null) {
            getUI().ifPresent(ui -> ui.navigate(InstructorSubmissionsView.class));
        } else {
            reload();
        }
    }

    @Subscribe("reviewButton")
    public void onReview(final ClickEvent<Button> event) {
        Submission submission = submissionsDataGrid.getSingleSelectedItem();
        if (submission == null) {
            notifications.create(messageBundle.getMessage("selectSubmission")).show();
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setId("submissionReviewDialog");
        dialog.setHeaderTitle(messageBundle.getMessage("reviewSubmission"));
        dialog.setWidth("650px");
        dialog.setMaxWidth("95vw");
        VerticalLayout content = new VerticalLayout();
        content.add(new Span(submission.getStudent().getDisplayName()),
                new Span(submission.getAssignment().getTitle()),
                new Span(messageBundle.formatMessage("maxScore", submission.getAssignment().getMaxScore().stripTrailingZeros().toPlainString())));
        var answer = AnswerEditor.create(messageBundle.getMessage("answer"), "reviewAnswerField",
                submission.getAnswer(), submission.getAssignment().getAnswerType(),
                submission.getAssignment().getProgrammingLanguage(), true);
        content.add(AnswerEditor.component(answer));
        BigDecimalField score = new BigDecimalField(messageBundle.getMessage("score"));
        score.setId("reviewScoreField");
        score.setWidthFull();
        if (submission.getScore() != null) score.setValue(submission.getScore());
        TextArea feedback = new TextArea(messageBundle.getMessage("feedback"));
        feedback.setId("reviewFeedbackField");
        feedback.setWidthFull();
        feedback.setValue(submission.getFeedback() == null ? "" : submission.getFeedback());
        boolean editable = submission.getStatus() == SubmissionStatus.SUBMITTED;
        score.setReadOnly(!editable);
        feedback.setReadOnly(!editable);
        content.add(score, feedback);
        dialog.add(content);
        dialog.getFooter().add(new Button(messageBundle.getMessage("close"), e -> dialog.close()));
        if (editable) {
            Button returnButton = new Button(messageBundle.getMessage("returnForRevision"), e ->
                    review(submission, score, feedback, true, dialog));
            returnButton.setId("returnSubmissionButton");
            Button gradeButton = new Button(messageBundle.getMessage("grade"), e ->
                    review(submission, score, feedback, false, dialog));
            gradeButton.setId("gradeSubmissionButton");
            dialog.getFooter().add(returnButton, gradeButton);
        }
        dialog.open();
    }

    private void review(Submission submission, BigDecimalField score, TextArea feedback,
                        boolean returned, Dialog dialog) {
        try {
            var result = gradingService.review(submission.getId(), submission.getVersion(),
                    score.getValue(), feedback.getValue(), returned);
            notifications.create(messageBundle.getMessage("reviewResult." + result.name())).show();
            if (result == InstructorGradingService.Result.SAVED
                    || result == InstructorGradingService.Result.STALE
                    || result == InstructorGradingService.Result.NOT_SUBMITTED) {
                dialog.close();
                reload();
            }
        } catch (AccessDeniedException ex) {
            dialog.close();
            reload();
            notifications.create(messageBundle.getMessage("accessDenied")).show();
        }
    }
}
