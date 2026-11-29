package ru.nntu.vst.studymanager.view.progress;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Progress;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "progress", layout = MainView.class)
@ViewController(id = "Progress.list")
@ViewDescriptor(path = "progress-list-view.xml")
@LookupComponent("progressesDataGrid")
@DialogMode(width = "64em")
public class ProgressListView extends StandardListView<Progress> {
}
