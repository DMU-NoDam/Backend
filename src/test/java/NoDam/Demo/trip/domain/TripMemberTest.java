package NoDam.Demo.trip.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    TripMember domain 단위 test (DB 없음)

    joinedAt은 @PrePersist에서 채워지므로 DB 없이 생성하면 null이다
 */
class TripMemberTest {

    private TripMember createMember(TripMemberRole role) {
        return TripMember.builder()
                .tripId(1L)
                .userId(10L)
                .role(role)
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("입력값을 그대로 가진다")
        void fields() {
            TripMember member = createMember(TripMemberRole.MEMBER);

            assertEquals(1L, member.getTripId());
            assertEquals(10L, member.getUserId());
            assertEquals(TripMemberRole.MEMBER, member.getRole());
            assertNull(member.getJoinedAt());
        }
    }

    @Nested
    @DisplayName("OWNER 여부")
    class Owner {

        @Test
        @DisplayName("OWNER면 true")
        void owner() {
            assertTrue(createMember(TripMemberRole.OWNER).isOwner());
        }

        @Test
        @DisplayName("MEMBER면 false")
        void member() {
            assertFalse(createMember(TripMemberRole.MEMBER).isOwner());
        }
    }

    @Nested
    @DisplayName("OWNER 위임")
    class Promote {

        @Test
        @DisplayName("MEMBER를 OWNER로 올린다")
        void promoteMember() {
            TripMember member = createMember(TripMemberRole.MEMBER);

            member.promoteToOwner();

            assertEquals(TripMemberRole.OWNER, member.getRole());
            assertTrue(member.isOwner());
        }

        @Test
        @DisplayName("이미 OWNER여도 OWNER로 유지된다")
        void promoteOwner() {
            TripMember member = createMember(TripMemberRole.OWNER);

            member.promoteToOwner();

            assertEquals(TripMemberRole.OWNER, member.getRole());
        }
    }

}
