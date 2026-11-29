package ru.nntu.vst.studymanager.student;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.entity.*;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.view.student.*;
import com.vaadin.flow.component.Component;
import io.jmix.flowui.kit.component.codeeditor.JmixCodeEditor;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorMode;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.select.Select;
import ru.nntu.vst.studymanager.service.StudentReviewService;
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
    @Autowired StudentReviewService reviewService;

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


    @Test
    void studentFinishesGradedCourseAndUpdatesReview() {
        createPublishedCourse();
        User student = (User) authentication.getUser();
        Enrollment enrollment = dataManager.create(Enrollment.class);
        enrollment.setStudent(student);
        enrollment.setCourse(course);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(LocalDateTime.now());
        enrollment = dataManager.save(enrollment);

        Progress progress = dataManager.create(Progress.class);
        progress.setStudent(student);
        progress.setLesson(lesson);
        progress.setCompleted(true);
        progress.setCompletedAt(LocalDateTime.now());
        dataManager.save(progress);

        Submission submission = dataManager.create(Submission.class);
        submission.setStudent(student);
        submission.setAssignment(assignment);
        submission.setAnswer("Test answer");
        submission.setStatus(SubmissionStatus.SUBMITTED);
        submission.setSubmittedAt(LocalDateTime.now());
        submission = dataManager.save(submission);

        navigators.view(UiTestUtils.getCurrentView(), MyCoursesView.class).navigate();
        MyCoursesView myCourses = UiTestUtils.getCurrentView();
        selectEnrollment(myCourses, enrollment.getId());
        Button open = UiTestUtils.getComponent(myCourses, "openCourseButton");
        open.click();
        StudentCourseView learning = UiTestUtils.getCurrentView();
        ProgressBar bar = UiTestUtils.getComponent(learning, "progressBar");
        assertEquals(1.0, bar.getValue(), 0.001);

        confirmFinish(learning);
        assertInstanceOf(StudentCourseView.class, UiTestUtils.getCurrentView());
        assertEquals(EnrollmentStatus.ACTIVE,
                dataManager.load(Enrollment.class).id(enrollment.getId()).one().getStatus());

        // Prepare a graded answer as a fixture; grading itself is tested separately.
        submission = dataManager.load(Submission.class).id(submission.getId()).one();
        submission.setStatus(SubmissionStatus.GRADED);
        submission.setScore(new BigDecimal("8.50"));
        submission.setGradedAt(LocalDateTime.now());
        submission.setGradedBy(dataManager.load(User.class)
                .query("select u from User u where u.username = 'admin'").one());
        dataManager.save(submission);

        Button refresh = UiTestUtils.getComponent(learning, "refreshCourseButton");
        refresh.click();
        confirmFinish(learning);
        CourseArchiveView archive = UiTestUtils.getCurrentView();
        assertInstanceOf(CourseArchiveView.class, archive);
        Enrollment completed = dataManager.load(Enrollment.class).id(enrollment.getId()).one();
        assertEquals(EnrollmentStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletedAt());

        selectEnrollment(archive, enrollment.getId());
        Dialog review = openReview(archive);
        Select<Integer> rating = findRating(review);
        Button save = reviewSaveButton(review);
        save.click();
        assertTrue(review.isOpened());
        assertTrue(rating.isInvalid());
        assertTrue(loadReviews().isEmpty());

        rating.setValue(5);
        find(review, "courseReviewCommentField", TextArea.class).setValue("  Great course  ");
        save.click();
        assertFalse(review.isOpened());
        CourseReview first = loadReviews().getFirst();
        assertEquals(5, first.getRating());
        assertEquals("Great course", first.getReviewText());
        assertNotNull(first.getCreatedAt());
        assertRating("5.00");

        review = openReview(archive);
        rating = findRating(review);
        assertEquals(5, rating.getValue());
        TextArea comment = find(review, "courseReviewCommentField", TextArea.class);
        assertEquals("Great course", comment.getValue());
        rating.setValue(4);
        comment.setValue("Updated review");
        reviewSaveButton(review).click();
        assertFalse(review.isOpened());
        var updated = loadReviews();
        assertEquals(1, updated.size());
        assertEquals(first.getId(), updated.getFirst().getId());
        assertEquals(first.getCreatedAt(), updated.getFirst().getCreatedAt());
        assertEquals(4, updated.getFirst().getRating());
        assertEquals("Updated review", updated.getFirst().getReviewText());
        assertRating("4.00");

        Button archiveOpen = UiTestUtils.getComponent(archive, "openCourseButton");
        archiveOpen.click();
        StudentCourseView archived = UiTestUtils.getCurrentView();
        Button finish = UiTestUtils.getComponent(archived, "finishCourseButton");
        assertFalse(finish.isVisible());
        find(archived, "assignment-" + assignment.getId(), Button.class).click();
        assertTrue(find(archived, "assignmentAnswerField", TextArea.class).isReadOnly());
        assertFalse(descendants(archived).anyMatch(c -> c.getId().filter("submitAnswerButton"::equals).isPresent()));

        navigators.view(archived, MyCoursesView.class).navigate();
        MyCoursesView active = UiTestUtils.getCurrentView();
        DataGrid<Enrollment> grid = UiTestUtils.getComponent(active, "enrollmentsDataGrid");
        assertFalse(grid.getItems().getItems().stream().anyMatch(e -> e.getId().equals(completed.getId())));
    }

    private void selectEnrollment(io.jmix.flowui.view.View<?> view, UUID id) {
        DataGrid<Enrollment> grid = UiTestUtils.getComponent(view, "enrollmentsDataGrid");
        grid.select(grid.getItems().getItems().stream()
                .filter(e -> e.getId().equals(id)).findFirst().orElseThrow());
    }

    private void confirmFinish(StudentCourseView view) {
        Button finish = UiTestUtils.getComponent(view, "finishCourseButton");
        finish.click();
        ConfirmDialog dialog = descendants(UI.getCurrent()).filter(ConfirmDialog.class::isInstance)
                .map(ConfirmDialog.class::cast).filter(ConfirmDialog::isOpened)
                .filter(d -> d.getId().filter("finishCourseDialog"::equals).isPresent())
                .findFirst().orElseThrow(() -> new AssertionError("Missing finish dialog"));
        ComponentUtil.fireEvent(dialog, new ConfirmDialog.ConfirmEvent(dialog, true));
        dialog.close();
    }

    private Dialog openReview(CourseArchiveView archive) {
        Button review = UiTestUtils.getComponent(archive, "reviewCourseButton");
        review.click();
        return descendants(UI.getCurrent()).filter(Dialog.class::isInstance)
                .map(Dialog.class::cast).filter(Dialog::isOpened)
                .filter(d -> d.getId().filter("courseReviewDialog"::equals).isPresent())
                .findFirst().orElseThrow(() -> new AssertionError("Missing course review dialog"));
    }

    @SuppressWarnings("unchecked")
    private Select<Integer> findRating(Dialog dialog) {
        return find(dialog, "courseRatingField", Select.class);
    }

    private Button reviewSaveButton(Dialog dialog) {
        return dialog.getFooter().getElement().getChildren()
                .flatMap(element -> element.getComponent().stream())
                .filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getId().filter("saveCourseReviewButton"::equals).isPresent())
                .findFirst().orElseThrow(() -> new AssertionError("Missing review save button"));
    }

    private java.util.List<CourseReview> loadReviews() {
        return dataManager.load(CourseReview.class)
                .query("select r from CourseReview r where r.course.id = :id")
                .parameter("id", course.getId()).list();
    }

    private void assertRating(String expected) {
        var rating = reviewService.publishedRatings().get(course.getId());
        assertNotNull(rating);
        assertEquals(1L, rating.count());
        assertEquals(0, new BigDecimal(expected).compareTo(rating.average()));
    }

    @Test
    void codeAnswerPreservesIndentationAndBecomesReadOnly() {
        createPublishedCourse();
        Assignment coding = dataManager.load(Assignment.class).id(assignment.getId()).one();
        coding.setAnswerType(AnswerType.CODE);
        coding.setProgrammingLanguage(ProgrammingLanguage.PYTHON);
        dataManager.save(coding);
        Enrollment enrollment = dataManager.create(Enrollment.class);
        enrollment.setStudent((User) authentication.getUser());
        enrollment.setCourse(course);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(LocalDateTime.now());
        enrollment = dataManager.save(enrollment);

        navigators.view(UiTestUtils.getCurrentView(), MyCoursesView.class).navigate();
        MyCoursesView myCourses = UiTestUtils.getCurrentView();
        selectEnrollment(myCourses, enrollment.getId());
        Button open = UiTestUtils.getComponent(myCourses, "openCourseButton");
        open.click();
        StudentCourseView learning = UiTestUtils.getCurrentView();
        find(learning, "assignment-" + assignment.getId(), Button.class).click();
        JmixCodeEditor editor = find(learning, "assignmentAnswerField", JmixCodeEditor.class);
        assertEquals(CodeEditorMode.PYTHON, editor.getMode());
        assertFalse(editor.isReadOnly());
        String source = "    print(42)\n";
        editor.setValue(source);
        Button refresh = UiTestUtils.getComponent(learning, "refreshCourseButton");
        refresh.click();
        editor = find(learning, "assignmentAnswerField", JmixCodeEditor.class);
        assertEquals(source, editor.getValue());
        find(learning, "submitAnswerButton", Button.class).click();
        Submission saved = dataManager.load(Submission.class)
                .query("select s from Submission s where s.assignment.id = :id")
                .parameter("id", assignment.getId()).one();
        assertEquals(source, saved.getAnswer());
        assertEquals(SubmissionStatus.SUBMITTED, saved.getStatus());
        assertTrue(find(learning, "assignmentAnswerField", JmixCodeEditor.class).isReadOnly());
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
            loadReviews().forEach(r -> dataManager.remove(r));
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
