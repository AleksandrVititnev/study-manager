package ru.nntu.vst.studymanager.view.coursemodule;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "course-modules/:id", layout = MainView.class)
@ViewController(id = "CourseModule.detail")
@ViewDescriptor(path = "course-module-detail-view.xml")
@EditedEntityContainer("courseModuleDc")
public class CourseModuleDetailView extends StandardDetailView<CourseModule> {
    @ViewComponent
    private EntityPicker<Course> courseField;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            courseField.setReadOnly(true);
        }
    }
}