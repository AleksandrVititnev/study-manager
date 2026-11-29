package ru.nntu.vst.studymanager.view.lesson;

import com.vaadin.flow.router.Route;
import io.jmix.core.SaveContext;
import io.jmix.flowui.view.Target;
import io.jmix.flowui.view.Install;
import java.util.Set;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.CollectionPropertyContainer;
import io.jmix.flowui.view.MessageBundle;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.view.common.CurriculumRemoval;
import ru.nntu.vst.studymanager.service.InstructorContentGuard;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.Notifications;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import ru.nntu.vst.studymanager.security.InstructorRole;
import ru.nntu.vst.studymanager.security.FullAccessRole;
import io.jmix.core.DataManager;
import io.jmix.core.EntityStates;
import org.springframework.beans.factory.annotation.Autowired;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.Lesson;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "lessons/:id", layout = MainView.class)
@ViewController(id = "Lesson.detail")
@ViewDescriptor(path = "lesson-detail-view.xml")
@EditedEntityContainer("lessonDc")
public class LessonDetailView extends StandardDetailView<Lesson> {
    @Autowired private CurrentAuthentication authentication;
    @ViewComponent private DataGrid<Assignment> assignmentsDataGrid;
    @ViewComponent private CollectionPropertyContainer<Assignment> assignmentsDc;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent
    private EntityPicker<CourseModule> moduleField;

    @Autowired
    private DataManager dataManager;

    @Autowired
    private EntityStates entityStates;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (ViewControllerUtils.getViewData(this).getDataContext().getParent() != null) {
            moduleField.setReadOnly(true);
            return;
        }
        moduleField.addValueChangeListener(change -> {
            if (change.isFromClient() && change.getValue() != null) {
                assignNextNumber(change.getValue());
            }
        });
        if (entityStates.isNew(getEditedEntity()) && moduleField.getValue() != null) {
            assignNextNumber(moduleField.getValue());
        }
    }

    private void assignNextNumber(CourseModule parent) {
        int max = dataManager.loadValue(
                        "select e.orderNumber from Lesson e where e.module.id = :parentId order by e.orderNumber desc",
                        Integer.class)
                .parameter("parentId", parent.getId())
                .maxResults(1)
                .optional().orElse(0);
        getEditedEntity().setOrderNumber(max + 1);
    }

    @Autowired private InstructorContentGuard contentGuard;
    @Autowired private Notifications notifications;

    @Subscribe("removeCurriculumItemButton")
    public void onRemoveCurriculumItem(final ClickEvent<Button> event) {
        Assignment selected = assignmentsDataGrid.getSingleSelectedItem();
        if (selected == null || isReadOnly()) return;
        var authorities = authentication.getAuthentication().getAuthorities();
        boolean admin = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + FullAccessRole.CODE));
        boolean instructor = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE));
        if (!admin && (!instructor || (!entityStates.isNew(selected) && !contentGuard.canDelete(selected)))) {
            notifications.create(messageBundle.getMessage("curriculumDeleteDenied")).show();
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(messageBundle.getMessage("curriculumDeleteTitle"));
        dialog.setText(messageBundle.getMessage("curriculumDeleteConfirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(messageBundle.getMessage("curriculumDeleteCancel"));
        dialog.setConfirmText(messageBundle.getMessage("curriculumDeleteAction"));
        dialog.addConfirmListener(e -> {
            if (!admin && !entityStates.isNew(selected) && !contentGuard.canDelete(selected)) {
                notifications.create(messageBundle.getMessage("curriculumDeleteDenied")).show();
                return;
            }
            CurriculumRemoval.remove(ViewControllerUtils.getViewData(this).getDataContext(), selected);
            assignmentsDc.getMutableItems().remove(selected);
        });
        dialog.open();
    }

    @Install(target = Target.DATA_CONTEXT, subject = "saveDelegate")
    private Set<Object> saveCurriculum(final SaveContext saveContext) {
        return CurriculumRemoval.save(dataManager, entityStates, saveContext);
    }
}
