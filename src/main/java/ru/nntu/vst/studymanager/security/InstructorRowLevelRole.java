package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.JpqlRowLevelPolicy;
import io.jmix.security.role.annotation.RowLevelRole;
import ru.nntu.vst.studymanager.entity.*;

@RowLevelRole(name = "Instructor: own courses and submissions", code = InstructorRowLevelRole.CODE)
public interface InstructorRowLevelRole {
    String CODE = "instructor-own-data";

    @JpqlRowLevelPolicy(entityClass = Course.class, where = "{E}.instructor.id = :current_user_id")
    void course();

    @JpqlRowLevelPolicy(entityClass = CourseModule.class, where = "{E}.course.instructor.id = :current_user_id")
    void module();

    @JpqlRowLevelPolicy(entityClass = Lesson.class, where = "{E}.module.course.instructor.id = :current_user_id")
    void lesson();

    @JpqlRowLevelPolicy(entityClass = Assignment.class, where = "{E}.lesson.module.course.instructor.id = :current_user_id")
    void assignment();

    @JpqlRowLevelPolicy(entityClass = Submission.class, where = "{E}.assigment.lesson.module.course.instructor.id = :current_user_id")
    void submission();
}
