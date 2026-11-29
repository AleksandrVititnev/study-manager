package ru.nntu.vst.studymanager.view.submission;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Submission;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "submissions", layout = MainView.class)
@ViewController(id = "Submission.list")
@ViewDescriptor(path = "submission-list-view.xml")
@LookupComponent("submissionsDataGrid")
@DialogMode(width = "64em")
public class SubmissionListView extends StandardListView<Submission> {
}
