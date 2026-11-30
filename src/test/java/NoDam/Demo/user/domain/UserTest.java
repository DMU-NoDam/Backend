package NoDam.Demo.user.domain;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    User domain 단위 test (DB 없음)

    생성 시 oAuthProvider, oAuthId 중 하나라도 비어 있으면 CONFLICT 예외
    role 미지정 시 USER, update는 빈 이름을 무시한다
 */
class UserTest {

    private User createUser(String name) {
        return User.builder()
                .name(name)
                .oAuthProvider("kakao")
                .oAuthId("kakao-1234")
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("role이 null이면 USER로 생성된다")
        void defaultRole() {
            User user = createUser("홍길동");

            assertEquals(UserRole.USER, user.getRole());
        }

        @Test
        @DisplayName("role을 지정하면 그대로 생성된다")
        void givenRole() {
            User user = User.builder()
                    .name("관리자")
                    .role(UserRole.ADMIN)
                    .oAuthProvider("google")
                    .oAuthId("google-1")
                    .build();

            assertEquals(UserRole.ADMIN, user.getRole());
        }

        @Test
        @DisplayName("oAuthProvider가 null이면 CONFLICT 예외가 발생한다")
        void nullProvider() {
            CustomException e = assertThrows(CustomException.class, () -> User.builder()
                    .name("홍길동")
                    .oAuthId("kakao-1234")
                    .build());

            assertEquals(ErrorCode.CONFLICT, e.errorCode);
        }

        @Test
        @DisplayName("oAuthId가 빈 문자열이면 CONFLICT 예외가 발생한다")
        void emptyOAuthId() {
            CustomException e = assertThrows(CustomException.class, () -> User.builder()
                    .name("홍길동")
                    .oAuthProvider("kakao")
                    .oAuthId("")
                    .build());

            assertEquals(ErrorCode.CONFLICT, e.errorCode);
        }

        @Test
        @DisplayName("정상 생성된 사용자는 OAuth 사용자이다")
        void isOAuthUser() {
            User user = createUser("홍길동");

            assertTrue(user.isOAuthUser());
        }
    }

    @Nested
    @DisplayName("수정")
    class Update {

        @Test
        @DisplayName("새 이름이 주어지면 변경된다")
        void updateName() {
            User user = createUser("홍길동");

            user.update("김철수");

            assertEquals("김철수", user.getName());
        }

        @Test
        @DisplayName("이름이 null이면 변경되지 않는다")
        void nullName() {
            User user = createUser("홍길동");

            user.update(null);

            assertEquals("홍길동", user.getName());
        }

        @Test
        @DisplayName("이름이 빈 문자열이면 변경되지 않는다")
        void emptyName() {
            User user = createUser("홍길동");

            user.update("");

            assertEquals("홍길동", user.getName());
        }
    }
}
