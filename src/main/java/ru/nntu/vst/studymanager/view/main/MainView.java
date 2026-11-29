package ru.nntu.vst.studymanager.view.main;

import ru.nntu.vst.studymanager.entity.User;
import com.google.common.base.Strings;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.avatar.AvatarVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.router.QueryParameters;
import ru.nntu.vst.studymanager.view.common.CourseReviewsDialog;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.component.progressbar.ProgressBar;
import ru.nntu.vst.studymanager.service.StudentDashboardService;
import ru.nntu.vst.studymanager.view.student.CourseCatalogView;
import ru.nntu.vst.studymanager.view.student.MyCoursesView;
import ru.nntu.vst.studymanager.view.student.CourseArchiveView;
import ru.nntu.vst.studymanager.view.student.StudentCourseView;
import ru.nntu.vst.studymanager.entity.EnrollmentStatus;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import ru.nntu.vst.studymanager.service.InstructorDashboardService;
import ru.nntu.vst.studymanager.service.InstructorDashboardService.CourseStats;
import ru.nntu.vst.studymanager.view.instructor.InstructorSubmissionsView;
import ru.nntu.vst.studymanager.view.instructor.InstructorCoursesView;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.core.usersubstitution.CurrentUserSubstitution;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.app.main.StandardMainView;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;

@Route("")
@ViewController(id = "MainView")
@ViewDescriptor(path = "main-view.xml")
public class MainView extends StandardMainView {

    @Autowired
    private Messages messages;
    @Autowired
    private UiComponents uiComponents;
    @Autowired
    private CurrentUserSubstitution currentUserSubstitution;

    @Autowired
    private CourseReviewsDialog courseReviewsDialog;

    @Autowired
    private InstructorDashboardService instructorDashboardService;

    @Autowired
    private StudentDashboardService studentDashboardService;

    @ViewComponent
    private Div studentDashboard;

    @ViewComponent
    private Div instructorDashboard;

    @ViewComponent
    private Div defaultHomeContent;

    @Subscribe
    public void onReady(final ReadyEvent event) {
        boolean instructor = instructorDashboardService.isInstructor();
        boolean student = !instructor && studentDashboardService.isStudent();
        defaultHomeContent.setVisible(!instructor && !student);
        instructorDashboard.setVisible(instructor);
        studentDashboard.setVisible(student);
        if (instructor) renderInstructorDashboard();
        else if (student) renderStudentDashboard();
    }

    private String dashboardMessage(String key) {
        return messages.getMessage("ru.nntu.vst.studymanager.view.main", key);
    }

    private String ratingText(java.math.BigDecimal rating, long count) {
        return rating == null ? dashboardMessage("dashboardNoRating")
                : String.format(java.util.Locale.getDefault(), "%.2f / 5 (%d)", rating, count);
    }

