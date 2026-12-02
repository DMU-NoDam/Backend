package NoDam.Demo.plan.domain;

import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.plan.dto.response.RouteInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    TransportPlan domain 단위 test (DB 없음)

    기본 상태 : DatePlan(1) 안의 A(1, 9:00~10:00) -> B(2)
    endTime : 출발(A의 endTime) + 소요 시간을 1시간 단위로 올림
    id는 DB가 만드는 값이라 리플렉션으로 넣는다
 */
class TransportPlanTest {

    private static final long GAP = 10_000_000_000_000_000L;

    private PlacePlan placePlanA;
    private PlacePlan placePlanB;

    @BeforeEach
    void setUp() {
        DatePlan datePlan = DatePlan.builder()
                .date(LocalDate.of(2026, 1, 1))
                .tripId(1L)
                .regionId(1L)
                .tripThemeType(TripThemeType.FOOD)
                .build();
        setId(datePlan, 1L);

        placePlanA = createPlacePlan(datePlan, 1L, GAP, LocalTime.of(10, 0));
        placePlanB = createPlacePlan(datePlan, 2L, GAP * 2, LocalTime.of(12, 0));
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("from/to place plan id, date plan id, 경로 정보를 보관한다")
        void create() {
            TransportPlan transportPlan = createTransportPlan(placePlanA, new RouteInfo(1000, 600, List.of()));

            assertEquals(1L, transportPlan.getDatePlanId());
            assertEquals(1L, transportPlan.getFromPlacePlanId());
            assertEquals(2L, transportPlan.getToPlacePlanId());
            assertEquals(1000, transportPlan.getTotalDistanceMeters());
            assertEquals(600, transportPlan.getTakeTime());
            assertEquals(LocalTime.of(10, 0), transportPlan.getStartTime());
        }

        @Test
        @DisplayName("routeInfo가 null이면 거리/소요 시간 없이 출발 시간에 끝난다")
        void createWithoutRouteInfo() {
            TransportPlan transportPlan = createTransportPlan(placePlanA, null);

            assertNull(transportPlan.getTotalDistanceMeters());
            assertNull(transportPlan.getTakeTime());
            assertEquals(LocalTime.of(10, 0), transportPlan.getEndTime());
        }
    }

    @Nested
    @DisplayName("종료 시간 계산")
    class EndTime {

        @Test
        @DisplayName("소요 시간을 더한 뒤 1시간 단위로 올림한다")
        void roundUp() {
            // 10:00 + 10분 = 10:10 -> 11:00
            TransportPlan transportPlan = createTransportPlan(placePlanA, new RouteInfo(1000, 600, List.of()));

            assertEquals(LocalTime.of(11, 0), transportPlan.getEndTime());
        }

        @Test
        @DisplayName("정각에 끝나면 올림하지 않는다")
        void exactHour() {
            // 10:00 + 60분 = 11:00
            TransportPlan transportPlan = createTransportPlan(placePlanA, new RouteInfo(5000, 3600, List.of()));

            assertEquals(LocalTime.of(11, 0), transportPlan.getEndTime());
        }

        @Test
        @DisplayName("1초라도 넘으면 다음 정각으로 올림한다")
        void oneSecondOver() {
            // 10:00 + 60분 1초 = 11:00:01 -> 12:00
            TransportPlan transportPlan = createTransportPlan(placePlanA, new RouteInfo(5000, 3601, List.of()));

            assertEquals(LocalTime.of(12, 0), transportPlan.getEndTime());
        }

        @Test
        @DisplayName("소요 시간이 null이면 출발 시간에 끝난다")
        void nullDuration() {
            TransportPlan transportPlan = createTransportPlan(placePlanA, new RouteInfo(1000, null, List.of()));

            assertEquals(LocalTime.of(10, 0), transportPlan.getEndTime());
        }

        @Test
        @DisplayName("출발 place plan의 endTime이 null이면 시작/종료 시간 모두 null이다")
        void nullStartTime() {
            PlacePlan noEndTime = createPlacePlan(placePlanA.getDatePlan(), 3L, GAP * 3, null);

            TransportPlan transportPlan = createTransportPlan(noEndTime, new RouteInfo(1000, 600, List.of()));

            assertNull(transportPlan.getStartTime());
            assertNull(transportPlan.getEndTime());
        }
    }

    @Nested
    @DisplayName("연결 끊기")
    class Detach {

        @Test
        @DisplayName("생성 직후에는 연결되어 있다")
        void attached() {
            TransportPlan transportPlan = createTransportPlan(placePlanA, null);

            assertFalse(transportPlan.getDetached());
        }

        @Test
        @DisplayName("detach : 양 끝을 함께 끊고 date plan id는 남긴다")
        void detach() {
            TransportPlan transportPlan = createTransportPlan(placePlanA, null);

            transportPlan.detach();

            assertNull(transportPlan.getFromPlacePlanId());
            assertNull(transportPlan.getToPlacePlanId());
            assertTrue(transportPlan.getDetached());
            assertEquals(1L, transportPlan.getDatePlanId());
        }
    }

    private TransportPlan createTransportPlan(PlacePlan from, RouteInfo routeInfo) {
        return TransportPlan.builder()
                .fromPlacePlan(from)
                .toPlacePlan(placePlanB)
                .routeInfo(routeInfo)
                .build();
    }

    private PlacePlan createPlacePlan(DatePlan datePlan, Long id, long orderIndex, LocalTime endTime) {
        PlacePlan placePlan = PlacePlan.builder()
                .datePlan(datePlan)
                .placeId(id * 100)
                .orderIndex(orderIndex)
                .startTime(LocalTime.of(9, 0))
                .endTime(endTime)
                .build();
        setId(placePlan, id);
        return placePlan;
    }

    private void setId(Object entity, Long id) {
        try {
            Field field = idField(entity.getClass());
            field.setAccessible(true);
            field.set(entity, id);
        } catch (Exception e) {
            throw new IllegalStateException("id 설정 실패", e);
        }
    }

    private Field idField(Class<?> type) throws NoSuchFieldException {
        try {
            return type.getDeclaredField("id");
        } catch (NoSuchFieldException e) {
            return type.getSuperclass().getDeclaredField("id");
        }
    }
}
