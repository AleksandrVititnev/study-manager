package ru.nntu.vst.studymanager.view.coursemodule;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "course-modules", layout = MainView.class)
@ViewController(id = "CourseModule.list")
@ViewDescriptor(path = "course-module-list-view.xml")
@LookupComponent("courseModulesDataGrid")
@DialogMode(width = "64em")
public class CourseModuleListView extends StandardListView<CourseModule> {

}