    private Div metric(String label, String value) {
        Div card = new Div();
        card.getStyle().set("border", "1px solid var(--lumo-contrast-20pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("padding", "var(--lumo-space-m)").set("min-width", "10em")
                .set("flex", "1");
        Span caption = new Span(dashboardMessage(label));
        caption.getStyle().set("color", "var(--lumo-secondary-text-color)");
        H2 number = new H2(value);
        number.getStyle().set("margin", "var(--lumo-space-s) 0 0");
        card.add(caption, number);
        return card;
    }

    private void renderInstructorDashboard() {
        var data = instructorDashboardService.load();
        instructorDashboard.removeAll();
        instructorDashboard.getStyle().set("width", "100%").set("max-width", "80rem");
        H2 title = new H2(dashboardMessage("dashboardTitle"));
        HorizontalLayout actions = new HorizontalLayout(
                new Button(dashboardMessage("dashboardRefresh"), e -> renderInstructorDashboard()),
                new Button(dashboardMessage("dashboardCourses"), e ->
                        getUI().ifPresent(ui -> ui.navigate(InstructorCoursesView.class))),
                new Button(dashboardMessage("dashboardSubmissions"), e ->
                        getUI().ifPresent(ui -> ui.navigate(InstructorSubmissionsView.class))));
        actions.getStyle().set("flex-wrap", "wrap");
        FlexLayout metrics = new FlexLayout(
                metric("dashboardPending", Long.toString(data.pending())),
                metric("dashboardGraded", Long.toString(data.graded())),
                metric("dashboardReturned", Long.toString(data.returned())),
                metric("dashboardRating", ratingText(data.rating(), data.reviewCount())));
        metrics.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        metrics.getStyle().set("gap", "var(--lumo-space-m)");
        metrics.setWidthFull();

        Grid<CourseStats> grid = new Grid<>();
        grid.setWidthFull();
        grid.setHeight("25em");
        grid.addColumn(CourseStats::title).setHeader(dashboardMessage("dashboardCourse")).setSortable(true).setAutoWidth(true);
        grid.addColumn(CourseStats::pending).setHeader(dashboardMessage("dashboardPending")).setSortable(true).setAutoWidth(true);
        grid.addColumn(CourseStats::graded).setHeader(dashboardMessage("dashboardGraded")).setSortable(true).setAutoWidth(true);
        grid.addColumn(CourseStats::returned).setHeader(dashboardMessage("dashboardReturned")).setSortable(true).setAutoWidth(true);
        grid.addColumn(row -> ratingText(row.rating(), row.reviewCount())).setHeader(dashboardMessage("dashboardRating")).setAutoWidth(true);
        grid.addColumn(CourseStats::reviewCount).setHeader(dashboardMessage("dashboardReviews")).setSortable(true).setAutoWidth(true);
        grid.addComponentColumn(row -> new Button(dashboardMessage("dashboardSubmissions"), e ->
                getUI().ifPresent(ui -> ui.navigate(InstructorSubmissionsView.class,
                        new QueryParameters(java.util.Map.of("courseId", java.util.List.of(row.id().toString())))))))
                .setAutoWidth(true);
        grid.addComponentColumn(row -> new Button(dashboardMessage("dashboardOpenReviews"), e ->
                courseReviewsDialog.open(row.id()))).setAutoWidth(true);
        grid.setItems(data.courses());
        VerticalLayout content = new VerticalLayout(title, actions, metrics,
                new H2(dashboardMessage("dashboardCourseStats")), grid,
                new Span(dashboardMessage("dashboardCurrentStatuses")));
        content.setWidthFull();
        instructorDashboard.add(content);
    }

    private void renderStudentDashboard() {
        var data = studentDashboardService.load();
        studentDashboard.removeAll();
        studentDashboard.getStyle().set("width", "100%").set("max-width", "80rem");
        HorizontalLayout actions = new HorizontalLayout(
                new Button(dashboardMessage("dashboardRefresh"), e -> renderStudentDashboard()),
                new Button(dashboardMessage("studentDashboardCatalog"), e ->
                        getUI().ifPresent(ui -> ui.navigate(CourseCatalogView.class))),
                new Button(dashboardMessage("studentDashboardMyCourses"), e ->
                        getUI().ifPresent(ui -> ui.navigate(MyCoursesView.class))),
                new Button(dashboardMessage("studentDashboardArchive"), e ->
                        getUI().ifPresent(ui -> ui.navigate(CourseArchiveView.class))));
        actions.getStyle().set("flex-wrap", "wrap");
        FlexLayout metrics = new FlexLayout(
                metric("studentDashboardActive", Long.toString(data.active())),
                metric("studentDashboardCompleted", Long.toString(data.completed())),
                metric("dashboardPending", Long.toString(data.pending())),
                metric("dashboardGraded", Long.toString(data.graded())),
                metric("dashboardReturned", Long.toString(data.returned())));
        metrics.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        metrics.getStyle().set("gap", "var(--lumo-space-m)");
        metrics.setWidthFull();

        Grid<StudentDashboardService.CourseStats> grid = new Grid<>();
        grid.setWidthFull();
        grid.setHeight("25em");
        grid.addColumn(StudentDashboardService.CourseStats::title)
                .setHeader(dashboardMessage("dashboardCourse")).setSortable(true).setAutoWidth(true);
        grid.addColumn(row -> messages.getMessage(row.status()))
                .setHeader(dashboardMessage("studentDashboardStatus")).setAutoWidth(true);
        grid.addComponentColumn(row -> {
            ProgressBar bar = new ProgressBar();
            bar.setValue(row.percent() / 100.0);
            VerticalLayout cell = new VerticalLayout(new Span(row.completedLessons() + "/" + row.totalLessons()
                    + " (" + row.percent() + "%)"), bar);
            cell.setPadding(false);
            cell.setSpacing(false);
            return cell;
        }).setHeader(dashboardMessage("studentDashboardProgress")).setAutoWidth(true);
        grid.addColumn(StudentDashboardService.CourseStats::pending).setHeader(dashboardMessage("dashboardPending")).setAutoWidth(true);
        grid.addColumn(StudentDashboardService.CourseStats::graded).setHeader(dashboardMessage("dashboardGraded")).setAutoWidth(true);
        grid.addColumn(StudentDashboardService.CourseStats::returned).setHeader(dashboardMessage("dashboardReturned")).setAutoWidth(true);
        grid.addColumn(row -> row.points().stripTrailingZeros().toPlainString() + " / "
                + row.maxPoints().stripTrailingZeros().toPlainString())
                .setHeader(dashboardMessage("studentDashboardPoints")).setAutoWidth(true);
        grid.addComponentColumn(row -> new Button(dashboardMessage(row.status() == EnrollmentStatus.COMPLETED
                        ? "studentDashboardView" : "studentDashboardContinue"), e ->
                getUI().ifPresent(ui -> ui.navigate(StudentCourseView.class,
                        new RouteParameters("enrollmentId", row.enrollmentId().toString()))))).setAutoWidth(true);
        grid.setItems(data.courses());
        VerticalLayout content = new VerticalLayout(new H2(dashboardMessage("studentDashboardTitle")),
                actions, metrics, new H2(dashboardMessage("studentDashboardProgress")), grid);
        content.setWidthFull();
        if (data.courses().isEmpty()) content.add(new Span(dashboardMessage("studentDashboardEmpty")));
        studentDashboard.add(content);
    }

    @Install(to = "userMenu", subject = "buttonRenderer")
    private Component userMenuButtonRenderer(final UserDetails userDetails) {
        if (!(userDetails instanceof User user)) {
            return null;
        }

        String userName = generateUserName(user);

        Div content = uiComponents.create(Div.class);
        content.setClassName("user-menu-button-content");

        Avatar avatar = createAvatar(userName);

        Span name = uiComponents.create(Span.class);
        name.setText(userName);
        name.setClassName("user-menu-text");

        content.add(avatar, name);

        if (isSubstituted(user)) {
            Span subtext = uiComponents.create(Span.class);
            subtext.setText(messages.getMessage("userMenu.substituted"));
            subtext.setClassName("user-menu-subtext");

            content.add(subtext);
        }

        return content;
    }

    @Install(to = "userMenu", subject = "headerRenderer")
    private Component userMenuHeaderRenderer(final UserDetails userDetails) {
        if (!(userDetails instanceof User user)) {
            return null;
        }

        Div content = uiComponents.create(Div.class);
        content.setClassName("user-menu-header-content");

        String name = generateUserName(user);

        Avatar avatar = createAvatar(name);
        avatar.addThemeVariants(AvatarVariant.LARGE);

        Span text = uiComponents.create(Span.class);
        text.setText(name);
        text.setClassName("user-menu-text");

        content.add(avatar, text);

        if (name.equals(user.getUsername())) {
            text.addClassName("user-menu-text-subtext");
        } else {
            Span subtext = uiComponents.create(Span.class);
            subtext.setText(user.getUsername());
            subtext.setClassName("user-menu-subtext");

            content.add(subtext);
        }

        return content;
    }

    private Avatar createAvatar(String fullName) {
        Avatar avatar = uiComponents.create(Avatar.class);
        avatar.setName(fullName);
        avatar.getElement().setAttribute("tabindex", "-1");
        avatar.setClassName("user-menu-avatar");

        return avatar;
    }

    private String generateUserName(User user) {
        String userName = String.format("%s %s",
                        Strings.nullToEmpty(user.getFirstName()),
                        Strings.nullToEmpty(user.getLastName()))
                .trim();

        return userName.isEmpty() ? user.getUsername() : userName;
    }

    private boolean isSubstituted(User user) {
        UserDetails authenticatedUser = currentUserSubstitution.getAuthenticatedUser();
        return user != null && !authenticatedUser.getUsername().equals(user.getUsername());
    }
}
