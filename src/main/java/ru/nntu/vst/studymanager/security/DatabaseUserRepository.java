package ru.nntu.vst.studymanager.security;

import ru.nntu.vst.studymanager.entity.User;
import io.jmix.securitydata.user.AbstractDatabaseUserRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Primary
@Component("UserRepository")
public class DatabaseUserRepository extends AbstractDatabaseUserRepository<User> {

    private static final Logger log = LoggerFactory.getLogger(DatabaseUserRepository.class);

    /**
     * Fail closed for incomplete or mixed study profiles, including assignments
     * made through the standard Jmix role editor rather than StudyAccountService.
     */
    @Override
    protected Collection<? extends GrantedAuthority> createAuthorities(String username) {
        var authorities = super.createAuthorities(username);
        boolean student = authorities.contains(roleGrantedAuthorityUtils.createResourceRoleGrantedAuthority(StudentRole.CODE));
        boolean instructor = authorities.contains(roleGrantedAuthorityUtils.createResourceRoleGrantedAuthority(InstructorRole.CODE));
        boolean studentRow = authorities.contains(roleGrantedAuthorityUtils.createRowLevelRoleGrantedAuthority(StudentRowLevelRole.CODE));
        boolean instructorRow = authorities.contains(roleGrantedAuthorityUtils.createRowLevelRoleGrantedAuthority(InstructorRowLevelRole.CODE));
        boolean studyProfile = student || instructor || studentRow || instructorRow;
        if (!studyProfile) return authorities;

        boolean minimal = authorities.contains(roleGrantedAuthorityUtils.createResourceRoleGrantedAuthority(UiMinimalRole.CODE));
        // StudyAccountService permits exactly the three authorities of one profile.
        if (minimal && student == studentRow && instructor == instructorRow
                && student != instructor && authorities.stream().distinct().count() == 3) {
            return authorities;
        }
        log.warn("Invalid study role profile for user {}; withholding all authorities", username);
        return List.of();
    }

    @Override
    protected Class<User> getUserClass() {
        return User.class;
    }

    @Override
    protected void initSystemUser(final User systemUser) {
        final Collection<GrantedAuthority> authorities = getGrantedAuthoritiesBuilder()
                .addResourceRole(FullAccessRole.CODE)
                .build();
        systemUser.setAuthorities(authorities);
    }

    @Override
    protected void initAnonymousUser(final User anonymousUser) {
    }
}