package ru.nntu.vst.studymanager.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@JmixEntity
@Table(name = "ASSIGNMENT", indexes = {
        @Index(name = "IDX_ASSIGNMENT_LESSON", columnList = "LESSON_ID")
})
@Entity
public class Assignment {
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @NotNull
    @InstanceName
    @Column(name = "TITLE", nullable = false)
    private String title;

    @Column(name = "DESCRIPTION")
    @Lob
    private String description;

    @NotNull
    @Column(name = "ANSWER_TYPE", nullable = false, length = 16)
    private String answerType = AnswerType.TEXT.getId();

    @NotNull
    @Column(name = "PROGRAMMING_LANGUAGE", nullable = false, length = 32)
    private String programmingLanguage = ProgrammingLanguage.JAVA.getId();

    public AnswerType getAnswerType() {
        return AnswerType.fromId(answerType);
    }

    public void setAnswerType(AnswerType answerType) {
        this.answerType = answerType == null ? null : answerType.getId();
    }

    public ProgrammingLanguage getProgrammingLanguage() {
        return ProgrammingLanguage.fromId(programmingLanguage);
    }

    public void setProgrammingLanguage(ProgrammingLanguage programmingLanguage) {
        this.programmingLanguage = programmingLanguage == null ? null : programmingLanguage.getId();
    }

    @Column(name = "DEADLINE")
    private LocalDateTime deadline;

    @Positive
    @NotNull
    @Column(name = "MAX_SCORE", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxScore;

    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "LESSON_ID", nullable = false)
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Lesson lesson;

    @Column(name = "VERSION", nullable = false)
    @Version
    private Integer version;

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

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public LocalDateTime getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDateTime deadline) {
        this.deadline = deadline;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

}