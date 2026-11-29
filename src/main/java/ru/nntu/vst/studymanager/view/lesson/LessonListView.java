package ru.nntu.vst.studymanager.view.lesson;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Lesson;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "lessons", layout = MainView.class)
@ViewController(id = "Lesson.list")
@ViewDescriptor(path = "lesson-list-view.xml")
@LookupComponent("lessonsDataGrid")
@DialogMode(width = "64em")
public class LessonListView extends StandardListView<Lesson> {

}