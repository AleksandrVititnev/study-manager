package ru.nntu.vst.studymanager.view.enrollment;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Enrollment;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "enrollments", layout = MainView.class)
@ViewController(id = "Enrollment.list")
@ViewDescriptor(path = "enrollment-list-view.xml")
@LookupComponent("enrollmentsDataGrid")
@DialogMode(width = "64em")
public class EnrollmentListView extends StandardListView<Enrollment> {

}