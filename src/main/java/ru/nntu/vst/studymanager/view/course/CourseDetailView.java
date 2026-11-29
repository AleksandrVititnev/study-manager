package ru.nntu.vst.studymanager.view.course;

import com.vaadin.flow.router.Route;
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
}