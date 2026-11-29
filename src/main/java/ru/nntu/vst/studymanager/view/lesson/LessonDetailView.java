package ru.nntu.vst.studymanager.view.lesson;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.Lesson;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "lessons/:id", layout = MainView.class)
@ViewController(id = "Lesson.detail")
@ViewDescriptor(path = "lesson-detail-view.xml")
@EditedEntityContainer("lessonDc")
public class LessonDetailView extends StandardDetailView<Lesson> {
    @ViewComponent
    private EntityPicker<CourseModule> moduleField;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            moduleField.setReadOnly(true);
        }
    }
}