package ru.nntu.vst.studymanager.view.coursecategory;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.CourseCategory;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "course-categories", layout = MainView.class)
@ViewController(id = "CourseCategory.list")
@ViewDescriptor(path = "course-category-list-view.xml")
@LookupComponent("courseCategoriesDataGrid")
@DialogMode(width = "64em")
public class CourseCategoryListView extends StandardListView<CourseCategory> {

}