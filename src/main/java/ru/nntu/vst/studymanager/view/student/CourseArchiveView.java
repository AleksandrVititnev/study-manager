package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.router.Route;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.entity.Enrollment;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "course-archive", layout = MainView.class)
@ViewController(id = "Student.courseArchive")
@ViewDescriptor(path = "course-archive-view.xml")
public class CourseArchiveView extends StandardView {
    @Autowired
    private CurrentAuthentication authentication;

    @ViewComponent
    private CollectionLoader<Enrollment> enrollmentsDl;

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        User user = (User) authentication.getUser();
        enrollmentsDl.setParameter("studentId", user.getId());
        enrollmentsDl.load();
    }
}
