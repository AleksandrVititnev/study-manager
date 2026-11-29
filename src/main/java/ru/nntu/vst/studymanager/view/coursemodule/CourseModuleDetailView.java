package ru.nntu.vst.studymanager.view.coursemodule;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "course-modules/:id", layout = MainView.class)
@ViewController(id = "CourseModule.detail")
@ViewDescriptor(path = "course-module-detail-view.xml")
@EditedEntityContainer("courseModuleDc")
public class CourseModuleDetailView extends StandardDetailView<CourseModule> {
}