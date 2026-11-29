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
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.ComponentUtil;
import io.jmix.core.security.CurrentAuthentication;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
    @Autowired CurrentAuthentication authentication;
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


    @Test
    void instructorRemovesPersistedModuleWithLessonsAndAssignments() {
        Course course = createCourse(CourseStatus.DRAFT);
        CourseModule removed = createModule(course, 1);
        CourseModule retained = createModule(course, 2);
        Lesson removedLesson = createLesson(removed);
        Lesson retainedLesson = createLesson(retained);
        Assignment removedAssignment = createAssignment(removedLesson);
        Assignment retainedAssignment = createAssignment(retainedLesson);

        CourseDetailView detail = openExistingCourse(course.getId());
        DataGrid<CourseModule> grid = UiTestUtils.getComponent(detail, "modulesDataGrid");
        grid.select(grid.getItems().getItems().stream()
                .filter(m -> m.getId().equals(removed.getId())).findFirst().orElseThrow());
        Button remove = UiTestUtils.getComponent(detail, "removeCurriculumItemButton");
        remove.click();
        ConfirmDialog confirm = find(UI.getCurrent(), "curriculumRemovalDialog", ConfirmDialog.class);
        // Dispatch the same server-side event as Vaadin's confirm action.
        ComponentUtil.fireEvent(confirm, new ConfirmDialog.ConfirmEvent(confirm, true));
        assertEquals(1, grid.getItems().getItems().size());
        assertTrue(dataManager.load(CourseModule.class).id(removed.getId()).optional().isPresent(),
                "Removal must not be persisted until the course is saved");
        Button save = UiTestUtils.getComponent(detail, "saveAndCloseButton");
        save.click();

        assertTrue(dataManager.load(CourseModule.class).id(removed.getId()).optional().isEmpty());
        assertTrue(dataManager.load(Lesson.class).id(removedLesson.getId()).optional().isEmpty());
        assertTrue(dataManager.load(Assignment.class).id(removedAssignment.getId()).optional().isEmpty());
        assertEquals(1, dataManager.load(CourseModule.class).id(retained.getId()).one().getOrderNumber());
        assertTrue(dataManager.load(Lesson.class).id(retainedLesson.getId()).optional().isPresent());
        assertTrue(dataManager.load(Assignment.class).id(retainedAssignment.getId()).optional().isPresent());
    }

    @Test
    void instructorCannotRemoveModuleFromPublishedCourse() {
        Course course = createCourse(CourseStatus.PUBLISHED);
        CourseModule module = createModule(course, 1);
        Lesson lesson = createLesson(module);
        Assignment assignment = createAssignment(lesson);
        CourseDetailView detail = openExistingCourse(course.getId());
        DataGrid<CourseModule> grid = UiTestUtils.getComponent(detail, "modulesDataGrid");
        grid.select(grid.getItems().getItems().stream()
                .filter(m -> m.getId().equals(module.getId())).findFirst().orElseThrow());
        Button remove = UiTestUtils.getComponent(detail, "removeCurriculumItemButton");
        remove.click();
        assertFalse(descendants(UI.getCurrent()).filter(ConfirmDialog.class::isInstance)
                .map(ConfirmDialog.class::cast).anyMatch(d -> d.getId().filter("curriculumRemovalDialog"::equals).isPresent()
                        && d.isOpened()));
        assertEquals(1, grid.getItems().getItems().size());
        Button save = UiTestUtils.getComponent(detail, "saveAndCloseButton");
        save.click();
        assertTrue(dataManager.load(CourseModule.class).id(module.getId()).optional().isPresent());
        assertTrue(dataManager.load(Lesson.class).id(lesson.getId()).optional().isPresent());
        assertTrue(dataManager.load(Assignment.class).id(assignment.getId()).optional().isPresent());
    }

    private Course createCourse(CourseStatus status) {
        CourseCategory fixture = dataManager.create(CourseCategory.class);
        fixture.setName(title);
        fixture.setDescription("Test curriculum category");
        category = dataManager.save(fixture);
        Course course = dataManager.create(Course.class);
        course.setTitle(title);
        course.setDescription("Test description");
        course.setCreatedAt(LocalDateTime.now());
        course.setDifficultyLevel(DifficultyLevel.BEGINNER);
        course.setStatus(status);
        course.setInstructor((User) authentication.getUser());
        course.setCategory(category);
        return dataManager.save(course);
    }

    private CourseModule createModule(Course course, int order) {
        CourseModule module = dataManager.create(CourseModule.class);
        module.setCourse(course);
        module.setTitle("Module " + order);
        module.setOrderNumber(order);
        return dataManager.save(module);
    }

    private Lesson createLesson(CourseModule module) {
        Lesson lesson = dataManager.create(Lesson.class);
        lesson.setModule(module);
        lesson.setTitle("Lesson");
        lesson.setOrderNumber(1);
        return dataManager.save(lesson);
    }

    private Assignment createAssignment(Lesson lesson) {
        Assignment assignment = dataManager.create(Assignment.class);
        assignment.setLesson(lesson);
        assignment.setTitle("Assignment");
        assignment.setMaxScore(BigDecimal.TEN);
        return dataManager.save(assignment);
    }

    private CourseDetailView openExistingCourse(UUID id) {
        navigators.view(UiTestUtils.getCurrentView(), InstructorCoursesView.class).navigate();
        InstructorCoursesView list = UiTestUtils.getCurrentView();
        DataGrid<Course> courses = UiTestUtils.getComponent(list, "coursesDataGrid");
        courses.select(courses.getItems().getItems().stream()
                .filter(c -> c.getId().equals(id)).findFirst().orElseThrow());
        Button edit = UiTestUtils.getComponent(list, "editCourseButton");
        edit.click();
        return dialogWindows.getOpenedDialogWindows().getDialogs().stream()
                .filter(CourseDetailView.class::isInstance).map(CourseDetailView.class::cast)
                .reduce((a, b) -> b).orElseThrow();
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
