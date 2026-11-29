package ru.nntu.vst.studymanager.view.submission;

import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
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

    @Subscribe
    public void onValidation(final ValidationEvent event) {
        Submission submission = getEditedEntity();
        BigDecimal score = submission.getScore();
        Assignment assignment = submission.getAssigment();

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
