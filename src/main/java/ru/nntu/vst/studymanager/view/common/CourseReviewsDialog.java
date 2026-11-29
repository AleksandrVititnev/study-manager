package ru.nntu.vst.studymanager.view.common;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.select.Select;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import ru.nntu.vst.studymanager.service.CourseReviewReadService;
import ru.nntu.vst.studymanager.service.CourseReviewReadService.ReviewItem;

import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
public class CourseReviewsDialog {
    private final CourseReviewReadService service;
    private final Messages messages;
    private final Notifications notifications;

    public CourseReviewsDialog(CourseReviewReadService service, Messages messages, Notifications notifications) {
        this.service = service;
        this.messages = messages;
        this.notifications = notifications;
    }

    private String msg(String key) {
        return messages.getMessage("ru.nntu.vst.studymanager.view.common", key);
    }

    public void open(UUID courseId) {
        final CourseReviewReadService.Report report;
        try {
            report = service.load(courseId);
        } catch (AccessDeniedException ex) {
            notifications.create(msg("reviewsUnavailable")).show();
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(msg("reviewsTitle") + ": " + report.title());
        dialog.setWidth("800px");
        dialog.setMaxWidth("95vw");
        VerticalLayout content = new VerticalLayout();
        content.setWidthFull();
        content.setPadding(false);
        if (report.count() == 0) {
            content.add(new Span(msg("reviewsEmpty")));
        } else {
            content.add(new H3("★ " + report.average().toPlainString() + " / 5 (" + report.count() + ")"));
            for (int rating = 5; rating >= 1; rating--) {
                long count = report.distribution().getOrDefault(rating, 0L);
                ProgressBar bar = new ProgressBar();
                bar.setValue((double) count / report.count());
                bar.setWidthFull();
                Span label = new Span(rating + " ★");
                label.setMinWidth("3em");
                Span amount = new Span(Long.toString(count));
                amount.setMinWidth("3em");
                HorizontalLayout line = new HorizontalLayout(label, bar, amount);
                line.setWidthFull();
                line.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
                line.expand(bar);
                content.add(line);
            }
            Grid<ReviewItem> grid = new Grid<>();
            grid.setWidthFull();
            grid.setHeight("20em");
            grid.addColumn(item -> "★".repeat(item.rating()) + "☆".repeat(5 - item.rating()))
                    .setHeader(msg("reviewsRating")).setAutoWidth(true).setFlexGrow(0);
            grid.addComponentColumn(item -> {
                Span text = new Span(item.text() == null || item.text().isBlank() ? msg("reviewsNoComment") : item.text());
                text.getStyle().set("white-space", "pre-wrap").set("overflow-wrap", "anywhere");
                return text;
            }).setHeader(msg("reviewsComment")).setFlexGrow(1);
            grid.addColumn(item -> item.createdAt() == null ? "" :
                            item.createdAt().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")))
                    .setHeader(msg("reviewsDate")).setAutoWidth(true).setFlexGrow(0);
            Select<Integer> filter = new Select<>();
            filter.setLabel(msg("reviewsFilter"));
            filter.setItems(0, 5, 4, 3, 2, 1);
            filter.setItemLabelGenerator(rating -> rating == 0 ? msg("reviewsAll") : rating + " ★");
            filter.setValue(0);
            grid.setItems(report.reviews());
            filter.addValueChangeListener(e -> grid.setItems(report.reviews().stream()
                    .filter(item -> e.getValue() == null || e.getValue() == 0 || item.rating() == e.getValue()).toList()));
            content.add(filter, grid);
        }
        dialog.add(content);
        dialog.getFooter().add(new Button(msg("reviewsClose"), e -> dialog.close()));
        dialog.open();
    }
}
