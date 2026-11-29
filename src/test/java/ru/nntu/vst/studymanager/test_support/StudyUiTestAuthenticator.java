package ru.nntu.vst.studymanager.test_support;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.testassist.UiTestAuthenticator;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import org.springframework.context.ApplicationContext;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.service.StudyAccountService;
import java.util.UUID;

/** Creates an isolated, persisted account before the Jmix test UI is initialized. */
public abstract class StudyUiTestAuthenticator implements UiTestAuthenticator {
    private String username;

    protected abstract StudyAccountService.Profile profile();

    @Override
    public void setupAuthentication(ApplicationContext context) {
        var authenticator = context.getBean(SystemAuthenticator.class);
        var dataManager = context.getBean(UnconstrainedDataManager.class);
        username = "ui-test-" + UUID.randomUUID();
        authenticator.begin("admin");
        try {
            User user = dataManager.create(User.class);
            user.setUsername(username);
            user.setFirstName("UI test");
            user.setActive(true);
            user = dataManager.save(user);
            var result = context.getBean(StudyAccountService.class).assignProfile(user.getId(), profile());
            if (result != StudyAccountService.Result.SAVED) {
                throw new IllegalStateException("Cannot assign test roles: " + result);
            }
        } finally {
            authenticator.end();
        }
        authenticator.begin(username);
    }

    @Override
    public void removeAuthentication(ApplicationContext context) {
        var authenticator = context.getBean(SystemAuthenticator.class);
        authenticator.end();
        authenticator.begin("admin");
        try {
            removeAccount(context.getBean(UnconstrainedDataManager.class), username);
        } finally {
            authenticator.end();
        }
    }

    public static void removeAccount(UnconstrainedDataManager dataManager, String username) {
        if (username == null) return;
        dataManager.load(RoleAssignmentEntity.class)
                .query("select r from sec_RoleAssignmentEntity r where r.username = :username")
                .parameter("username", username).list().forEach(r -> dataManager.remove(r));
        dataManager.load(User.class)
                .query("select u from User u where u.username = :username")
                .parameter("username", username).list().forEach(u -> dataManager.remove(u));
    }

    public static class Student extends StudyUiTestAuthenticator {
        @Override protected StudyAccountService.Profile profile() {
            return StudyAccountService.Profile.STUDENT;
        }
    }

    public static class Instructor extends StudyUiTestAuthenticator {
        @Override protected StudyAccountService.Profile profile() {
            return StudyAccountService.Profile.INSTRUCTOR;
        }
    }
}
