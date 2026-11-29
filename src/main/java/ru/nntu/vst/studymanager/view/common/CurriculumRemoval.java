package ru.nntu.vst.studymanager.view.common;

import io.jmix.flowui.model.DataContext;
import io.jmix.core.DataManager;
import io.jmix.core.SaveContext;
import io.jmix.core.EntityStates;
import jakarta.persistence.OptimisticLockException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.Objects;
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

    /**
     * Keep the UI's recursive removal tracking, but submit only the highest removed
     * persisted nodes to DataManager. Their descendants are deleted by the existing
     * cascade policies. Sending both parent and child to EclipseLink can merge
     * a reference to a child already marked removed.
     */
    public static Set<Object> save(DataManager dataManager, EntityStates entityStates, SaveContext original) {
        Set<UUID> modules = new HashSet<>();
        Set<UUID> lessons = new HashSet<>();
        for (Object item : original.getEntitiesToRemove()) {
            if (item instanceof CourseModule module) modules.add(module.getId());
            else if (item instanceof Lesson lesson) lessons.add(lesson.getId());
        }

        SaveContext normalized = new SaveContext()
                .setDiscardSaved(original.isDiscardSaved())
                .setJoinTransaction(original.isJoinTransaction())
                .setHints(original.getHints())
                .setAccessConstraints(original.getAccessConstraints());
        for (Object item : original.getEntitiesToSave()) {
            normalized.saving(item, original.getFetchPlans().get(item));
        }
        for (Object item : original.getEntitiesToRemove()) {
            if (entityStates.isNew(item)) continue;
            if (item instanceof Lesson lesson && lesson.getModule() != null
                    && modules.contains(lesson.getModule().getId())) continue;
            if (item instanceof Assignment assignment && assignment.getLesson() != null
                    && lessons.contains(assignment.getLesson().getId())) continue;
            // Use a shallow, freshly loaded removal instance, not the detached
            // editor graph with bidirectional links to other removed entities.
            if (item instanceof CourseModule module) {
                CourseModule fresh = dataManager.load(CourseModule.class).id(module.getId())
                        .fetchPlan("_local").one();
                checkVersion(module.getVersion(), fresh.getVersion());
                normalized.removing(fresh);
            } else if (item instanceof Lesson lesson) {
                Lesson fresh = dataManager.load(Lesson.class).id(lesson.getId())
                        .fetchPlan("_local").one();
                checkVersion(lesson.getVersion(), fresh.getVersion());
                normalized.removing(fresh);
            } else if (item instanceof Assignment assignment) {
                Assignment fresh = dataManager.load(Assignment.class).id(assignment.getId())
                        .fetchPlan("_local").one();
                checkVersion(assignment.getVersion(), fresh.getVersion());
                normalized.removing(fresh);
            } else {
                normalized.removing(item);
            }
        }
        return dataManager.save(normalized);
    }

    private static void checkVersion(Integer expected, Integer actual) {
        if (!Objects.equals(expected, actual)) {
            throw new OptimisticLockException("Curriculum item changed since the editor was opened");
        }
    }
}
