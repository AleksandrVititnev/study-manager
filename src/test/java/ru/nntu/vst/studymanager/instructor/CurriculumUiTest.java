package ru.nntu.vst.studymanager.instructor;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.view.course.CourseDetailView;
import ru.nntu.vst.studymanager.view.instructor.InstructorCoursesView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.select.Select;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.util.UUID;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

@UiTest(authenticator = StudyUiTestAuthenticator.Instructor.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
class CurriculumUiTest {
    @Autowired ViewNavigators navigators;
    @Autowired DialogWindows dialogWindows;
    @Autowired UnconstrainedDataManager dataManager;
    private final String title = "UI curriculum " + UUID.randomUUID();
    private CourseCategory category;

    @Test
    void instructorGeneratesReordersAndSavesCurriculum() {
        CourseCategory fixture = dataManager.create(CourseCategory.class);
        fixture.setName(title);
        fixture.setDescription("Test curriculum category");
        category = dataManager.save(fixture);
        navigators.view(UiTestUtils.getCurrentView(), InstructorCoursesView.class).navigate();
        InstructorCoursesView list = UiTestUtils.getCurrentView();
        Button create = UiTestUtils.getComponent(list, "createCourseButton");
        create.click();
        CourseDetailView detail = dialogWindows.getOpenedDialogWindows().getDialogs().stream()
                .filter(CourseDetailView.class::isInstance).map(CourseDetailView.class::cast)
                .reduce((a, b) -> b).orElseThrow();
        TextField titleField = UiTestUtils.getComponent(detail, "titleField");
        TextArea description = UiTestUtils.getComponent(detail, "descriptionField");
        Select<DifficultyLevel> difficulty = UiTestUtils.getComponent(detail, "difficultyLevelField");
        EntityPicker<CourseCategory> categoryField = UiTestUtils.getComponent(detail, "categoryField");
        titleField.setValue(title);
        description.setValue("Test description");
        difficulty.setValue(DifficultyLevel.BEGINNER);
        categoryField.setValue(category);
        assertEquals(CourseStatus.DRAFT, detail.getEditedEntity().getStatus());

        Button generation = UiTestUtils.getComponent(detail, "generateCurriculumButton");
        generation.click();
        Dialog dialog = find(UI.getCurrent(), "curriculumGenerationDialog", Dialog.class);
        IntegerField modules = find(dialog, "moduleCountField", IntegerField.class);
        IntegerField lessons = find(dialog, "lessonCountField", IntegerField.class);
        modules.setValue(2);
        lessons.setValue(3);
        // Vaadin places footer actions in a separate slot, not in the content tree.
        Button confirm = dialog.getFooter().getElement().getChildren()
                .flatMap(element -> element.getComponent().stream())
                .filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getId().filter("confirmGenerationButton"::equals).isPresent())
                .findFirst().orElseThrow(() -> new AssertionError("Missing curriculum generation footer button"));
        confirm.click();

        DataGrid<CourseModule> grid = UiTestUtils.getComponent(detail, "modulesDataGrid");
        List<CourseModule> generated = grid.getItems().getItems().stream().toList();
        assertEquals(2, generated.size());
        assertTrue(generated.stream().allMatch(m -> m.getLessons().size() == 3));
        CourseModule second = generated.stream().filter(m -> m.getOrderNumber() == 2)
                .findFirst().orElseThrow();
        grid.select(second);
        Button moveUp = UiTestUtils.getComponent(detail, "moveCourseModuleUp");
        moveUp.click();
        assertEquals(1, second.getOrderNumber());
        Button save = UiTestUtils.getComponent(detail, "saveAndCloseButton");
        save.click();

        Course saved = dataManager.load(Course.class)
                .query("select c from Course c where c.title = :title").parameter("title", title).one();
        var persisted = dataManager.load(CourseModule.class)
                .query("select m from CourseModule m where m.course.id = :id order by m.orderNumber")
                .parameter("id", saved.getId()).list();
        assertEquals(2, persisted.size());
        assertEquals(second.getId(), persisted.get(0).getId());
        assertEquals(List.of(1, 2), persisted.stream().map(CourseModule::getOrderNumber).toList());
        assertEquals(6L, dataManager.loadValue("select count(l) from Lesson l where l.module.course.id = :id", Long.class)
                .parameter("id", saved.getId()).one().longValue());
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(CurriculumUiTest::descendants));
    }

    private static <T extends Component> T find(Component root, String id, Class<T> type) {
        return descendants(root).filter(c -> c.getId().filter(id::equals).isPresent())
                .filter(type::isInstance).map(type::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing component: " + id + " (" + type.getSimpleName() + ")"));
    }

    @AfterEach
    void cleanup() {
        dataManager.load(Course.class).query("select c from Course c where c.title = :title")
                .parameter("title", title).list().forEach(c -> dataManager.remove(c));
        if (category != null) {
            dataManager.load(CourseCategory.class).id(category.getId()).optional()
                    .ifPresent(savedCategory -> dataManager.remove(savedCategory));
        }
    }
}
