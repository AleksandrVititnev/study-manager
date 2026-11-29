package ru.nntu.vst.studymanager.view.coursereview;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.CourseReview;
import ru.nntu.vst.studymanager.view.main.MainView;

import java.time.LocalDateTime;

@Route(value = "course-reviews/:id", layout = MainView.class)
@ViewController(id = "CourseReview.detail")
@ViewDescriptor(path = "course-review-detail-view.xml")
@EditedEntityContainer("courseReviewDc")
public class CourseReviewDetailView extends StandardDetailView<CourseReview> {
    @Subscribe
    public void onInitEntity(final InitEntityEvent<CourseReview> event) {
        event.getEntity().setCreatedAt(LocalDateTime.now());
    }
}
