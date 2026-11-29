package ru.nntu.vst.studymanager.view.enrollment;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import ru.nntu.vst.studymanager.entity.EnrollmentStatus;
import java.time.LocalDateTime;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.Enrollment;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "enrollments/:id", layout = MainView.class)
@ViewController(id = "Enrollment.detail")
@ViewDescriptor(path = "enrollment-detail-view.xml")
@EditedEntityContainer("enrollmentDc")
public class EnrollmentDetailView extends StandardDetailView<Enrollment> {

    @Subscribe
    public void onInitEntity(final InitEntityEvent<Enrollment> event) {
        event.getEntity().setEnrolledAt(LocalDateTime.now());
        event.getEntity().setStatus(EnrollmentStatus.ACTIVE);
    }
}