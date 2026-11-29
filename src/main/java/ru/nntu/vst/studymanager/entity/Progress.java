package ru.nntu.vst.studymanager.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.UUID;

@JmixEntity
@Table(name = "PROGRESS", indexes = {
        @Index(name = "IDX_PROGRESS_STUDENT", columnList = "STUDENT_ID"),
        @Index(name = "IDX_PROGRESS_LESSON", columnList = "LESSON_ID"),
        @Index(name = "IDX_PROGRESS_UNQ", columnList = "STUDENT_ID, LESSON_ID", unique = true)
})
@Entity
public class Progress {
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @NotNull
    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "STUDENT_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User student;

    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "LESSON_ID", nullable = false)
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Lesson lesson;

    @NotNull
    @Column(name = "COMPLETED", nullable = false)
    private Boolean completed = false;

    @Column(name = "COMPLETED_AT")
    private LocalDateTime completedAt;

    @Column(name = "VERSION", nullable = false)
    @Version
    private Integer version;

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public User getStudent() {
        return student;
    }

    public void setStudent(User student) {
        this.student = student;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

}