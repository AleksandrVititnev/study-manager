package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.HasValue;
import ru.nntu.vst.studymanager.view.common.AnswerEditor;
import ru.nntu.vst.studymanager.service.StudentSubmissionService;
import java.time.format.DateTimeFormatter;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import ru.nntu.vst.studymanager.service.ProgressService;
import ru.nntu.vst.studymanager.view.main.MainView;

import java.net.URI;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;

@Route(value = "student-course/:enrollmentId", layout = MainView.class)
@ViewController(id = "Student.course")
@ViewDescriptor(path = "student-course-view.xml")
public class StudentCourseView extends StandardView implements BeforeEnterObserver {
    @Autowired
    private StudentSubmissionService submissionService;
    @Autowired
    private ProgressService progressService;
    @Autowired
    private Notifications notifications;
    @ViewComponent
    private MessageBundle messageBundle;
    @ViewComponent
    private VerticalLayout curriculumBox;
    @ViewComponent
    private VerticalLayout lessonBox;
    @ViewComponent
    private H2 courseTitle;
    @ViewComponent
    private Span progressText;
    @ViewComponent
    private ProgressBar progressBar;
    @ViewComponent
    private Button completeButton;

    @ViewComponent
    private Button finishCourseButton;

    private final Map<UUID, List<StudentSubmissionService.AssignmentItem>> assignmentsByLesson = new HashMap<>();
    private HasValue<?, String> currentAnswer;
    private String initialAnswer;
    private UUID selectedAssignmentId;
    private UUID enrollmentId;
    private UUID selectedLessonId;
    private ProgressService.CourseProgress course;

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        try {
            enrollmentId = UUID.fromString(event.getRouteParameters().get("enrollmentId").orElse(""));
            course = progressService.load(enrollmentId);
        } catch (IllegalArgumentException | AccessDeniedException ex) {
            course = null;
            event.rerouteTo(MyCoursesView.class);
        }
    }

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (course != null) {
            renderCourse();
        }
    }

    private void renderCourse() {
        courseTitle.setText(course.title());
        progressText.setText(messageBundle.formatMessage("progressSummary",
                course.completed(), course.total(), course.percent()));
        progressBar.setValue(course.percent() / 100.0);
        finishCourseButton.setVisible(!course.archived());
        curriculumBox.removeAll();
        assignmentsByLesson.clear();
        assignmentsByLesson.putAll(submissionService.loadCourseAssignments(enrollmentId));
        for (ProgressService.ModuleItem module : course.modules()) {
            curriculumBox.add(new H3(module.number() + ". " + module.title()));
            for (ProgressService.LessonItem lesson : module.lessons()) {
                Button button = new Button((lesson.completed() ? "✓ " : "○ ")
                        + module.number() + "." + lesson.number() + " " + lesson.title(),
                        click -> showLesson(lesson));
                button.setId("lesson-" + lesson.id());
                button.setWidthFull();
                curriculumBox.add(button);
                var assignments = assignmentsByLesson.getOrDefault(lesson.id(), List.of());
                for (int i = 0; i < assignments.size(); i++) {
                    var assignment = assignments.get(i);
                    String marker = assignment.status() == null ? "○" : switch (assignment.status()) {
                        case GRADED -> "✓";
                        case SUBMITTED -> "◷";
                        case RETURNED -> "↻";
                    };
                    Button assignmentButton = new Button(marker + " " + module.number() + "." + lesson.number()
                            + "." + (i + 1) + " " + assignment.title(),
                            click -> showAssignment(lesson.id(), assignment.id()));
                    assignmentButton.setId("assignment-" + assignment.id());
                    assignmentButton.getStyle().set("margin-inline-start", "1.5em");
                    assignmentButton.setWidth("calc(100% - 1.5em)");
                    curriculumBox.add(assignmentButton);
                }
            }
        }
        ProgressService.LessonItem selected = course.modules().stream()
                .flatMap(m -> m.lessons().stream())
                .filter(l -> l.id().equals(selectedLessonId)).findFirst().orElse(null);
        if (selected == null) {
            selected = course.modules().stream().flatMap(m -> m.lessons().stream())
                    .filter(l -> !l.completed()).findFirst()
                    .orElseGet(() -> course.modules().stream().flatMap(m -> m.lessons().stream())
                            .findFirst().orElse(null));
        }
        if (selected != null) {
            if (selectedAssignmentId != null && assignmentsByLesson.getOrDefault(selected.id(), List.of())
                    .stream().anyMatch(a -> a.id().equals(selectedAssignmentId))) {
                showAssignment(selected.id(), selectedAssignmentId);
            } else {
                showLesson(selected);
            }
        } else {
            lessonBox.removeAll();
            currentAnswer = null;
            initialAnswer = null;
            selectedLessonId = null;
            selectedAssignmentId = null;
            lessonBox.add(new Span(messageBundle.getMessage("noLessons")));
            completeButton.setEnabled(false);
        }
    }

    private void showLesson(ProgressService.LessonItem lesson) {
        currentAnswer = null;
        initialAnswer = null;
        selectedLessonId = lesson.id();
        selectedAssignmentId = null;
        completeButton.setVisible(!course.archived());
        lessonBox.removeAll();
        lessonBox.add(new H3(lesson.title()));
        if (lesson.description() != null && !lesson.description().isBlank()) {
            lessonBox.add(new Span(lesson.description()));
        }
        if (lesson.material() != null && !lesson.material().isBlank()) {
            Pre material = new Pre(lesson.material());
            material.getStyle().set("white-space", "pre-wrap").set("overflow-wrap", "anywhere");
            lessonBox.add(material);
        }
        if (safeVideoUrl(lesson.videoUrl())) {
            Anchor video = new Anchor(lesson.videoUrl(), messageBundle.getMessage("openVideo"));
            video.setTarget("_blank");
            video.getElement().setAttribute("rel", "noopener noreferrer");
            lessonBox.add(video);
        }
        completeButton.setEnabled(!course.archived() && !lesson.completed());
        completeButton.setText(messageBundle.getMessage(lesson.completed() ? "lessonCompleted" : "completeLesson"));
    }

    private void showAssignment(UUID lessonId, UUID assignmentId) {
        var assignment = submissionService.load(enrollmentId, lessonId).stream()
                .filter(a -> a.id().equals(assignmentId)).findFirst().orElse(null);
        if (assignment == null) return;
        selectedLessonId = lessonId;
        selectedAssignmentId = assignmentId;
        lessonBox.removeAll();
        completeButton.setVisible(false);
        {
            VerticalLayout card = new VerticalLayout();
            card.setWidthFull();
            card.getStyle().set("border", "1px solid var(--lumo-contrast-20pct)").set("border-radius", "8px");
            card.add(new H3(assignment.title()));
            if (assignment.description() != null) card.add(new Span(assignment.description()));
            card.add(new Span(messageBundle.formatMessage("assignmentMaxScore", assignment.maxScore().stripTrailingZeros().toPlainString())));
            card.add(new Span(messageBundle.formatMessage("assignmentDeadline",
                    assignment.deadline() == null ? messageBundle.getMessage("noDeadline")
                            : assignment.deadline().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")))));
            String status = assignment.status() == null ? "NOT_SUBMITTED" : assignment.status().name();
            card.add(new Span(messageBundle.getMessage("submissionStatus." + status)));
            if (assignment.score() != null) card.add(new Span(messageBundle.formatMessage("assignmentScore",
                    assignment.score().stripTrailingZeros().toPlainString())));
            if (assignment.feedback() != null) card.add(new Span(messageBundle.formatMessage("assignmentFeedback", assignment.feedback())));
            var answer = AnswerEditor.create(messageBundle.getMessage("assignmentAnswer"),
                    "assignmentAnswerField", assignment.answer(), assignment.answerType(),
                    assignment.programmingLanguage(), !assignment.editable());
            currentAnswer = answer;
            initialAnswer = answer.getValue();
            card.add(AnswerEditor.component(answer));
            if (assignment.editable()) {
                Button send = new Button(messageBundle.getMessage("submitAnswer"), click -> {
                    try {
                        var result = submissionService.submit(enrollmentId, assignment.id(), answer.getValue());
                        notifications.create(messageBundle.getMessage("submitResult." + result.name())).show();
                        if (result == StudentSubmissionService.Result.SUBMITTED) {
                            course = progressService.load(enrollmentId);
                            renderCourse();
                        }
                    } catch (AccessDeniedException ex) {
                        notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
                        getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class));
                    }
                });
                send.setId("submitAnswerButton");
                card.add(send);
            }
            lessonBox.add(card);
        }
    }

    private boolean safeVideoUrl(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            return uri.getHost() != null && ("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Subscribe("refreshCourseButton")
    public void onRefreshCourse(final ClickEvent<Button> event) {
        UUID draftAssignmentId = selectedAssignmentId;
        String draft = currentAnswer != null && !currentAnswer.isReadOnly()
                && !java.util.Objects.equals(initialAnswer, currentAnswer.getValue())
                ? currentAnswer.getValue() : null;
        try {
            course = progressService.load(enrollmentId);
            renderCourse();
            if (draft != null && currentAnswer != null && !currentAnswer.isReadOnly()
                    && java.util.Objects.equals(draftAssignmentId, selectedAssignmentId)) {
                currentAnswer.setValue(draft);
            } else if (draft != null) {
                notifications.create(messageBundle.getMessage("draftUnavailable")).show();
                return;
            }
            notifications.create(messageBundle.getMessage("courseRefreshed")).show();
        } catch (AccessDeniedException ex) {
            notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
            getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class));
        }
    }

    @Subscribe("completeButton")
    public void onComplete(final ClickEvent<Button> event) {
        if (selectedLessonId == null || selectedAssignmentId != null || course == null || course.archived()) return;
        try {
            course = progressService.completeLesson(enrollmentId, selectedLessonId);
            renderCourse();
            notifications.create(messageBundle.getMessage("lessonCompleted")).show();
        } catch (AccessDeniedException ex) {
            notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
            getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class));
        }
    }

    @Subscribe("finishCourseButton")
    public void onFinishCourse(final ClickEvent<Button> event) {
        if (course == null || course.archived()) return;
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setId("finishCourseDialog");
        dialog.setHeader(messageBundle.getMessage("finishCourse"));
        dialog.setText(messageBundle.getMessage("finishCourseConfirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(messageBundle.getMessage("keepLearning"));
        dialog.setConfirmText(messageBundle.getMessage("finishCourse"));
        dialog.addConfirmListener(confirm -> {
            try {
                course = progressService.completeCourse(enrollmentId);
                renderCourse();
                notifications.create(messageBundle.getMessage("courseCompleted")).show();
                getUI().ifPresent(ui -> ui.navigate(CourseArchiveView.class));
            } catch (ProgressService.PendingLessonsException ex) {
                notifications.create(messageBundle.getMessage("pendingLessons")).show();
            } catch (ProgressService.UngradedAssignmentsException ex) {
                notifications.create(messageBundle.formatMessage("ungradedAssignmentsDetails", String.join(", ", ex.getPendingTitles()))).show();
            } catch (AccessDeniedException ex) {
                notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
                getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class));
            }
        });
        dialog.open();
    }
}
