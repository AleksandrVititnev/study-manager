package ru.nntu.vst.studymanager.security;

import io.jmix.core.security.CurrentAuthentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import ru.nntu.vst.studymanager.entity.User;

/** Shared application-role checks. Ownership checks remain in each service. */
@Component
public class CurrentStudyUser {
    private final CurrentAuthentication authentication;

    public CurrentStudyUser(CurrentAuthentication authentication) {
        this.authentication = authentication;
    }

    public boolean isStudent() {
        return hasRole(StudentRole.CODE);
    }

    public boolean isInstructor() {
        return hasRole(InstructorRole.CODE);
    }

    public User requireStudent() {
        return requireRole(StudentRole.CODE);
    }

    public User requireInstructor() {
        return requireRole(InstructorRole.CODE);
    }

    public User requireActiveUser() {
        if (!authentication.isSet()) {
            throw new AccessDeniedException("Active authenticated user required");
        }
        var auth = authentication.getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || !(authentication.getUser() instanceof User user) || !user.isEnabled()) {
            throw new AccessDeniedException("Active authenticated user required");
        }
        return user;
    }

    private boolean hasRole(String code) {
        try {
            requireActiveUser();
            return authentication.getAuthentication().getAuthorities().stream()
                    .anyMatch(a -> ("ROLE_" + code).equals(a.getAuthority()));
        } catch (AccessDeniedException ex) {
            return false;
        }
    }

    private User requireRole(String code) {
        User user = requireActiveUser();
        if (!hasRole(code)) throw new AccessDeniedException("Required role: " + code);
        return user;
    }
}
