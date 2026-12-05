package NoDam.Demo.plan.behaviour.domain;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.plan.domain.DatePlan;
import NoDam.Demo.plan.domain.PlacePlan;
import NoDam.Demo.plan.domain.TransportPlan;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    ChangePlaceBehaviour domain 단위 test (DB 없음)

    기본 상태 : A(1, place 100) -> B(2, place 200) -> C(3, place 300)
    - validate : 대상이 이 DatePlan에 없으면 NOT_FOUND
    - apply    : 자리(orderIndex)는 그대로 두고 placeId만 바꾸며, 앞뒤 transport를 끊는다
    - rebase   : 같은 대상의 장소를 먼저 바꿨거나 대상이 먼저 삭제됐으면 CONFLICT
                 대상이 옮겨진 것은 자리만 바뀌므로 그대로 적용한다
    id는 DB가 만드는 값이라 리플렉션으로 넣는다
 */
class ChangePlaceBehaviourTest {

    private static final long GAP = 10_000_000_000_000_000L;

    private DatePlan datePlan;
    private PlacePlan placePlanA;
    private PlacePlan placePlanB;
    private PlacePlan placePlanC;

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

        placePlanA = addPlacePlan(1L, GAP);
        placePlanB = addPlacePlan(2L, GAP * 2);
        placePlanC = addPlacePlan(3L, GAP * 3);
    }

    @Nested
    @DisplayName("validate")
    class Validate {

        @Test
        @DisplayName("대상이 있으면 통과한다")
        void exist() {
            assertDoesNotThrow(() -> new ChangePlaceBehaviour(2L, 500L).validate(datePlan));
        }

        @Test
        @DisplayName("대상이 없으면 NOT_FOUND")
        void notFound() {
            CustomException exception = assertThrows(CustomException.class,
                    () -> new ChangePlaceBehaviour(99L, 500L).validate(datePlan));
            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }
    }

    @Nested
    @DisplayName("apply")
    class Apply {

        @Test
        @DisplayName("placeId만 바꾸고 자리는 그대로 둔다")
        void changePlaceId() {
            DatePlan result = new ChangePlaceBehaviour(2L, 500L).apply(datePlan);

            assertSame(datePlan, result);
            assertEquals(500L, placePlanB.getPlaceId());
            assertEquals(GAP * 2, placePlanB.getOrderIndex());
            assertEquals(List.of(1L, 2L, 3L), placePlanIds(datePlan.orderdPlacePlans()));
        }

        @Test
        @DisplayName("다른 place plan의 placeId는 바뀌지 않는다")
        void othersUntouched() {
            new ChangePlaceBehaviour(2L, 500L).apply(datePlan);

            assertEquals(100L, placePlanA.getPlaceId());
            assertEquals(300L, placePlanC.getPlaceId());
        }

        @Test
        @DisplayName("대상의 앞뒤 transport가 끊긴다")
        void detachTransport() {
            TransportPlan transportAB = addTransportPlan(placePlanA, placePlanB);
            TransportPlan transportBC = addTransportPlan(placePlanB, placePlanC);

            new ChangePlaceBehaviour(2L, 500L).apply(datePlan);

            assertTrue(transportAB.getDetached());
            assertTrue(transportBC.getDetached());
        }
    }

    @Nested
    @DisplayName("rebase")
    class Rebase {

        @Test
        @DisplayName("선행 기록이 없으면 그대로 둔다")
        void empty() {
            assertDoesNotThrow(() -> new ChangePlaceBehaviour(2L, 500L)
                    .rebase(datePlan, new PreviousBehaviours(List.of(), 0L)));
        }

        @Test
        @DisplayName("같은 대상의 장소를 먼저 바꿨으면 CONFLICT")
        void sameChange() {
            PreviousBehaviours previous = previousBehaviours(new ChangePlaceBehaviour(2L, 600L));

            CustomException exception = assertThrows(CustomException.class,
                    () -> new ChangePlaceBehaviour(2L, 500L).rebase(datePlan, previous));
            assertEquals(ErrorCode.CONFLICT, exception.errorCode);
        }

        @Test
        @DisplayName("대상이 먼저 삭제됐으면 CONFLICT")
        void removed() {
            PreviousBehaviours previous = previousBehaviours(new RemovePlaceBehaviour(2L));

            CustomException exception = assertThrows(CustomException.class,
                    () -> new ChangePlaceBehaviour(2L, 500L).rebase(datePlan, previous));
            assertEquals(ErrorCode.CONFLICT, exception.errorCode);
        }

        @Test
        @DisplayName("대상이 먼저 옮겨졌으면 그대로 적용한다")
        void moved() {
            PreviousBehaviours previous = previousBehaviours(new MovePlaceBehaviour(2L, 3L, null));

            assertDoesNotThrow(() -> new ChangePlaceBehaviour(2L, 500L).rebase(datePlan, previous));
        }

        @Test
        @DisplayName("다른 대상의 변경 / 삭제와는 충돌하지 않는다")
        void otherTarget() {
            PreviousBehaviours previous = previousBehaviours(
                    new ChangePlaceBehaviour(1L, 600L),
                    new RemovePlaceBehaviour(3L));

            assertDoesNotThrow(() -> new ChangePlaceBehaviour(2L, 500L).rebase(datePlan, previous));
        }
    }

    private PlacePlan addPlacePlan(Long id, long orderIndex) {
        PlacePlan placePlan = PlacePlan.builder()
                .datePlan(datePlan)
                .placeId(id * 100)
                .orderIndex(orderIndex)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(10, 0))
                .build();

        ReflectionTestUtils.setField(placePlan, "id", id);
        datePlan.getPlacePlans().add(placePlan);

        return placePlan;
    }

    private TransportPlan addTransportPlan(PlacePlan from, PlacePlan to) {
        TransportPlan transportPlan = TransportPlan.builder()
                .fromPlacePlan(from)
                .toPlacePlan(to)
                .routeInfo(null)
                .build();

        datePlan.getTransportPlans().add(transportPlan);

        return transportPlan;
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

    private List<Long> placePlanIds(List<PlacePlan> placePlans) {
        List<Long> ids = new ArrayList<>();
        for (PlacePlan placePlan : placePlans)
            ids.add(placePlan.getId());

        return ids;
    }
}
