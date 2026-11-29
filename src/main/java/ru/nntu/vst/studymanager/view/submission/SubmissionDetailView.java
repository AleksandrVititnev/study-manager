package ru.nntu.vst.studymanager.view.submission;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Submission;
import ru.nntu.vst.studymanager.entity.SubmissionStatus;
import ru.nntu.vst.studymanager.view.main.MainView;

import java.time.LocalDateTime;

@Route(value = "submissions/:id", layout = MainView.class)
@ViewController(id = "Submission.detail")
@ViewDescriptor(path = "submission-detail-view.xml")
@EditedEntityContainer("submissionDc")
public class SubmissionDetailView extends StandardDetailView<Submission> {
    @Subscribe
    public void onInitEntity(final InitEntityEvent<Submission> event) {
        event.getEntity().setSubmittedAt(LocalDateTime.now());
        event.getEntity().setStatus(SubmissionStatus.SUBMITTED);
    }
}
