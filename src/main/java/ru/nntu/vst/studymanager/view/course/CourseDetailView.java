package ru.nntu.vst.studymanager.view.course;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.model.CollectionPropertyContainer;
import io.jmix.flowui.component.grid.DataGrid;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import ru.nntu.vst.studymanager.entity.CourseModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import ru.nntu.vst.studymanager.entity.CourseStatus;
import java.time.LocalDateTime;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "courses/:id", layout = MainView.class)
@ViewController(id = "Course.detail")
@ViewDescriptor(path = "course-detail-view.xml")
@EditedEntityContainer("courseDc")
public class CourseDetailView extends StandardDetailView<Course> {
    @Subscribe
    public void onInitEntity(final InitEntityEvent<Course> event) {
        event.getEntity().setCreatedAt(LocalDateTime.now());
        event.getEntity().setStatus(CourseStatus.DRAFT);
    }

    @ViewComponent
    private CollectionPropertyContainer<CourseModule> modulesDc;

    @ViewComponent
    private DataGrid<CourseModule> modulesDataGrid;

    @Install(to = "modulesDataGrid.createAction", subject = "initializer")
    private void initializeChild(CourseModule child) {
        child.setOrderNumber(modulesDc.getItems().stream()
                .mapToInt(CourseModule::getOrderNumber).max().orElse(0) + 1);
    }

    @Subscribe("moveCourseModuleUp")
    public void onMoveUp(final ClickEvent<Button> event) {
        moveChild(-1);
    }

    @Subscribe("moveCourseModuleDown")
    public void onMoveDown(final ClickEvent<Button> event) {
        moveChild(1);
    }

    private void moveChild(int direction) {
        CourseModule selected = modulesDataGrid.getSingleSelectedItem();
        if (selected == null || isReadOnly()) {
            return;
        }
        List<CourseModule> items = new ArrayList<>(modulesDc.getItems());
        items.sort(Comparator.comparingInt(CourseModule::getOrderNumber));
        int index = items.indexOf(selected);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= items.size()) {
            return;
        }
        Collections.swap(items, index, target);
        renumber(items);
        modulesDc.setItems(items);
        modulesDataGrid.select(selected);
    }

    @Subscribe
    public void onBeforeSave(final BeforeSaveEvent event) {
        List<CourseModule> items = new ArrayList<>(modulesDc.getItems());
        items.sort(Comparator.comparingInt(CourseModule::getOrderNumber));
        renumber(items);
    }

    private void renumber(List<CourseModule> items) {
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setOrderNumber(i + 1);
        }
    }
}
