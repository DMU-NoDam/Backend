package NoDam.Demo.plan.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    PlanStatus 단위 test (DB 없음)

    순서 : CREATED -> FIXED_PLANNED -> AI_PLANNED -> TRANSPORT_PLANNED -> EDIT
    enum 선언 순서(ordinal)가 곧 진행 순서이므로, 순서가 바뀌면 이 test가 깨진다
 */
class PlanStatusTest {

    @Nested
    @DisplayName("순서 비교")
    class Compare {

        @Test
        @DisplayName("isBefore : 앞선 상태일 때만 true, 같은 상태는 false")
        void isBefore() {
            assertTrue(PlanStatus.CREATED.isBefore(PlanStatus.FIXED_PLANNED));
            assertTrue(PlanStatus.AI_PLANNED.isBefore(PlanStatus.EDIT));
            assertFalse(PlanStatus.AI_PLANNED.isBefore(PlanStatus.AI_PLANNED));
            assertFalse(PlanStatus.EDIT.isBefore(PlanStatus.CREATED));
        }

        @Test
        @DisplayName("isAfterOrEqual : 같거나 뒤의 상태면 true")
        void isAfterOrEqual() {
            assertTrue(PlanStatus.AI_PLANNED.isAfterOrEqual(PlanStatus.AI_PLANNED));
            assertTrue(PlanStatus.TRANSPORT_PLANNED.isAfterOrEqual(PlanStatus.AI_PLANNED));
            assertFalse(PlanStatus.FIXED_PLANNED.isAfterOrEqual(PlanStatus.AI_PLANNED));
        }
    }

    @Nested
    @DisplayName("준비 여부")
    class Ready {

        @Test
        @DisplayName("AI_PLANNED 이상이면 준비됨")
        void readyFromAiPlanned() {
            assertTrue(PlanStatus.AI_PLANNED.isReady());
            assertTrue(PlanStatus.TRANSPORT_PLANNED.isReady());
            assertTrue(PlanStatus.EDIT.isReady());
        }

        @Test
        @DisplayName("AI_PLANNED 미만이면 준비 안 됨")
        void notReadyBeforeAiPlanned() {
            assertFalse(PlanStatus.CREATED.isReady());
            assertFalse(PlanStatus.FIXED_PLANNED.isReady());
        }
    }

    @Nested
    @DisplayName("가장 뒤처진 상태")
    class Lowest {

        @Test
        @DisplayName("여러 상태 중 가장 앞선(뒤처진) 상태를 반환한다")
        void lowest() {
            List<PlanStatus> statuses = List.of(PlanStatus.EDIT, PlanStatus.FIXED_PLANNED, PlanStatus.AI_PLANNED);

            assertEquals(PlanStatus.FIXED_PLANNED, PlanStatus.lowest(statuses));
        }

        @Test
        @DisplayName("하나뿐이면 그 상태를 반환한다")
        void single() {
            assertEquals(PlanStatus.TRANSPORT_PLANNED, PlanStatus.lowest(List.of(PlanStatus.TRANSPORT_PLANNED)));
        }

        @Test
        @DisplayName("빈 목록이면 null")
        void empty() {
            assertNull(PlanStatus.lowest(List.of()));
        }
    }

}
