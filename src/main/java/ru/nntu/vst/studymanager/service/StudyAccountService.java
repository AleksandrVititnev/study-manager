package ru.nntu.vst.studymanager.service;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import io.jmix.security.role.assignment.RoleAssignmentRoleType;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nntu.vst.studymanager.entity.User;
import ru.nntu.vst.studymanager.security.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class StudyAccountService {
    public enum Profile { STUDENT, INSTRUCTOR }
    public enum Result { SAVED, ALREADY_ASSIGNED, CONFLICTING_ROLES, USERNAME_EXISTS, INVALID_INPUT }
    private final UnconstrainedDataManager dataManager;
    private final CurrentStudyUser currentUser;
    private final CurrentAuthentication authentication;
    private final PasswordEncoder passwordEncoder;

    public StudyAccountService(UnconstrainedDataManager dataManager, CurrentStudyUser currentUser,
                               CurrentAuthentication authentication, PasswordEncoder passwordEncoder) {
        this.dataManager = dataManager;
        this.currentUser = currentUser;
        this.authentication = authentication;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean isAdministrator() {
        try {
            currentUser.requireActiveUser();
            return authentication.getAuthentication().getAuthorities().stream()
                    .anyMatch(a -> ("ROLE_" + FullAccessRole.CODE).equals(a.getAuthority()));
        } catch (AccessDeniedException ex) {
            return false;
        }
    }

    @Transactional
    public Result assignProfile(UUID userId, Profile profile) {
        if (!isAdministrator()) throw new AccessDeniedException("Administrator required");
        User target = dataManager.load(User.class).id(userId)
                .lockMode(LockModeType.PESSIMISTIC_WRITE).one();
        return assign(target, profile);
    }

    private Result assign(User target, Profile profile) {
        String resource = profile == Profile.STUDENT ? StudentRole.CODE : InstructorRole.CODE;
        String row = profile == Profile.STUDENT ? StudentRowLevelRole.CODE : InstructorRowLevelRole.CODE;
        var existing = dataManager.load(RoleAssignmentEntity.class)
                .query("select r from sec_RoleAssignmentEntity r where r.username = :username")
                .parameter("username", target.getUsername()).list();
        // Never implicitly replace permissions or combine the two study profiles.
        if (existing.stream().anyMatch(r -> !((resource.equals(r.getRoleCode()) || UiMinimalRole.CODE.equals(r.getRoleCode()))
                && RoleAssignmentRoleType.RESOURCE.equals(r.getRoleType()))
                && !(row.equals(r.getRoleCode()) && RoleAssignmentRoleType.ROW_LEVEL.equals(r.getRoleType())))) {
            return Result.CONFLICTING_ROLES;
        }
        boolean changed = false;
        for (String code : new String[]{resource, UiMinimalRole.CODE, row}) {
            String type = code.equals(row) ? RoleAssignmentRoleType.ROW_LEVEL : RoleAssignmentRoleType.RESOURCE;
            if (existing.stream().noneMatch(r -> code.equals(r.getRoleCode()) && type.equals(r.getRoleType()))) {
                RoleAssignmentEntity assignment = dataManager.create(RoleAssignmentEntity.class);
                assignment.setUsername(target.getUsername());
                assignment.setRoleCode(code);
                assignment.setRoleType(type);
                dataManager.save(assignment);
                changed = true;
            }
        }
        return changed ? Result.SAVED : Result.ALREADY_ASSIGNED;
    }

    @Transactional
    public Result createStudent(String username, String firstName, String lastName, String password) {
        currentUser.requireInstructor();
        if (username == null || !username.matches("[a-zA-Z0-9_.-]{3,100}")
                || firstName == null || firstName.isBlank() || firstName.length() > 255
                || lastName == null || lastName.length() > 255
                || password == null || password.length() < 8 || password.length() > 64
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return Result.INVALID_INPUT;
        }
        if (dataManager.loadValue("select count(u) from User u where lower(u.username) = :username", Long.class)
                .parameter("username", username.toLowerCase(java.util.Locale.ROOT)).one() > 0) {
            return Result.USERNAME_EXISTS;
        }
        User student = dataManager.create(User.class);
        student.setUsername(username);
        student.setFirstName(firstName.strip());
        student.setLastName(lastName.strip());
        student.setPassword(passwordEncoder.encode(password));
        student.setActive(true);
        student.setRegisteredAt(LocalDateTime.now());
        student.setPasswordChangeRequired(true);
        student = dataManager.save(student);
        return assign(student, Profile.STUDENT);
    }
}
