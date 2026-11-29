package ru.nntu.vst.studymanager.view.course;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "courses", layout = MainView.class)
@ViewController(id = "Course.list")
@ViewDescriptor(path = "course-list-view.xml")
@LookupComponent("coursesDataGrid")
@DialogMode(width = "64em")
public class CourseListView extends StandardListView<Course> {

}