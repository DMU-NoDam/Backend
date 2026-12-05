package NoDam.Demo.plan.behaviour.domain;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.plan.domain.DatePlan;
import NoDam.Demo.plan.domain.PlacePlan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/*
    FixPlaceBehaviour domain 단위 test (DB 없음)

    기본 상태 : A(1) -> B(2) -> C(3)
    - validate : 대상이 이 DatePlan에 없으면 NOT_FOUND
    - rebase   : 같은 대상의 고정 여부를 먼저 바꿨거나 대상이 먼저 삭제됐으면 CONFLICT
                 옮겨지거나 장소가 바뀐 것은 그대로 적용한다
    apply는 PlacePlan에 고정 컬럼이 생긴 뒤 구현 예정(todo)이라 test하지 않는다
    id는 DB가 만드는 값이라 리플렉션으로 넣는다
 */
class FixPlaceBehaviourTest {

    private static final long GAP = 10_000_000_000_000_000L;

    private DatePlan datePlan;

    @BeforeEach
    void setUp() {
        datePlan = DatePlan.builder()
                .date(LocalDate.of(2026, 1, 1))
                .tripId(1L)
                .regionId(1L)
                .tripThemeType(TripThemeType.FOOD)
                .build();
        ReflectionTestUtils.setField(datePlan, "id", 1L);
        datePlan.loadTransportPlans(new ArrayList<>());

        addPlacePlan(1L, GAP);
        addPlacePlan(2L, GAP * 2);
        addPlacePlan(3L, GAP * 3);
    }

    @Nested
    @DisplayName("validate")
    class Validate {

        @Test
        @DisplayName("대상이 있으면 통과한다")
        void exist() {
            assertDoesNotThrow(() -> new FixPlaceBehaviour(2L, true).validate(datePlan));
        }

        @Test
        @DisplayName("대상이 없으면 NOT_FOUND")
        void notFound() {
            CustomException exception = assertThrows(CustomException.class,
                    () -> new FixPlaceBehaviour(99L, true).validate(datePlan));
            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }
    }

    @Nested
    @DisplayName("rebase")
    class Rebase {

        @Test
        @DisplayName("선행 기록이 없으면 그대로 둔다")
        void empty() {
            assertDoesNotThrow(() -> new FixPlaceBehaviour(2L, true)
                    .rebase(datePlan, new PreviousBehaviours(List.of(), 0L)));
        }

        @Test
        @DisplayName("같은 대상의 고정 여부를 먼저 바꿨으면 CONFLICT")
        void sameFix() {
            PreviousBehaviours previous = previousBehaviours(new FixPlaceBehaviour(2L, false));

            CustomException exception = assertThrows(CustomException.class,
                    () -> new FixPlaceBehaviour(2L, true).rebase(datePlan, previous));
            assertEquals(ErrorCode.CONFLICT, exception.errorCode);
        }

        @Test
        @DisplayName("대상이 먼저 삭제됐으면 CONFLICT")
        void removed() {
            PreviousBehaviours previous = previousBehaviours(new RemovePlaceBehaviour(2L));

            CustomException exception = assertThrows(CustomException.class,
                    () -> new FixPlaceBehaviour(2L, true).rebase(datePlan, previous));
            assertEquals(ErrorCode.CONFLICT, exception.errorCode);
        }

        @Test
        @DisplayName("대상이 옮겨지거나 장소가 바뀌었으면 그대로 적용한다")
        void movedOrChanged() {
            PreviousBehaviours previous = previousBehaviours(
                    new MovePlaceBehaviour(2L, 3L, null),
                    new ChangePlaceBehaviour(2L, 500L));

            assertDoesNotThrow(() -> new FixPlaceBehaviour(2L, true).rebase(datePlan, previous));
        }

        @Test
        @DisplayName("다른 대상의 고정 / 삭제와는 충돌하지 않는다")
        void otherTarget() {
            PreviousBehaviours previous = previousBehaviours(
                    new FixPlaceBehaviour(1L, true),
                    new RemovePlaceBehaviour(3L));

            assertDoesNotThrow(() -> new FixPlaceBehaviour(2L, true).rebase(datePlan, previous));
        }
    }

    private void addPlacePlan(Long id, long orderIndex) {
        PlacePlan placePlan = PlacePlan.builder()
                .datePlan(datePlan)
                .placeId(id * 100)
                .orderIndex(orderIndex)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(10, 0))
                .build();

        ReflectionTestUtils.setField(placePlan, "id", id);
        datePlan.getPlacePlans().add(placePlan);
    }

    // 선행 behaviour들을 version 1부터 차례로 기록한다 (local version 0)
    private PreviousBehaviours previousBehaviours(Behaviour... behaviours) {
        List<BehaviourHistory> histories = new ArrayList<>();
        for (int i = 0; i < behaviours.length; i++)
            histories.add(BehaviourHistory.builder()
                    .datePlanId(1L)
                    .version(i + 1)
                    .behaviour(behaviours[i])
                    .build());

        return new PreviousBehaviours(histories, 0L);
    }
}
