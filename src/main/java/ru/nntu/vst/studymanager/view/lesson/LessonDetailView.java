package ru.nntu.vst.studymanager.view.lesson;

import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.EntityStates;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Autowired
    private DataManager dataManager;

    @Autowired
    private EntityStates entityStates;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            moduleField.setReadOnly(true);
            return;
        }
        moduleField.addValueChangeListener(change -> {
            if (change.isFromClient() && change.getValue() != null) {
                assignNextNumber(change.getValue());
            }
        });
        if (entityStates.isNew(getEditedEntity()) && moduleField.getValue() != null) {
            assignNextNumber(moduleField.getValue());
        }
    }

    private void assignNextNumber(CourseModule parent) {
        int max = dataManager.loadValue(
                        "select e.orderNumber from Lesson e where e.module.id = :parentId order by e.orderNumber desc",
                        Integer.class)
                .parameter("parentId", parent.getId())
                .maxResults(1)
                .optional().orElse(0);
        getEditedEntity().setOrderNumber(max + 1);
    }
}