package ru.nntu.vst.studymanager.view.assignment;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.select.JmixSelect;
import ru.nntu.vst.studymanager.entity.AnswerType;
import ru.nntu.vst.studymanager.entity.ProgrammingLanguage;
import io.jmix.flowui.view.*;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import ru.nntu.vst.studymanager.entity.Lesson;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.view.main.MainView;

@Route(value = "assignments/:id", layout = MainView.class)
@ViewController(id = "Assignment.detail")
@ViewDescriptor(path = "assignment-detail-view.xml")
@EditedEntityContainer("assignmentDc")
public class AssignmentDetailView extends StandardDetailView<Assignment> {
    @ViewComponent
    private EntityPicker<Lesson> lessonField;

    @ViewComponent
    private JmixSelect<AnswerType> answerTypeField;
    @ViewComponent
    private JmixSelect<ProgrammingLanguage> programmingLanguageField;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            lessonField.setReadOnly(true);
        }
        updateLanguageVisibility();
        answerTypeField.addValueChangeListener(changeEvent -> updateLanguageVisibility());
    }
    private void updateLanguageVisibility() {
        programmingLanguageField.setVisible(answerTypeField.getValue() == AnswerType.CODE);
    }
}
