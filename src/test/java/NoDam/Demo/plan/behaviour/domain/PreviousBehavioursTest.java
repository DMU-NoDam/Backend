package NoDam.Demo.plan.behaviour.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/*
    PreviousBehaviours domain 단위 test (DB 없음)

    client version(localVersion) 이후 ~ db version 까지의 기록을 version 오름차순으로 보관한다
    기록이 비어 있으면 latestVersion = localVersion
    (localVersion, latestVersion] 범위에 빠진 version이 있으면 예외
    behaviour는 내용이 필요 없어 mock으로 둔다
 */
class PreviousBehavioursTest {

    private static final Long DATE_PLAN_ID = 1L;

    private BehaviourHistory history(long version, Behaviour behaviour) {
        return BehaviourHistory.builder()
                .datePlanId(DATE_PLAN_ID)
                .version(version)
                .behaviour(behaviour)
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("기록이 없으면 비어 있고 latestVersion은 localVersion이다")
        void empty() {
            PreviousBehaviours previousBehaviours = new PreviousBehaviours(List.of(), 5L);

            assertTrue(previousBehaviours.isEmpty());
            assertEquals(5L, previousBehaviours.getLatestVersion());
            assertTrue(previousBehaviours.behaviours().isEmpty());
        }

        @Test
        @DisplayName("latestVersion은 가장 큰 version이다")
        void latestVersion() {
            PreviousBehaviours previousBehaviours = new PreviousBehaviours(
                    List.of(history(4L, mock(Behaviour.class)), history(5L, mock(Behaviour.class))), 3L);

            assertFalse(previousBehaviours.isEmpty());
            assertEquals(5L, previousBehaviours.getLatestVersion());
        }

        @Test
        @DisplayName("순서가 섞여 들어와도 version 오름차순으로 behaviour를 돌려준다")
        void sortByVersion() {
            Behaviour first = mock(Behaviour.class);
            Behaviour second = mock(Behaviour.class);
            Behaviour third = mock(Behaviour.class);

            PreviousBehaviours previousBehaviours = new PreviousBehaviours(
                    List.of(history(3L, third), history(1L, first), history(2L, second)), 0L);

            List<Behaviour> behaviours = previousBehaviours.behaviours();
            assertEquals(3, behaviours.size());
            assertSame(first, behaviours.get(0));
            assertSame(second, behaviours.get(1));
            assertSame(third, behaviours.get(2));
        }
    }

    @Nested
    @DisplayName("누락 검증")
    class Validate {

        @Test
        @DisplayName("중간 version이 빠지면 예외")
        void missingVersion() {
            // (0, 3] 에는 1, 2, 3 이 있어야 하지만 2가 빠짐
            List<BehaviourHistory> histories = List.of(
                    history(1L, mock(Behaviour.class)), history(3L, mock(Behaviour.class)));

            assertThrows(RuntimeException.class, () -> new PreviousBehaviours(histories, 0L));
        }

        @Test
        @DisplayName("localVersion 바로 다음 version이 빠지면 예외")
        void missingFirstVersion() {
            // (0, 3] 에 2, 3만 있음
            List<BehaviourHistory> histories = List.of(
                    history(2L, mock(Behaviour.class)), history(3L, mock(Behaviour.class)));

            assertThrows(RuntimeException.class, () -> new PreviousBehaviours(histories, 0L));
        }
    }
}
