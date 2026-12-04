package io.github.jhipster.sample.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.jhipster.sample.IntegrationTest;
import io.github.jhipster.sample.domain.PersistentToken;
import io.github.jhipster.sample.domain.User;
import io.github.jhipster.sample.repository.PersistentTokenRepository;
import io.github.jhipster.sample.repository.UserRepository;
import io.github.jhipster.sample.security.AuthoritiesConstants;
import io.github.jhipster.sample.service.dto.AdminUserDTO;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.auditing.AuditingHandler;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.security.RandomUtil;

/**
 * Integration tests for {@link UserService}.
 */
@IntegrationTest
@Transactional
class UserServiceIT {

    private static final String DEFAULT_LOGIN = "johndoe_service";

    private static final String DEFAULT_EMAIL = "johndoe_service@localhost";

    private static final String DEFAULT_FIRSTNAME = "john";

    private static final String DEFAULT_LASTNAME = "doe";

    @Autowired
    private CacheManager cacheManager;

    private static final String DEFAULT_IMAGEURL = "https://placehold.co/50x50";

    private static final String DEFAULT_LANGKEY = "dummy";

    @Autowired
    private PersistentTokenRepository persistentTokenRepository;

    @Autowired
    private SessionRegistry sessionRegistry;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private AuditingHandler auditingHandler;

    @MockitoBean
    private DateTimeProvider dateTimeProvider;

    private User user;

    private Long numberOfUsers;

    @BeforeEach
    void init() {
        numberOfUsers = userRepository.count();
        user = new User();
        user.setLogin(DEFAULT_LOGIN);
        user.setPassword(RandomStringUtils.insecure().nextAlphanumeric(60));
        user.setActivated(true);
        user.setEmail(DEFAULT_EMAIL);
        user.setFirstName(DEFAULT_FIRSTNAME);
        user.setLastName(DEFAULT_LASTNAME);
        user.setImageUrl(DEFAULT_IMAGEURL);
        user.setLangKey(DEFAULT_LANGKEY);

        when(dateTimeProvider.getNow()).thenReturn(Optional.of(LocalDateTime.now()));
        auditingHandler.setDateTimeProvider(dateTimeProvider);
    }

    @AfterEach
    void cleanupAndCheck() {
        cacheManager
            .getCacheNames()
            .stream()
            .map(cacheName -> this.cacheManager.getCache(cacheName))
            .filter(Objects::nonNull)
            .forEach(Cache::clear);
        persistentTokenRepository.deleteAll();
        userService.deleteUser(DEFAULT_LOGIN);
        assertThat(userRepository.count()).isEqualTo(numberOfUsers);
        numberOfUsers = null;
    }

    @Test
    @Transactional
    void testRemoveOldPersistentTokens() {
        userRepository.saveAndFlush(user);
        int existingCount = persistentTokenRepository.findByUser(user).size();
        LocalDate today = LocalDate.now();
        generateUserToken(user, "1111-1111", today);
        generateUserToken(user, "2222-2222", today.minusDays(32));
        assertThat(persistentTokenRepository.findByUser(user)).hasSize(existingCount + 2);
        userService.removeOldPersistentTokens();
        assertThat(persistentTokenRepository.findByUser(user)).hasSize(existingCount + 1);
    }

    @Test
    @Transactional
    void assertThatResetPasswordRemovesThePersistentTokens() {
        user.setActivated(true);
        user.setResetDate(Instant.now().minus(2, ChronoUnit.HOURS));
        user.setResetKey(RandomUtil.generateResetKey());
        userRepository.saveAndFlush(user);
        generateUserToken(user, "1111-1111", LocalDate.now());

        assertThat(userService.completePasswordReset("johndoe2", user.getResetKey())).isPresent();

        assertThat(persistentTokenRepository.findByUser(user)).isEmpty();
    }

    @Test
    @Transactional
    void assertThatDeactivatingAUserRemovesThePersistentTokens() {
        user.setActivated(true);
        userRepository.saveAndFlush(user);
        generateUserToken(user, "1111-1111", LocalDate.now());
        AdminUserDTO userDTO = new AdminUserDTO(user);

        userDTO.setActivated(true);
        assertThat(userService.updateUser(userDTO)).isPresent();
        assertThat(persistentTokenRepository.findByUser(user)).hasSize(1);

        userDTO.setActivated(false);
        assertThat(userService.updateUser(userDTO)).isPresent();
        assertThat(persistentTokenRepository.findByUser(user)).isEmpty();
    }

    @Test
    @Transactional
    void assertThatDeletingAUserRemovesThePersistentTokens() {
        userRepository.saveAndFlush(user);
        generateUserToken(user, "1111-1111", LocalDate.now());

        userService.deleteUser(user.getLogin());

        assertThat(persistentTokenRepository.findById("1111-1111")).isEmpty();
    }

    @Test
    @Transactional
    void assertThatResetPasswordExpiresTheSessions() {
        user.setActivated(true);
        user.setResetDate(Instant.now().minus(2, ChronoUnit.HOURS));
        user.setResetKey(RandomUtil.generateResetKey());
        userRepository.saveAndFlush(user);
        SessionInformation session = registerSession(user.getLogin(), "reset-password-session");

        assertThat(userService.completePasswordReset("johndoe2", user.getResetKey())).isPresent();

        assertThat(session.isExpired()).isTrue();
        sessionRegistry.removeSessionInformation(session.getSessionId());
    }

