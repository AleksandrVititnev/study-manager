package ru.nntu.vst.studymanager.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@JmixEntity
@Table(name = "SUBMISSION", indexes = {
        @Index(name = "IDX_SUBMISSION_STUDENT", columnList = "STUDENT_ID"),
        @Index(name = "IDX_SUBMISSION_ASSIGMENT", columnList = "ASSIGNMENT_ID"),
        @Index(name = "IDX_SUBMISSION_GRADED_BY", columnList = "GRADED_BY_ID"),
        @Index(name = "IDX_SUBMISSION_UNQ", columnList = "STUDENT_ID, ASSIGNMENT_ID", unique = true)
})
@Entity
public class Submission {
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @OnDeleteInverse(DeletePolicy.DENY)
    @JoinColumn(name = "STUDENT_ID", nullable = false)
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User student;

    @OnDeleteInverse(DeletePolicy.DENY)
    @JoinColumn(name = "ASSIGNMENT_ID", nullable = false)
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Assignment assignment;

    @Column(name = "ANSWER", nullable = false)
    @Lob
    @NotNull
    private String answer;

    @PositiveOrZero
    @Column(name = "SCORE", precision = 10, scale = 2)
    private BigDecimal score;

    @Column(name = "STATUS", nullable = false)
    @NotNull
    private String status;

    @Column(name = "SUBMITTED_AT", nullable = false)
    @NotNull
    private LocalDateTime submittedAt;

    @Column(name = "GRADED_AT")
    private LocalDateTime gradedAt;

    @OnDeleteInverse(DeletePolicy.UNLINK)
    @JoinColumn(name = "GRADED_BY_ID")
    @ManyToOne(fetch = FetchType.LAZY)
    private User gradedBy;

    @Column(name = "FEEDBACK")
    @Lob
    private String feedback;

    @Column(name = "VERSION", nullable = false)
    @Version
    private Integer version;

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public User getGradedBy() {
        return gradedBy;
    }

    public void setGradedBy(User gradedBy) {
        this.gradedBy = gradedBy;
    }

    public LocalDateTime getGradedAt() {
        return gradedAt;
    }

    public void setGradedAt(LocalDateTime gradedAt) {
        this.gradedAt = gradedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public SubmissionStatus getStatus() {
        return status == null ? null : SubmissionStatus.fromId(status);
    }

    public void setStatus(SubmissionStatus status) {
        this.status = status == null ? null : status.getId();
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public void setAssignment(Assignment assignment) {
        this.assignment = assignment;
    }

    public User getStudent() {
        return student;
    }

    public void setStudent(User student) {
        this.student = student;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

}