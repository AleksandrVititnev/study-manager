package ru.nntu.vst.studymanager.test_support;

import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.testassist.UiTestAuthenticator;
import org.springframework.context.ApplicationContext;

/** Authenticates the real administrator before Jmix initializes the test UI. */
public class AdminUiTestAuthenticator implements UiTestAuthenticator {

    @Override
    public void setupAuthentication(ApplicationContext context) {
        context.getBean(SystemAuthenticator.class).begin("admin");
    }

    @Override
    public void removeAuthentication(ApplicationContext context) {
        context.getBean(SystemAuthenticator.class).end();
    }
}
