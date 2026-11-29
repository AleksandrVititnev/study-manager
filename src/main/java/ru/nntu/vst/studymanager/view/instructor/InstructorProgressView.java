package ru.nntu.vst.studymanager.view.instructor;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import ru.nntu.vst.studymanager.entity.EnrollmentStatus;
import ru.nntu.vst.studymanager.service.InstructorProgressService;
import ru.nntu.vst.studymanager.service.InstructorProgressService.StudentProgress;
import ru.nntu.vst.studymanager.view.main.MainView;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Route(value = "instructor-progress/:courseId", layout = MainView.class)
@ViewController(id = "Instructor.progress")
@ViewDescriptor(path = "instructor-progress-view.xml")
public class InstructorProgressView extends StandardView {
    @Autowired private InstructorProgressService progressService;
    @Autowired private Notifications notifications;
    @Autowired private Messages messages;
    @ViewComponent private MessageBundle messageBundle;
    @ViewComponent private Span courseScope;
    @ViewComponent private Span summary;
    @ViewComponent private VerticalLayout reportBox;
    private UUID courseId;
    private Grid<StudentProgress> grid;
    private TextField search;
    private Select<String> status;
    private List<StudentProgress> rows = List.of();

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        try {
            courseId = UUID.fromString(event.getRouteParameters().get("courseId").orElse(""));
        } catch (IllegalArgumentException ex) {
            event.rerouteTo(InstructorCoursesView.class);
            return;
        }
        super.beforeEnter(event);
    }

    @Subscribe
    public void onReady(final ReadyEvent event) {
        if (grid == null) {
            createReport();
        }
        reload();
    }

    private void createReport() {
        search = new TextField(messageBundle.getMessage("progressSearch"));
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> applyFilter());
        status = new Select<>();
        status.setLabel(messageBundle.getMessage("progressStatus"));
        status.setItems("ALL", "ACTIVE", "COMPLETED", "CANCELLED");
        status.setItemLabelGenerator(value -> "ALL".equals(value)
                ? messageBundle.getMessage("progressAllStatuses")
                : messages.getMessage(EnrollmentStatus.valueOf(value)));
        status.setValue("ALL");
        status.addValueChangeListener(e -> applyFilter());
        var filters = new com.vaadin.flow.component.orderedlayout.HorizontalLayout(search, status);
        filters.setWidthFull();
        filters.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.END);
        grid = new Grid<>();
        grid.setWidthFull();
        grid.setHeight("32em");
        grid.addColumn(StudentProgress::studentName).setHeader(messageBundle.getMessage("progressStudent"))
                .setSortable(true).setAutoWidth(true);
        grid.addColumn(row -> row.status() == null ? "" : messages.getMessage(row.status()))
                .setHeader(messageBundle.getMessage("progressStatus")).setAutoWidth(true);
        grid.addComponentColumn(row -> {
            ProgressBar bar = new ProgressBar();
            bar.setValue(row.percent() / 100.0);
            bar.setWidthFull();
            VerticalLayout cell = new VerticalLayout(new Span(row.completedLessons() + "/" + row.totalLessons()
                    + " (" + row.percent() + "%)"), bar);
            cell.setPadding(false);
            cell.setSpacing(false);
            return cell;
        }).setHeader(messageBundle.getMessage("progressLessons")).setComparator(StudentProgress::percent).setAutoWidth(true);
        grid.addColumn(row -> row.submittedAssignments() + "/" + row.totalAssignments())
                .setHeader(messageBundle.getMessage("progressSubmitted")).setAutoWidth(true);
        grid.addColumn(row -> row.gradedAssignments() + "/" + row.totalAssignments())
                .setHeader(messageBundle.getMessage("progressGraded")).setAutoWidth(true);
        grid.addColumn(row -> row.score().stripTrailingZeros().toPlainString() + " / "
                        + row.maxScore().stripTrailingZeros().toPlainString())
                .setHeader(messageBundle.getMessage("progressPoints")).setComparator(StudentProgress::score).setAutoWidth(true);
        grid.addColumn(row -> formatDate(row.enrolledAt())).setHeader(messageBundle.getMessage("progressEnrolledAt")).setAutoWidth(true);
        grid.addColumn(row -> formatDate(row.completedAt())).setHeader(messageBundle.getMessage("progressCompletedAt")).setAutoWidth(true);
        reportBox.add(filters, grid);
    }

    private String formatDate(LocalDateTime value) {
        return value == null ? "" : value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    }

    private void reload() {
        try {
            var report = progressService.load(courseId);
            rows = report.students();
            courseScope.setText(messageBundle.formatMessage("selectedCourse", report.title()));
            long active = rows.stream().filter(r -> r.status() == EnrollmentStatus.ACTIVE).count();
            long completed = rows.stream().filter(r -> r.status() == EnrollmentStatus.COMPLETED).count();
            long cancelled = rows.stream().filter(r -> r.status() == EnrollmentStatus.CANCELLED).count();
            summary.setText(messageBundle.formatMessage("progressSummary", rows.size(), active, completed, cancelled));
            applyFilter();
        } catch (AccessDeniedException ex) {
            rows = List.of();
            grid.setItems(rows);
            notifications.create(messageBundle.getMessage("courseUnavailable")).show();
            getUI().ifPresent(ui -> ui.navigate(InstructorCoursesView.class));
        }
    }

    private void applyFilter() {
        if (grid == null) return;
        String term = search.getValue().strip().toLowerCase(Locale.ROOT);
        String selected = status.getValue();
        grid.setItems(rows.stream().filter(r -> r.studentName().toLowerCase(Locale.ROOT).contains(term))
                .filter(r -> selected == null || "ALL".equals(selected)
                        || (r.status() != null && r.status().name().equals(selected))).toList());
    }

    @Subscribe("refreshProgressButton")
    public void onRefresh(final ClickEvent<Button> event) {
        reload();
    }

    @Subscribe("backButton")
    public void onBack(final ClickEvent<Button> event) {
        getUI().ifPresent(ui -> ui.navigate(InstructorCoursesView.class));
    }
}
