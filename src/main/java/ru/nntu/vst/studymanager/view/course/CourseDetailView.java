package ru.nntu.vst.studymanager.view.course;

import com.vaadin.flow.router.Route;
import io.jmix.core.SaveContext;
import io.jmix.core.DataManager;
import io.jmix.flowui.view.Target;
import java.util.Set;
import ru.nntu.vst.studymanager.view.common.CurriculumRemoval;
import ru.nntu.vst.studymanager.service.InstructorContentGuard;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.Notifications;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import ru.nntu.vst.studymanager.security.InstructorRole;
import ru.nntu.vst.studymanager.security.FullAccessRole;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.component.combobox.EntityComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import ru.nntu.vst.studymanager.entity.User;
import io.jmix.flowui.view.MessageBundle;
import io.jmix.flowui.view.ViewControllerUtils;
import org.springframework.beans.factory.annotation.Autowired;
import ru.nntu.vst.studymanager.service.CourseCurriculumService;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.model.CollectionPropertyContainer;
import io.jmix.flowui.component.grid.DataGrid;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import ru.nntu.vst.studymanager.entity.CourseModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.Subscribe;
import ru.nntu.vst.studymanager.entity.CourseStatus;
import java.time.LocalDateTime;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.view.main.MainView;


@Route(value = "courses/:id", layout = MainView.class)
@ViewController(id = "Course.detail")
@ViewDescriptor(path = "course-detail-view.xml")
@EditedEntityContainer("courseDc")
public class CourseDetailView extends StandardDetailView<Course> {
    @Subscribe
    public void onInitEntity(final InitEntityEvent<Course> event) {
        event.getEntity().setCreatedAt(LocalDateTime.now());
        event.getEntity().setStatus(CourseStatus.DRAFT);
        if (isInstructorOnly()) {
            event.getEntity().setInstructor((User) authentication.getUser());
        }
    }

    @Autowired
    private CurrentAuthentication authentication;
    @Autowired private io.jmix.core.EntityStates entityStates;
    @Autowired private DataManager dataManager;

    @ViewComponent
    private EntityComboBox<User> instructorField;

    @ViewComponent
    private DateTimePicker createdAtField;

