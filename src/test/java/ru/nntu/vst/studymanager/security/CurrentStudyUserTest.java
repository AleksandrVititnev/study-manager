package ru.nntu.vst.studymanager.security;

import io.jmix.core.security.CurrentAuthentication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.nntu.vst.studymanager.entity.User;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CurrentStudyUserTest {
    private CurrentAuthentication authentication;
    private CurrentStudyUser currentUser;
    private User user;

    @BeforeEach
    void setUp() {
        authentication = mock(CurrentAuthentication.class);
        currentUser = new CurrentStudyUser(authentication);
        user = new User();
        user.setActive(true);
    }

    private void authenticate(String... roles) {
        when(authentication.isSet()).thenReturn(true);
        var authorities = Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        when(authentication.getAuthentication()).thenReturn(
                new UsernamePasswordAuthenticationToken(user, null, authorities));
        when(authentication.getUser()).thenReturn(user);
    }

    @Test
    void studentCannotUseInstructorOperations() {
        authenticate(StudentRole.CODE);
        assertSame(user, currentUser.requireStudent());
        assertFalse(currentUser.isInstructor());
        assertThrows(AccessDeniedException.class, currentUser::requireInstructor);
    }

    @Test
    void instructorCannotUseStudentOperations() {
        authenticate(InstructorRole.CODE);
        assertSame(user, currentUser.requireInstructor());
        assertFalse(currentUser.isStudent());
        assertThrows(AccessDeniedException.class, currentUser::requireStudent);
    }

    @Test
    void bothRolesAreRecognized() {
        authenticate(StudentRole.CODE, InstructorRole.CODE);
        assertTrue(currentUser.isStudent());
        assertTrue(currentUser.isInstructor());
    }

    @Test
    void disabledUserIsDenied() {
        authenticate(StudentRole.CODE, InstructorRole.CODE);
        user.setActive(false);
        assertFalse(currentUser.isStudent());
        assertFalse(currentUser.isInstructor());
        assertThrows(AccessDeniedException.class, currentUser::requireStudent);
        assertThrows(AccessDeniedException.class, currentUser::requireInstructor);
    }

    @Test
    void userWithoutRequiredRoleIsDenied() {
        authenticate(FullAccessRole.CODE);
        assertFalse(currentUser.isStudent());
        assertFalse(currentUser.isInstructor());
        assertThrows(AccessDeniedException.class, currentUser::requireStudent);
        assertThrows(AccessDeniedException.class, currentUser::requireInstructor);
    }

    @Test
    void missingAuthenticationIsDenied() {
        when(authentication.isSet()).thenReturn(false);
        when(authentication.getAuthentication()).thenThrow(new IllegalStateException("No authentication"));
        assertFalse(currentUser.isStudent());
        assertThrows(AccessDeniedException.class, currentUser::requireActiveUser);
        verify(authentication, never()).getAuthentication();
    }
}
