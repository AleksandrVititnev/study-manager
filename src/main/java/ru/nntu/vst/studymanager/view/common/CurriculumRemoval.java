package ru.nntu.vst.studymanager.view.common;

import io.jmix.flowui.model.DataContext;
import ru.nntu.vst.studymanager.entity.Assignment;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.entity.Lesson;
import java.util.ArrayList;

/** Registers removal of a loaded composition tree from its leaves upwards. */
public final class CurriculumRemoval {
    private CurriculumRemoval() {}

    public static void remove(DataContext context, CourseModule module) {
        for (Lesson lesson : new ArrayList<>(module.getLessons())) {
            remove(context, lesson);
        }
        context.remove(module);
    }

    public static void remove(DataContext context, Lesson lesson) {
        for (Assignment assignment : new ArrayList<>(lesson.getAssignments())) {
            remove(context, assignment);
        }
        context.remove(lesson);
    }

    public static void remove(DataContext context, Assignment assignment) {
        context.remove(assignment);
    }
}
