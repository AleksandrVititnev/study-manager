package ru.nntu.vst.studymanager.view.progress;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import ru.nntu.vst.studymanager.entity.Progress;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "progress/:id", layout = MainView.class)
@ViewController(id = "Progress.detail")
@ViewDescriptor(path = "progress-detail-view.xml")
@EditedEntityContainer("progressDc")
public class ProgressDetailView extends StandardDetailView<Progress> {
}
