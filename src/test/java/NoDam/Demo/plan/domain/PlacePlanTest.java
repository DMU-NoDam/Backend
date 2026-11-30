package NoDam.Demo.plan.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/*
    PlacePlan domain 단위 test (DB 없음)

    생성 : Plan(부모)의 시작/종료 시간과 PlacePlan 고유 값(placeId, orderIndex)을 보관한다
    update : placeId, orderIndex 변경
 */
class PlacePlanTest {

    private static final long GAP = 10_000_000_000_000_000L;
    private static final LocalTime START_TIME = LocalTime.of(10, 0);
    private static final LocalTime END_TIME = LocalTime.of(11, 30);

    private PlacePlan createPlacePlan(Long placeId, Long orderIndex) {
        return PlacePlan.builder()
                .startTime(START_TIME)
                .endTime(END_TIME)
                .placeId(placeId)
                .orderIndex(orderIndex)
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("시간, 장소, 순서를 그대로 보관한다")
        void create() {
            PlacePlan placePlan = createPlacePlan(100L, GAP);

            assertEquals(START_TIME, placePlan.getStartTime());
            assertEquals(END_TIME, placePlan.getEndTime());
            assertEquals(100L, placePlan.getPlaceId());
            assertEquals(GAP, placePlan.getOrderIndex());
            assertNull(placePlan.getDatePlan());
        }

        @Test
        @DisplayName("장소 없이(placeId null) 생성할 수 있다")
        void createWithoutPlace() {
            PlacePlan placePlan = createPlacePlan(null, GAP);

            assertNull(placePlan.getPlaceId());
        }
    }

    @Nested
    @DisplayName("변경")
    class Update {

        @Test
        @DisplayName("updatePlaceId : 장소를 변경한다")
        void updatePlaceId() {
            PlacePlan placePlan = createPlacePlan(100L, GAP);

            placePlan.updatePlaceId(200L);

            assertEquals(200L, placePlan.getPlaceId());
        }

        @Test
        @DisplayName("updateOrderIndex : 두 순서 사이 중간값으로 변경할 수 있다")
        void updateOrderIndex() {
            PlacePlan placePlan = createPlacePlan(100L, GAP);
            long middle = GAP + (2 * GAP - GAP) / 2;

            placePlan.updateOrderIndex(middle);

            assertEquals(middle, placePlan.getOrderIndex());
        }
    }
}
