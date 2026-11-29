package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.JpqlRowLevelPolicy;
import io.jmix.security.role.annotation.RowLevelRole;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.entity.Enrollment;

@RowLevelRole(name = "Student: own enrollments and available courses", code = StudentRowLevelRole.CODE)
public interface StudentRowLevelRole {
    String CODE = "student-own-data";

    @JpqlRowLevelPolicy(entityClass = Enrollment.class, where = "{E}.student.id = :current_user_id")
    void enrollment();

    @JpqlRowLevelPolicy(entityClass = Course.class, where = "{E}.status = 'PUBLISHED' or exists (select en.id from Enrollment en where en.course.id = {E}.id and en.student.id = :current_user_id)")
    void course();
}
