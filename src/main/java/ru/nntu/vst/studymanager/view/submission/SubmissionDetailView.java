package ru.nntu.vst.studymanager.view.submission;

import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.entity.Submission;
import ru.nntu.vst.studymanager.entity.SubmissionStatus;
import ru.nntu.vst.studymanager.view.main.MainView;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Route(value = "submissions/:id", layout = MainView.class)
@ViewController(id = "Submission.detail")
@ViewDescriptor(path = "submission-detail-view.xml")
@EditedEntityContainer("submissionDc")
public class SubmissionDetailView extends StandardDetailView<Submission> {
    @Autowired
    private DataManager dataManager;

    @ViewComponent
    private MessageBundle messageBundle;

    @ViewComponent
    private TypedTextField<BigDecimal> scoreField;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        updateScoreRequired();
    }

    @Subscribe(id = "submissionDc", target = Target.DATA_CONTAINER)
    public void onSubmissionDcItemPropertyChange(final InstanceContainer.ItemPropertyChangeEvent<Submission> event) {
        if ("status".equals(event.getProperty())) {
            updateScoreRequired();
        }
    }

    private void updateScoreRequired() {
        boolean graded = getEditedEntity().getStatus() == SubmissionStatus.GRADED;
        scoreField.setRequired(graded);
        scoreField.setRequiredMessage(messageBundle.getMessage("gradedScoreRequired"));
    }

    @Subscribe
    public void onBeforeSave(final BeforeSaveEvent event) {
        Submission submission = getEditedEntity();
        if (submission.getStatus() == SubmissionStatus.GRADED) {
            if (submission.getGradedAt() == null) {
                submission.setGradedAt(LocalDateTime.now());
            }
        } else {
            submission.setGradedAt(null);
        }
    }

    @Subscribe
    public void onValidation(final ValidationEvent event) {
        Submission submission = getEditedEntity();
        BigDecimal score = submission.getScore();
        Assignment assignment = submission.getAssignment();

        if (submission.getStatus() == SubmissionStatus.GRADED && score == null) {
            event.getErrors().add(messageBundle.getMessage("gradedScoreRequired"));
            return;
        }
        if (score == null || assignment == null) {
            return;
        }

        BigDecimal maxScore = dataManager.load(Assignment.class)
                .id(assignment.getId())
                .fetchPlan("_base")
                .one()
                .getMaxScore();

        if (score.compareTo(maxScore) > 0) {
            event.getErrors().add(messageBundle.formatMessage(
                    "scoreExceedsMax", maxScore.stripTrailingZeros().toPlainString()));
        }
    }

    @Subscribe
    public void onInitEntity(final InitEntityEvent<Submission> event) {
        event.getEntity().setSubmittedAt(LocalDateTime.now());
        event.getEntity().setStatus(SubmissionStatus.SUBMITTED);
    }
}