    @Test
    @Transactional
    void assertThatDeactivatingAUserExpiresTheSessions() {
        user.setActivated(true);
        userRepository.saveAndFlush(user);
        SessionInformation session = registerSession(user.getLogin(), "deactivate-session");
        AdminUserDTO userDTO = new AdminUserDTO(user);

        userDTO.setFirstName("changed");
        assertThat(userService.updateUser(userDTO)).isPresent();
        assertThat(session.isExpired()).isFalse();

        userDTO.setActivated(false);
        assertThat(userService.updateUser(userDTO)).isPresent();
        assertThat(session.isExpired()).isTrue();
        sessionRegistry.removeSessionInformation(session.getSessionId());
    }

    @Test
    @Transactional
    void assertThatChangingTheAuthoritiesOfAUserExpiresTheSessions() {
        user.setActivated(true);
        userRepository.saveAndFlush(user);
        SessionInformation session = registerSession(user.getLogin(), "authorities-session");
        AdminUserDTO userDTO = new AdminUserDTO(user);

        userDTO.setAuthorities(Set.of(AuthoritiesConstants.ADMIN));
        assertThat(userService.updateUser(userDTO)).isPresent();

        assertThat(session.isExpired()).isTrue();
        sessionRegistry.removeSessionInformation(session.getSessionId());
    }

    @Test
    @Transactional
    void assertThatDeletingAUserExpiresTheSessions() {
        userRepository.saveAndFlush(user);
        SessionInformation session = registerSession(user.getLogin(), "delete-session");
        SessionInformation otherUserSession = registerSession("other-user", "other-user-session");

        userService.deleteUser(user.getLogin());

        assertThat(session.isExpired()).isTrue();
        assertThat(otherUserSession.isExpired()).isFalse();
        sessionRegistry.removeSessionInformation(session.getSessionId());
        sessionRegistry.removeSessionInformation(otherUserSession.getSessionId());
    }

    private SessionInformation registerSession(String login, String sessionId) {
        sessionRegistry.registerNewSession(
            sessionId,
            org.springframework.security.core.userdetails.User.withUsername(login).password("password").build()
        );
        return sessionRegistry.getSessionInformation(sessionId);
    }

    @Test
    @Transactional
    void assertThatUserMustExistToResetPassword() {
        userRepository.saveAndFlush(user);
        Optional<User> maybeUser = userService.requestPasswordReset("invalid.login@localhost");
        assertThat(maybeUser).isNotPresent();

        maybeUser = userService.requestPasswordReset(user.getEmail());
        assertThat(maybeUser).isPresent();
        assertThat(maybeUser.orElse(null).getEmail()).isEqualTo(user.getEmail());
        assertThat(maybeUser.orElse(null).getResetDate()).isNotNull();
        assertThat(maybeUser.orElse(null).getResetKey()).isNotNull();
    }

    @Test
    @Transactional
    void assertThatOnlyActivatedUserCanRequestPasswordReset() {
        user.setActivated(false);
        userRepository.saveAndFlush(user);

        Optional<User> maybeUser = userService.requestPasswordReset(user.getLogin());
        assertThat(maybeUser).isNotPresent();
        userRepository.delete(user);
    }

    @Test
    @Transactional
    void assertThatResetKeyMustNotBeOlderThan24Hours() {
        Instant daysAgo = Instant.now().minus(25, ChronoUnit.HOURS);
        String resetKey = RandomUtil.generateResetKey();
        user.setActivated(true);
        user.setResetDate(daysAgo);
        user.setResetKey(resetKey);
        userRepository.saveAndFlush(user);

        Optional<User> maybeUser = userService.completePasswordReset("johndoe2", user.getResetKey());
        assertThat(maybeUser).isNotPresent();
        userRepository.delete(user);
    }

    @Test
    @Transactional
    void assertThatResetKeyMustBeValid() {
        Instant daysAgo = Instant.now().minus(25, ChronoUnit.HOURS);
        user.setActivated(true);
        user.setResetDate(daysAgo);
        user.setResetKey("1234");
        userRepository.saveAndFlush(user);

        Optional<User> maybeUser = userService.completePasswordReset("johndoe2", user.getResetKey());
        assertThat(maybeUser).isNotPresent();
        userRepository.delete(user);
    }

    @Test
    @Transactional
    void assertThatUserCanResetPassword() {
        String oldPassword = user.getPassword();
        Instant daysAgo = Instant.now().minus(2, ChronoUnit.HOURS);
        String resetKey = RandomUtil.generateResetKey();
        user.setActivated(true);
        user.setResetDate(daysAgo);
        user.setResetKey(resetKey);
        userRepository.saveAndFlush(user);

        Optional<User> maybeUser = userService.completePasswordReset("johndoe2", user.getResetKey());
        assertThat(maybeUser).isPresent();
        assertThat(maybeUser.orElse(null).getResetDate()).isNull();
        assertThat(maybeUser.orElse(null).getResetKey()).isNull();
        assertThat(maybeUser.orElse(null).getPassword()).isNotEqualTo(oldPassword);

        userRepository.delete(user);
    }

    private void generateUserToken(User user, String tokenSeries, LocalDate tokenDate) {
        PersistentToken token = new PersistentToken();
        token.setSeries(tokenSeries);
        token.setUser(user);
        token.setTokenValue(tokenSeries + "-data");
        token.setTokenDate(tokenDate);
        token.setIpAddress("127.0.0.1");
        token.setUserAgent("Test agent");
        persistentTokenRepository.saveAndFlush(token);
    }
}
