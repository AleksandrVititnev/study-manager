package ru.nntu.vst.studymanager.instructor;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.view.instructor.InstructorSubmissionsView;
import ru.nntu.vst.studymanager.service.StudyAccountService;
import ru.nntu.vst.studymanager.service.StudentSubmissionService;
import com.vaadin.flow.component.Component;
import io.jmix.flowui.kit.component.codeeditor.JmixCodeEditor;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorMode;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.TextArea;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

@UiTest(authenticator = StudyUiTestAuthenticator.Instructor.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
class InstructorGradingUiTest {
    @Autowired ViewNavigators navigators;
    @Autowired UnconstrainedDataManager dataManager;
    @Autowired CurrentAuthentication authentication;
    @Autowired SystemAuthenticator authenticator;
    @Autowired StudyAccountService accounts;
    @Autowired StudentSubmissionService submissions;

    private final String username = "ui-grading-" + UUID.randomUUID();
    private CourseCategory category;
    private Course course;
    private Enrollment enrollment;
    private Assignment assignment;
    private Submission submission;

    @Test
    void instructorReturnsAndGradesResubmittedAnswer() {
        createFixture();
        UUID instructorId = ((User) authentication.getUser()).getId();
        navigators.view(UiTestUtils.getCurrentView(), InstructorSubmissionsView.class).navigate();
        InstructorSubmissionsView view = UiTestUtils.getCurrentView();

        Dialog dialog = openReview(view);
        TextArea original = find(dialog, "reviewAnswerField", TextArea.class);
        assertTrue(original.isReadOnly());
        assertEquals("Original answer", original.getValue());

        // A return without feedback must not change the submission.
        footerButton(dialog, "returnSubmissionButton").click();
        assertTrue(dialog.isOpened());
        assertEquals(SubmissionStatus.SUBMITTED, reload().getStatus());

        find(dialog, "reviewFeedbackField", TextArea.class).setValue("Explain your solution");
        footerButton(dialog, "returnSubmissionButton").click();
        assertFalse(dialog.isOpened());
        Submission returned = reload();
        assertEquals(SubmissionStatus.RETURNED, returned.getStatus());
        assertEquals("Explain your solution", returned.getFeedback());
        assertNull(returned.getScore());
        assertNull(returned.getGradedAt());

        // Resubmission is performed by the actual student service under the student's roles.
        assertEquals(StudentSubmissionService.Result.SUBMITTED, authenticator.withUser(username,
                () -> submissions.submit(enrollment.getId(), assignment.getId(), "Revised answer")));
        Submission resubmitted = reload();
        assertEquals(SubmissionStatus.SUBMITTED, resubmitted.getStatus());
        assertEquals("Revised answer", resubmitted.getAnswer(), "Resubmitted answer must be persisted");

        Button refresh = UiTestUtils.getComponent(view, "allCoursesButton");
        refresh.click();
        dialog = openReview(view);
        assertEquals("Revised answer", find(dialog, "reviewAnswerField", TextArea.class).getValue());
        BigDecimalField score = find(dialog, "reviewScoreField", BigDecimalField.class);
        score.setValue(new BigDecimal("11"));
        footerButton(dialog, "gradeSubmissionButton").click();
        assertTrue(dialog.isOpened());
        assertEquals(SubmissionStatus.SUBMITTED, reload().getStatus());

        score.setValue(new BigDecimal("8.50"));
        find(dialog, "reviewFeedbackField", TextArea.class).setValue("Well done");
        footerButton(dialog, "gradeSubmissionButton").click();
        assertFalse(dialog.isOpened());
        Submission graded = reload();
        assertEquals(SubmissionStatus.GRADED, graded.getStatus());
        assertEquals(0, new BigDecimal("8.50").compareTo(graded.getScore()));
        assertEquals("Well done", graded.getFeedback());
        assertNotNull(graded.getGradedAt());
        assertEquals(instructorId, graded.getGradedBy().getId());

        Dialog readOnly = openReview(view);
        assertTrue(find(readOnly, "reviewScoreField", BigDecimalField.class).isReadOnly());
        assertTrue(find(readOnly, "reviewFeedbackField", TextArea.class).isReadOnly());
        assertFalse(footerComponents(readOnly).anyMatch(c -> c.getId().filter("gradeSubmissionButton"::equals).isPresent()));
        readOnly.close();
    }

    @Test
    void instructorReviewsCodeInReadOnlyEditor() {
        createFixture();
        Assignment coding = dataManager.load(Assignment.class).id(assignment.getId()).one();
        coding.setAnswerType(AnswerType.CODE);
        coding.setProgrammingLanguage(ProgrammingLanguage.CPP);
        dataManager.save(coding);
        Submission code = reload();
        String source = "int main() {\n    return 0;\n}\n";
        code.setAnswer(source);
        dataManager.save(code);
        navigators.view(UiTestUtils.getCurrentView(), InstructorSubmissionsView.class).navigate();
        InstructorSubmissionsView view = UiTestUtils.getCurrentView();
        Dialog dialog = openReview(view);
        JmixCodeEditor editor = find(dialog, "reviewAnswerField", JmixCodeEditor.class);
        assertEquals(CodeEditorMode.C_CPP, editor.getMode());
        assertEquals(source, editor.getValue());
        assertTrue(editor.isReadOnly());
        find(dialog, "reviewScoreField", BigDecimalField.class).setValue(BigDecimal.TEN);
        footerButton(dialog, "gradeSubmissionButton").click();
        assertEquals(SubmissionStatus.GRADED, reload().getStatus());
        assertEquals(source, reload().getAnswer());
    }

    private Dialog openReview(InstructorSubmissionsView view) {
        DataGrid<Submission> grid = UiTestUtils.getComponent(view, "submissionsDataGrid");
        Submission row = grid.getItems().getItems().stream()
                .filter(s -> s.getId().equals(submission.getId())).findFirst().orElseThrow();
        assertEquals(reload().getAnswer(), row.getAnswer(), "Submission grid must show the latest answer");
        assertEquals(reload().getStatus(), row.getStatus(), "Submission grid must show the latest status");
        grid.select(row);
        Button review = UiTestUtils.getComponent(view, "reviewButton");
        review.click();
        // Closed native Vaadin dialogs can remain attached in the server-side test UI.
        // Only the currently opened review dialog represents the new user action.
        var opened = descendants(UI.getCurrent()).filter(Dialog.class::isInstance)
                .map(Dialog.class::cast)
                .filter(d -> d.getId().filter("submissionReviewDialog"::equals).isPresent())
                .filter(Dialog::isOpened).toList();
        assertEquals(1, opened.size(), "Exactly one review dialog must be open");
        return opened.getFirst();
    }

    private Submission reload() {
        return dataManager.load(Submission.class).id(submission.getId())
                .fetchPlan(b -> b.addFetchPlan("_base").add("gradedBy", "_instance_name")).one();
    }

    private void createFixture() {
        User instructor = (User) authentication.getUser();
        User student = authenticator.withUser("admin", () -> {
            User user = dataManager.create(User.class);
            user.setUsername(username);
            user.setFirstName("Test student");
            user.setActive(true);
            User saved = dataManager.save(user);
            assertEquals(StudyAccountService.Result.SAVED,
                    accounts.assignProfile(saved.getId(), StudyAccountService.Profile.STUDENT));
            return saved;
        });
        CourseCategory cat = dataManager.create(CourseCategory.class);
        cat.setName(username);
        cat.setDescription("Test grading category");
        category = dataManager.save(cat);
        Course c = dataManager.create(Course.class);
        c.setTitle(username);
        c.setDescription("Test grading course");
        c.setCreatedAt(LocalDateTime.now());
        c.setDifficultyLevel(DifficultyLevel.BEGINNER);
        c.setStatus(CourseStatus.PUBLISHED);
        c.setInstructor(instructor);
        c.setCategory(category);
        course = dataManager.save(c);
        CourseModule module = dataManager.create(CourseModule.class);
        module.setCourse(course);
        module.setTitle("Module");
        module.setOrderNumber(1);
        module = dataManager.save(module);
        Lesson lesson = dataManager.create(Lesson.class);
        lesson.setModule(module);
        lesson.setTitle("Lesson");
        lesson.setOrderNumber(1);
        lesson = dataManager.save(lesson);
        Assignment task = dataManager.create(Assignment.class);
        task.setLesson(lesson);
        task.setTitle("Assignment");
        task.setMaxScore(BigDecimal.TEN);
        assignment = dataManager.save(task);
        Enrollment e = dataManager.create(Enrollment.class);
        e.setStudent(student);
        e.setCourse(course);
        e.setEnrolledAt(LocalDateTime.now());
        e.setStatus(EnrollmentStatus.ACTIVE);
        enrollment = dataManager.save(e);
        Submission sub = dataManager.create(Submission.class);
        sub.setStudent(student);
        sub.setAssignment(assignment);
        sub.setAnswer("Original answer");
        sub.setSubmittedAt(LocalDateTime.now());
        sub.setStatus(SubmissionStatus.SUBMITTED);
        submission = dataManager.save(sub);
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(InstructorGradingUiTest::descendants));
    }

    private static <T extends Component> T find(Component root, String id, Class<T> type) {
        return descendants(root).filter(c -> c.getId().filter(id::equals).isPresent())
                .filter(type::isInstance).map(type::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing component: " + id));
    }

    private static Stream<Component> footerComponents(Dialog dialog) {
        return dialog.getFooter().getElement().getChildren()
                .flatMap(element -> element.getComponent().stream());
    }

    private static Button footerButton(Dialog dialog, String id) {
        return footerComponents(dialog).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getId().filter(id::equals).isPresent()).findFirst()
                .orElseThrow(() -> new AssertionError("Missing footer button: " + id));
    }

    @AfterEach
    void cleanup() {
        if (assignment != null) {
            dataManager.load(Submission.class).query("select s from Submission s where s.assignment.id = :id")
                    .parameter("id", assignment.getId()).list().forEach(s -> dataManager.remove(s));
        }
        if (enrollment != null) dataManager.load(Enrollment.class).id(enrollment.getId()).optional()
                .ifPresent(e -> dataManager.remove(e));
        if (course != null) dataManager.load(Course.class).id(course.getId()).optional()
                .ifPresent(c -> dataManager.remove(c));
        if (category != null) dataManager.load(CourseCategory.class).id(category.getId()).optional()
                .ifPresent(c -> dataManager.remove(c));
        authenticator.begin("admin");
        try {
            StudyUiTestAuthenticator.removeAccount(dataManager, username);
        } finally {
            authenticator.end();
        }
    }
}
