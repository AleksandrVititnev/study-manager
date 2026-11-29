package ru.nntu.vst.studymanager.view.assignment;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "assignments", layout = MainView.class)
@ViewController(id = "Assignment.list")
@ViewDescriptor(path = "assignment-list-view.xml")
@LookupComponent("assignmentsDataGrid")
@DialogMode(width = "64em")
public class AssignmentListView extends StandardListView<Assignment> {
}
