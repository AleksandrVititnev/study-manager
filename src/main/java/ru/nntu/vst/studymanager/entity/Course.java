package ru.nntu.vst.studymanager.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDelete;
import io.jmix.core.metamodel.annotation.Composition;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

@JmixEntity
@Table(name = "COURSE", indexes = {
        @Index(name = "IDX_COURSE_CATEGORY", columnList = "CATEGORY_ID"),
        @Index(name = "IDX_COURSE_INSTRUCTOR", columnList = "INSTRUCTOR_ID"),
        @Index(name = "IDX_COURSE_STATUS", columnList = "STATUS")
})
@Entity
public class Course {
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @Version
    @Column(name = "VERSION")
    private Integer version;

    @NotNull
    @InstanceName
    @Column(name = "TITLE", nullable = false)
    private String title;

    @Lob
    @Column(name = "DESCRIPTION", nullable = false)
    private String description;

    @Column(name = "DIFFICULTY_LEVEL", nullable = false)
    private String difficultyLevel;

    @Column(name = "STATUS", nullable = false)
    private String status;

    @Column(name = "CREATED_AT", nullable = false)
    @NotNull
    private LocalDateTime createdAt;

    @NotNull
    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "INSTRUCTOR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User instructor;

    @OnDeleteInverse(DeletePolicy.CASCADE)
    @JoinColumn(name = "CATEGORY_ID", nullable = false)
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private CourseCategory category;

    @Composition
    @OnDelete(DeletePolicy.CASCADE)
    @OneToMany(mappedBy = "course")
    @OrderBy("orderNumber ASC")
    private List<CourseModule> modules = new ArrayList<>();

    public List<CourseModule> getModules() {
        return modules;
    }

    public void setModules(List<CourseModule> modules) {
        this.modules = modules;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public CourseCategory getCategory() {
        return category;
    }

    public void setCategory(CourseCategory category) {
        this.category = category;
    }

    public void setInstructor(User instructor) {
        this.instructor = instructor;
    }

    public User getInstructor() {
        return instructor;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public CourseStatus getStatus() {
        return status == null ? null : CourseStatus.fromId(status);
    }

    public void setStatus(CourseStatus status) {
        this.status = status == null ? null : status.getId();
    }

    public DifficultyLevel getDifficultyLevel() {
        return difficultyLevel == null ? null : DifficultyLevel.fromId(difficultyLevel);
    }

    public void setDifficultyLevel(DifficultyLevel difficultyLevel) {
        this.difficultyLevel = difficultyLevel == null ? null : difficultyLevel.getId();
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