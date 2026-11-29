package ru.nntu.vst.studymanager.student;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.view.student.*;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.textfield.TextArea;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.ViewControllerUtils;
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

@UiTest(authenticator = StudyUiTestAuthenticator.Student.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
class StudentLearningUiTest {
    @Autowired ViewNavigators navigators;
    @Autowired UnconstrainedDataManager dataManager;
    @Autowired CurrentAuthentication authentication;

    private final String title = "UI learning " + UUID.randomUUID();
    private CourseCategory category;
    private Course course;
    private Lesson lesson;
    private Assignment assignment;

    @Test
    void studentEnrollsCompletesLessonAndSubmitsAnswer() {
        createPublishedCourse();
        UUID studentId = ((User) authentication.getUser()).getId();

        navigators.view(UiTestUtils.getCurrentView(), CourseCatalogView.class).navigate();
        CourseCatalogView catalog = UiTestUtils.getCurrentView();
        // Remove the page limit so unrelated test data cannot hide the fixture.
        CollectionLoader<Course> loader = ViewControllerUtils.getViewData(catalog).getLoader("coursesDl");
        loader.setFirstResult(0);
        loader.setMaxResults(Integer.MAX_VALUE);
        loader.load();
        DataGrid<Course> courses = UiTestUtils.getComponent(catalog, "coursesDataGrid");
        courses.select(courses.getItems().getItems().stream()
                .filter(c -> c.getId().equals(course.getId())).findFirst().orElseThrow());
        Button enroll = UiTestUtils.getComponent(catalog, "enrollButton");
        enroll.click();

        Enrollment enrollment = dataManager.load(Enrollment.class)
                .query("select e from Enrollment e where e.student.id = :student and e.course.id = :course")
                .parameter("student", studentId).parameter("course", course.getId()).one();
        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
        assertFalse(courses.getItems().getItems().stream().anyMatch(c -> c.getId().equals(course.getId())));

        navigators.view(catalog, MyCoursesView.class).navigate();
        MyCoursesView myCourses = UiTestUtils.getCurrentView();
        DataGrid<Enrollment> enrollments = UiTestUtils.getComponent(myCourses, "enrollmentsDataGrid");
        enrollments.select(enrollments.getItems().getItems().stream()
                .filter(e -> e.getId().equals(enrollment.getId())).findFirst().orElseThrow());
        Button open = UiTestUtils.getComponent(myCourses, "openCourseButton");
        open.click();
        StudentCourseView learning = UiTestUtils.getCurrentView();
        assertInstanceOf(StudentCourseView.class, learning);
        ProgressBar progressBar = UiTestUtils.getComponent(learning, "progressBar");
        assertEquals(0.0, progressBar.getValue(), 0.001);

        find(learning, "lesson-" + lesson.getId(), Button.class).click();
        Button complete = UiTestUtils.getComponent(learning, "completeButton");
        assertTrue(complete.isEnabled());
        complete.click();
        Progress progress = dataManager.load(Progress.class)
                .query("select p from Progress p where p.student.id = :student and p.lesson.id = :lesson")
                .parameter("student", studentId).parameter("lesson", lesson.getId()).one();
        assertTrue(Boolean.TRUE.equals(progress.getCompleted()));
        assertNotNull(progress.getCompletedAt());
        assertEquals(1.0, progressBar.getValue(), 0.001);
        assertFalse(complete.isEnabled());

        find(learning, "assignment-" + assignment.getId(), Button.class).click();
        TextArea answer = find(learning, "assignmentAnswerField", TextArea.class);
        assertFalse(answer.isReadOnly());
        answer.setValue("  My test answer  ");
        find(learning, "submitAnswerButton", Button.class).click();

        Submission submission = dataManager.load(Submission.class)
                .query("select s from Submission s where s.student.id = :student and s.assignment.id = :assignment")
                .parameter("student", studentId).parameter("assignment", assignment.getId()).one();
        assertEquals("My test answer", submission.getAnswer());
        assertEquals(SubmissionStatus.SUBMITTED, submission.getStatus());
        assertNotNull(submission.getSubmittedAt());
        assertNull(submission.getScore());
        assertTrue(find(learning, "assignmentAnswerField", TextArea.class).isReadOnly());
        assertFalse(descendants(learning).anyMatch(c -> c.getId().filter("submitAnswerButton"::equals).isPresent()));
        assertEquals(EnrollmentStatus.ACTIVE,
                dataManager.load(Enrollment.class).id(enrollment.getId()).one().getStatus());
    }

    private void createPublishedCourse() {
        User instructor = dataManager.load(User.class)
                .query("select u from User u where u.username = 'admin'").one();
        CourseCategory fixture = dataManager.create(CourseCategory.class);
        fixture.setName(title);
        fixture.setDescription("UI learning category");
        category = dataManager.save(fixture);
        Course draft = dataManager.create(Course.class);
        draft.setTitle(title);
        draft.setDescription("Test course");
        draft.setCreatedAt(LocalDateTime.now());
        draft.setDifficultyLevel(DifficultyLevel.BEGINNER);
        draft.setStatus(CourseStatus.PUBLISHED);
        draft.setInstructor(instructor);
        draft.setCategory(category);
        course = dataManager.save(draft);

        CourseModule module = dataManager.create(CourseModule.class);
        module.setCourse(course);
        module.setTitle("Module");
        module.setOrderNumber(1);
        module = dataManager.save(module);
        Lesson item = dataManager.create(Lesson.class);
        item.setModule(module);
        item.setTitle("Lesson");
        item.setOrderNumber(1);
        lesson = dataManager.save(item);
        Assignment task = dataManager.create(Assignment.class);
        task.setLesson(lesson);
        task.setTitle("Assignment");
        task.setMaxScore(BigDecimal.TEN);
        assignment = dataManager.save(task);
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(StudentLearningUiTest::descendants));
    }

    private static <T extends Component> T find(Component root, String id, Class<T> type) {
        return descendants(root).filter(c -> c.getId().filter(id::equals).isPresent())
                .filter(type::isInstance).map(type::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing component: " + id));
    }

    @AfterEach
    void cleanup() {
        // Remove history explicitly before deleting the fixture course.
        if (assignment != null) {
            dataManager.load(Submission.class).query("select s from Submission s where s.assignment.id = :id")
                    .parameter("id", assignment.getId()).list().forEach(s -> dataManager.remove(s));
        }
        if (lesson != null) {
            dataManager.load(Progress.class).query("select p from Progress p where p.lesson.id = :id")
                    .parameter("id", lesson.getId()).list().forEach(p -> dataManager.remove(p));
        }
        if (course != null) {
            dataManager.load(Enrollment.class).query("select e from Enrollment e where e.course.id = :id")
                    .parameter("id", course.getId()).list().forEach(e -> dataManager.remove(e));
            dataManager.load(Course.class).id(course.getId()).optional().ifPresent(c -> dataManager.remove(c));
        }
        if (category != null) {
            dataManager.load(CourseCategory.class).id(category.getId()).optional()
                    .ifPresent(c -> dataManager.remove(c));
        }
    }
}