    private boolean isInstructorOnly() {
        var authorities = authentication.getAuthentication().getAuthorities();
        return authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE))
                && authorities.stream().noneMatch(a -> a.getAuthority().equals("ROLE_" + FullAccessRole.CODE));
    }

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (isInstructorOnly()) {
            instructorField.setReadOnly(true);
            createdAtField.setReadOnly(true);
        }
    }

    @Autowired
    private CourseCurriculumService curriculumService;

    @ViewComponent
    private MessageBundle messageBundle;

    @Subscribe("generateCurriculumButton")
    public void onGenerateCurriculum(final ClickEvent<Button> event) {
        if (isReadOnly()) {
            return;
        }

        Dialog dialog = new Dialog();
        dialog.setId("curriculumGenerationDialog");
        dialog.setHeaderTitle(messageBundle.getMessage("generateCurriculum"));
        IntegerField moduleCount = countField("moduleCount", 3);
        IntegerField lessonCount = countField("lessonCount", 4);
        moduleCount.setId("moduleCountField");
        lessonCount.setId("lessonCountField");
        dialog.add(new VerticalLayout(moduleCount, lessonCount));

        Button cancel = new Button(messageBundle.getMessage("cancelGeneration"),
                click -> dialog.close());
        Button generate = new Button(messageBundle.getMessage("generateAction"), click -> {
            if (!validCount(moduleCount) || !validCount(lessonCount)) {
                moduleCount.setInvalid(!validCount(moduleCount));
                lessonCount.setInvalid(!validCount(lessonCount));
                return;
            }

            int firstNumber = modulesDc.getItems().stream()
                    .mapToInt(CourseModule::getOrderNumber).max().orElse(0) + 1;
            DataContext context = ViewControllerUtils.getViewData(this).getDataContext();
            List<CourseModule> generated = curriculumService.generate(
                    getEditedEntity(), firstNumber, moduleCount.getValue(), lessonCount.getValue(),
                    messageBundle.getMessage("generatedModule"),
                    messageBundle.getMessage("generatedLesson"));
            for (CourseModule module : generated) {
                modulesDc.getMutableItems().add(context.merge(module));
            }
            dialog.close();
        });
        generate.setId("confirmGenerationButton");
        dialog.getFooter().add(cancel, generate);
        dialog.open();
    }

    private IntegerField countField(String messageKey, int initialValue) {
        IntegerField field = new IntegerField(messageBundle.getMessage(messageKey));
        field.setMin(1);
        field.setMax(CourseCurriculumService.MAX_COUNT);
        field.setStepButtonsVisible(true);
        field.setRequiredIndicatorVisible(true);
        field.setErrorMessage(messageBundle.getMessage("invalidCurriculumCount"));
        field.setValue(initialValue);
        return field;
    }

    private boolean validCount(IntegerField field) {
        Integer value = field.getValue();
        return value != null && value >= 1 && value <= CourseCurriculumService.MAX_COUNT;
    }

    @ViewComponent
    private CollectionPropertyContainer<CourseModule> modulesDc;

    @ViewComponent
    private DataGrid<CourseModule> modulesDataGrid;

    @Install(to = "modulesDataGrid.createAction", subject = "initializer")
    private void initializeChild(CourseModule child) {
        child.setOrderNumber(modulesDc.getItems().stream()
                .mapToInt(CourseModule::getOrderNumber).max().orElse(0) + 1);
    }

    @Subscribe("moveCourseModuleUp")
    public void onMoveUp(final ClickEvent<Button> event) {
        moveChild(-1);
    }

    @Subscribe("moveCourseModuleDown")
    public void onMoveDown(final ClickEvent<Button> event) {
        moveChild(1);
    }

    private void moveChild(int direction) {
        CourseModule selected = modulesDataGrid.getSingleSelectedItem();
        if (selected == null || isReadOnly()) {
            return;
        }
        List<CourseModule> items = new ArrayList<>(modulesDc.getItems());
        items.sort(Comparator.comparingInt(CourseModule::getOrderNumber));
        int index = items.indexOf(selected);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= items.size()) {
            return;
        }
        Collections.swap(items, index, target);
        renumber(items);
        modulesDc.setItems(items);
        modulesDataGrid.select(selected);
    }

    @Subscribe
    public void onBeforeSave(final BeforeSaveEvent event) {
        List<CourseModule> items = new ArrayList<>(modulesDc.getItems());
        items.sort(Comparator.comparingInt(CourseModule::getOrderNumber));
        renumber(items);
    }

    private void renumber(List<CourseModule> items) {
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setOrderNumber(i + 1);
        }
    }

    @Autowired private InstructorContentGuard contentGuard;
    @Autowired private Notifications notifications;

    @Subscribe("removeCurriculumItemButton")
    public void onRemoveCurriculumItem(final ClickEvent<Button> event) {
        CourseModule selected = modulesDataGrid.getSingleSelectedItem();
        if (selected == null || isReadOnly()) return;
        var authorities = authentication.getAuthentication().getAuthorities();
        boolean admin = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + FullAccessRole.CODE));
        boolean instructor = authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + InstructorRole.CODE));
        if (!admin && (!instructor || (!entityStates.isNew(selected) && !contentGuard.canDelete(selected)))) {
            notifications.create(messageBundle.getMessage("curriculumDeleteDenied")).show();
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setId("curriculumRemovalDialog");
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
            modulesDc.getMutableItems().remove(selected);
        });
        dialog.open();
    }

    @Install(target = Target.DATA_CONTEXT, subject = "saveDelegate")
    private Set<Object> saveCurriculum(final SaveContext saveContext) {
        return CurriculumRemoval.save(dataManager, entityStates, saveContext);
    }
}
