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
@Table(name = "ENROLLMENT", indexes = {
        @Index(name = "IDX_ENROLLMENT_UNQ", columnList = "STUDENT_ID, COURSE_ID", unique = true),
        @Index(name = "IDX_ENROLLMENT_STUDENT_ID", columnList = "STUDENT_ID"),
        @Index(name = "IDX_ENROLLMENT_COURSE_ID", columnList = "COURSE_ID"),
        @Index(name = "IDX_ENROLLMENT_STATUS", columnList = "STATUS")
})
@Entity
public class Enrollment {
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @NotNull
    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "STUDENT_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User student;

    @NotNull
    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "COURSE_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Course course;

    @NotNull
    @Column(name = "ENROLLED_AT", nullable = false)
    private LocalDateTime enrolledAt;

    @NotNull
    @Column(name = "STATUS", nullable = false)
    private String status;

    @Column(name = "VERSION", nullable = false)
    @Version
    private Integer version;

    @Column(name = "COMPLETED_AT")
    private LocalDateTime completedAt;

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public EnrollmentStatus getStatus() {
        return status == null ? null : EnrollmentStatus.fromId(status);
    }

    public void setStatus(EnrollmentStatus status) {
        this.status = status == null ? null : status.getId();
    }

    public LocalDateTime getEnrolledAt() {
        return enrolledAt;
    }

    public void setEnrolledAt(LocalDateTime enrolledAt) {
        this.enrolledAt = enrolledAt;
    }

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = course;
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