package ru.nntu.vst.studymanager.view.coursecategory;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.CourseCategory;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "course-categories/:id", layout = MainView.class)
@ViewController(id = "CourseCategory.detail")
@ViewDescriptor(path = "course-category-detail-view.xml")
@EditedEntityContainer("courseCategoryDc")
public class CourseCategoryDetailView extends StandardDetailView<CourseCategory> {
}