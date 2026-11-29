package ru.nntu.vst.studymanager.service;

import io.jmix.core.Metadata;
import org.springframework.stereotype.Service;
import ru.nntu.vst.studymanager.entity.Course;
import ru.nntu.vst.studymanager.entity.CourseModule;
import ru.nntu.vst.studymanager.entity.Lesson;

import java.util.ArrayList;
import java.util.List;

@Service
public class CourseCurriculumService {
    public static final int MAX_COUNT = 20;

    private final Metadata metadata;

    public CourseCurriculumService(Metadata metadata) {
        this.metadata = metadata;
    }

    /**
     * Builds an unsaved curriculum. The caller owns persistence.
     */
    public List<CourseModule> generate(Course course, int firstNumber,
                                       int moduleCount, int lessonCount,
                                       String modulePrefix, String lessonPrefix,
                                       String moduleDescription) {
        if (firstNumber < 1 || moduleCount < 1 || moduleCount > MAX_COUNT
                || lessonCount < 1 || lessonCount > MAX_COUNT) {
            throw new IllegalArgumentException("Invalid curriculum size or starting number");
        }

        List<CourseModule> modules = new ArrayList<>();
        for (int i = 0; i < moduleCount; i++) {
            int number = firstNumber + i;
            CourseModule module = metadata.create(CourseModule.class);
            module.setCourse(course);
            module.setOrderNumber(number);
            module.setTitle(modulePrefix + " " + number);
            module.setDescription(moduleDescription);

            List<Lesson> lessons = new ArrayList<>();
            for (int j = 1; j <= lessonCount; j++) {
                Lesson lesson = metadata.create(Lesson.class);
                lesson.setModule(module);
                lesson.setOrderNumber(j);
                lesson.setTitle(lessonPrefix + " " + number + "." + j);
                lessons.add(lesson);
            }
            module.setLessons(lessons);
            modules.add(module);
        }
        return modules;
    }
}
