package ru.nntu.vst.studymanager.view.coursereview;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.CourseReview;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "course-reviews", layout = MainView.class)
@ViewController(id = "CourseReview.list")
@ViewDescriptor(path = "course-review-list-view.xml")
@LookupComponent("courseReviewsDataGrid")
@DialogMode(width = "64em")
public class CourseReviewListView extends StandardListView<CourseReview> {
}
