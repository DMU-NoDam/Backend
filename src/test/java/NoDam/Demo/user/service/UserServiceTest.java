package NoDam.Demo.user.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.user.domain.User;
import NoDam.Demo.user.dto.request.UpdateUserInfoDto;
import NoDam.Demo.user.oauth.OAuthUserInfo;
import NoDam.Demo.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    UserService 단위 test (TransactionTemplate, UserRepository, ApplicationEventPublisher mock)

    TransactionTemplate.execute는 전달받은 callback을 그대로 실행하도록 stub 한다
    OAuth 사용자 : provider "kakao", oAuthId "kakao-1234"
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String PROVIDER = "kakao";
    private static final String OAUTH_ID = "kakao-1234";

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserService userService;

    private User createUser(String name) {
        return User.builder()
                .name(name)
                .oAuthProvider(PROVIDER)
                .oAuthId(OAUTH_ID)
                .build();
    }

    private OAuthUserInfo createOAuthUserInfo() {
        return OAuthUserInfo.builder()
                .oAuthProvider(PROVIDER)
                .oAuthId(OAUTH_ID)
                .name("홍길동")
                .build();
    }

    @SuppressWarnings("unchecked")
    private void stubTransactionTemplateToRunCallback() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<User> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @Nested
    @DisplayName("OAuth 로그인")
    class LoginWithOAuth {

        @Test
        @DisplayName("이미 가입된 사용자면 조회된 사용자를 그대로 반환하고 저장하지 않는다")
        void existingUser() {
            User existing = createUser("홍길동");
            when(userRepository.findByOAuthIdAndProvider(OAUTH_ID, PROVIDER)).thenReturn(Optional.of(existing));

            User result = userService.loginWithOAuth(createOAuthUserInfo());

            assertSame(existing, result);
            verify(transactionTemplate, never()).execute(any());
            verify(userRepository, never()).save(any(User.class));
        }

        @Test
        @DisplayName("가입되지 않은 사용자면 새로 저장 후 반환한다")
        void registerNewUser() {
            when(userRepository.findByOAuthIdAndProvider(OAUTH_ID, PROVIDER)).thenReturn(Optional.empty());
            stubTransactionTemplateToRunCallback();
            when(userRepository.findByOAuthIdAndProviderWithLock(OAUTH_ID, PROVIDER)).thenReturn(Optional.empty());
            when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

            User result = userService.loginWithOAuth(createOAuthUserInfo());

            assertEquals("홍길동", result.getName());
            assertEquals(PROVIDER, result.getOAuthProvider());
            assertEquals(OAUTH_ID, result.getOAuthId());
            verify(userRepository).save(any(User.class));
        }

        @Test
        @DisplayName("lock 조회 시점에 이미 가입된 사용자가 있으면 CONFLICT 예외가 발생하고 저장하지 않는다")
        void conflictWhileRegister() {
            when(userRepository.findByOAuthIdAndProvider(OAUTH_ID, PROVIDER)).thenReturn(Optional.empty());
            stubTransactionTemplateToRunCallback();
            when(userRepository.findByOAuthIdAndProviderWithLock(OAUTH_ID, PROVIDER))
                    .thenReturn(Optional.of(createUser("먼저 가입한 사용자")));

            CustomException e = assertThrows(CustomException.class,
                    () -> userService.loginWithOAuth(createOAuthUserInfo()));

            assertEquals(ErrorCode.CONFLICT, e.errorCode);
            verify(userRepository, never()).save(any(User.class));
        }
    }

    @Nested
    @DisplayName("사용자 정보 수정")
    class UpdateUserInfo {

        @Test
        @DisplayName("이름을 변경한 뒤 저장한다")
        void updateName() {
            User user = createUser("홍길동");
            UpdateUserInfoDto dto = new UpdateUserInfoDto();
            dto.setName("김철수");
            when(userRepository.save(user)).thenReturn(user);

            User result = userService.updateUserInfo(user, dto);

            assertEquals("김철수", result.getName());
            verify(userRepository).save(user);
        }

        @Test
        @DisplayName("이름이 비어 있으면 기존 이름을 유지한 채 저장한다")
        void emptyName() {
            User user = createUser("홍길동");
            UpdateUserInfoDto dto = new UpdateUserInfoDto();
            dto.setName("");
            when(userRepository.save(user)).thenReturn(user);

            User result = userService.updateUserInfo(user, dto);

            assertEquals("홍길동", result.getName());
        }
    }

    @Nested
    @DisplayName("여러 사용자 조회")
    class FindUsers {

        @Test
        @DisplayName("getUsers는 id 목록으로 조회한 결과를 반환한다")
        void getUsers() {
            List<Long> ids = List.of(1L, 2L);
            List<User> users = List.of(createUser("A"), createUser("B"));
            when(userRepository.findAllById(ids)).thenReturn(users);

            List<User> result = userService.getUsers(ids);

            assertSame(users, result);
        }

        @Test
        @DisplayName("findAllByIds는 id 목록으로 조회한 결과를 반환한다")
        void findAllByIds() {
            List<Long> ids = List.of(3L);
            List<User> users = List.of(createUser("C"));
            when(userRepository.findAllById(ids)).thenReturn(users);

            List<User> result = userService.findAllByIds(ids);

            assertSame(users, result);
        }
    }
}
