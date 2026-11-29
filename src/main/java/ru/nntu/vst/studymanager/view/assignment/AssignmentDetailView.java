package ru.nntu.vst.studymanager.view.assignment;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "assignments/:id", layout = MainView.class)
@ViewController(id = "Assignment.detail")
@ViewDescriptor(path = "assignment-detail-view.xml")
@EditedEntityContainer("assignmentDc")
public class AssignmentDetailView extends StandardDetailView<Assignment> {
}
