package ru.nntu.vst.studymanager.view.coursemodule;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.model.CollectionPropertyContainer;
import io.jmix.flowui.component.grid.DataGrid;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import ru.nntu.vst.studymanager.entity.Lesson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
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

    @Autowired
    private DataManager dataManager;

    @Autowired
    private EntityStates entityStates;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            courseField.setReadOnly(true);
            return;
        }
        courseField.addValueChangeListener(change -> {
            if (change.isFromClient() && change.getValue() != null) {
                assignNextNumber(change.getValue());
            }
        });
        if (entityStates.isNew(getEditedEntity()) && courseField.getValue() != null) {
            assignNextNumber(courseField.getValue());
        }
    }

    private void assignNextNumber(Course parent) {
        int max = dataManager.loadValue(
                        "select e.orderNumber from CourseModule e where e.course.id = :parentId order by e.orderNumber desc",
                        Integer.class)
                .parameter("parentId", parent.getId())
                .maxResults(1)
                .optional().orElse(0);
        getEditedEntity().setOrderNumber(max + 1);
    }

    @ViewComponent
    private CollectionPropertyContainer<Lesson> lessonsDc;

    @ViewComponent
    private DataGrid<Lesson> lessonsDataGrid;

    @Install(to = "lessonsDataGrid.createAction", subject = "initializer")
    private void initializeChild(Lesson child) {
        child.setOrderNumber(lessonsDc.getItems().stream()
                .mapToInt(Lesson::getOrderNumber).max().orElse(0) + 1);
    }

    @Subscribe("moveLessonUp")
    public void onMoveUp(final ClickEvent<Button> event) {
        moveChild(-1);
    }

    @Subscribe("moveLessonDown")
    public void onMoveDown(final ClickEvent<Button> event) {
        moveChild(1);
    }

    private void moveChild(int direction) {
        Lesson selected = lessonsDataGrid.getSingleSelectedItem();
        if (selected == null || isReadOnly()) {
            return;
        }
        List<Lesson> items = new ArrayList<>(lessonsDc.getItems());
        items.sort(Comparator.comparingInt(Lesson::getOrderNumber));
        int index = items.indexOf(selected);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= items.size()) {
            return;
        }
        Collections.swap(items, index, target);
        renumber(items);
        lessonsDc.setItems(items);
        lessonsDataGrid.select(selected);
    }

    @Subscribe
    public void onBeforeSave(final BeforeSaveEvent event) {
        List<Lesson> items = new ArrayList<>(lessonsDc.getItems());
        items.sort(Comparator.comparingInt(Lesson::getOrderNumber));
        renumber(items);
    }

    private void renumber(List<Lesson> items) {
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setOrderNumber(i + 1);
        }
    }
}
