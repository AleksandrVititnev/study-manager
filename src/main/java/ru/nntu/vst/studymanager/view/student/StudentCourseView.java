package ru.nntu.vst.studymanager.view.student;

import com.vaadin.flow.component.ClickEvent;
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

@Route(value = "student-course/:enrollmentId", layout = MainView.class)
@ViewController(id = "Student.course")
@ViewDescriptor(path = "student-course-view.xml")
public class StudentCourseView extends StandardView implements BeforeEnterObserver {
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
        curriculumBox.removeAll();
        for (ProgressService.ModuleItem module : course.modules()) {
            curriculumBox.add(new H3(module.number() + ". " + module.title()));
            for (ProgressService.LessonItem lesson : module.lessons()) {
                Button button = new Button((lesson.completed() ? "✓ " : "○ ")
                        + module.number() + "." + lesson.number() + " " + lesson.title(),
                        click -> showLesson(lesson));
                button.setWidthFull();
                curriculumBox.add(button);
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
            showLesson(selected);
        } else {
            lessonBox.removeAll();
            lessonBox.add(new Span(messageBundle.getMessage("noLessons")));
            completeButton.setEnabled(false);
        }
    }

    private void showLesson(ProgressService.LessonItem lesson) {
        selectedLessonId = lesson.id();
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

    @Subscribe("completeButton")
    public void onComplete(final ClickEvent<Button> event) {
        if (selectedLessonId == null || course == null || course.archived()) return;
        try {
            course = progressService.completeLesson(enrollmentId, selectedLessonId);
            renderCourse();
            notifications.create(messageBundle.getMessage(course.archived() ? "courseCompleted" : "lessonCompleted")).show();
        } catch (AccessDeniedException ex) {
            notifications.create(messageBundle.getMessage("courseAccessDenied")).show();
            getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class));
        }
    }
}
