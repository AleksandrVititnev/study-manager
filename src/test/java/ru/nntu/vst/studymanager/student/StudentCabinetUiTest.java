package ru.nntu.vst.studymanager.student;

import ru.nntu.vst.studymanager.StudyManagerApplication;
import ru.nntu.vst.studymanager.test_support.StudyUiTestAuthenticator;
import ru.nntu.vst.studymanager.security.CurrentStudyUser;
import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

import ru.nntu.vst.studymanager.view.student.CourseCatalogView;
import ru.nntu.vst.studymanager.view.student.MyCoursesView;
import ru.nntu.vst.studymanager.view.student.CourseArchiveView;
import io.jmix.flowui.component.grid.DataGrid;
import ru.nntu.vst.studymanager.entity.Course;

@UiTest(authenticator = StudyUiTestAuthenticator.Student.class)
@SpringBootTest(classes = {StudyManagerApplication.class, FlowuiTestAssistConfiguration.class})
@ActiveProfiles("test")
class StudentCabinetUiTest {
    @Autowired ViewNavigators navigators;
    @Autowired CurrentStudyUser currentUser;

    @Test
    void studentCanOpenCatalogAndOwnCourseViews() {
        assertTrue(currentUser.isStudent());
        assertFalse(currentUser.isInstructor());

        navigators.view(UiTestUtils.getCurrentView(), CourseCatalogView.class).navigate();
        CourseCatalogView catalog = UiTestUtils.getCurrentView();
        DataGrid<Course> grid = UiTestUtils.getComponent(catalog, "coursesDataGrid");
        assertNotNull(grid.getItems());

        navigators.view(catalog, MyCoursesView.class).navigate();
        assertInstanceOf(MyCoursesView.class, UiTestUtils.getCurrentView());
        navigators.view(UiTestUtils.getCurrentView(), CourseArchiveView.class).navigate();
        assertInstanceOf(CourseArchiveView.class, UiTestUtils.getCurrentView());
    }
}
