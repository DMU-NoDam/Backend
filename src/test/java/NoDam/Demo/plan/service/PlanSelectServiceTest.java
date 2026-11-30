package NoDam.Demo.plan.service;

import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.ScheduleType;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.plan.domain.DatePlan;
import NoDam.Demo.plan.domain.PlanStatus;
import NoDam.Demo.plan.repository.DatePlanDBPort;
import NoDam.Demo.plan.repository.DatePlanRepository;
import NoDam.Demo.trip.domain.Trip;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/*
    PlanSelectService 단위 test (repository, DB port mock)

    trip id는 DB가 만드는 값이라 리플렉션으로 넣는다
    DatePlan의 planStatus는 생성 시 CREATED, 필요한 test에서 updatePlanStatus로 바꾼다
 */
@ExtendWith(MockitoExtension.class)
class PlanSelectServiceTest {

    @Mock
    private DatePlanRepository datePlanRepository;

    @Mock
    private DatePlanDBPort datePlanDBPort;

    @InjectMocks
    private PlanSelectService planSelectService;

    private Trip createTrip(Long id) {
        Trip trip = Trip.builder()
                .name("도쿄 여행")
                .userId(1L)
                .uuid("trip-uuid-" + id)
                .personCount(2)
                .scheduleType(ScheduleType.LOOSE)
                .priceType(PriceType.NORMAL)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 1, 3))
                .build();
        ReflectionTestUtils.setField(trip, "id", id);
        return trip;
    }

    private DatePlan createDatePlan(Long tripId, PlanStatus planStatus) {
        DatePlan datePlan = DatePlan.builder()
                .date(LocalDate.of(2026, 1, 1))
                .tripId(tripId)
                .regionId(1L)
                .tripThemeType(TripThemeType.FOOD)
                .build();
        datePlan.updatePlanStatus(planStatus);
        return datePlan;
    }

    @Nested
    @DisplayName("trip별 DatePlan 조회")
    class FindAllByTrip {

        @Test
        @DisplayName("DatePlan을 tripId 기준으로 trip에 묶는다")
        void groupByTrip() {
            Trip tripA = createTrip(1L);
            Trip tripB = createTrip(2L);
            DatePlan a1 = createDatePlan(1L, PlanStatus.CREATED);
            DatePlan a2 = createDatePlan(1L, PlanStatus.CREATED);
            DatePlan b1 = createDatePlan(2L, PlanStatus.CREATED);
            when(datePlanRepository.findAllByTripIdIn(List.of(1L, 2L))).thenReturn(List.of(a1, b1, a2));

            Map<Trip, List<DatePlan>> result = planSelectService.findAllByTrip(List.of(tripA, tripB));

            assertEquals(2, result.size());
            assertEquals(List.of(a1, a2), result.get(tripA));
            assertEquals(List.of(b1), result.get(tripB));
        }

        @Test
        @DisplayName("DatePlan이 없는 trip도 빈 list를 value로 가진다")
        void emptyListForTripWithoutDatePlan() {
            Trip tripA = createTrip(1L);
            Trip tripB = createTrip(2L);
            DatePlan a1 = createDatePlan(1L, PlanStatus.CREATED);
            when(datePlanRepository.findAllByTripIdIn(List.of(1L, 2L))).thenReturn(List.of(a1));

            Map<Trip, List<DatePlan>> result = planSelectService.findAllByTrip(List.of(tripA, tripB));

            assertTrue(result.containsKey(tripB));
            assertTrue(result.get(tripB).isEmpty());
        }
    }

    @Nested
    @DisplayName("여러 trip 상태 조회")
    class GetTripStatusList {

        @Test
        @DisplayName("모든 DatePlan이 AI_PLANNED 이상이면 true, 하나라도 미만이면 false")
        void statusByTrip() {
            Trip readyTrip = createTrip(1L);
            Trip notReadyTrip = createTrip(2L);
            DatePlan ready1 = createDatePlan(1L, PlanStatus.AI_PLANNED);
            DatePlan ready2 = createDatePlan(1L, PlanStatus.TRANSPORT_PLANNED);
            DatePlan notReady1 = createDatePlan(2L, PlanStatus.EDIT);
            DatePlan notReady2 = createDatePlan(2L, PlanStatus.FIXED_PLANNED);
            when(datePlanRepository.findAllByTripIdIn(List.of(1L, 2L)))
                    .thenReturn(List.of(ready1, ready2, notReady1, notReady2));

            Map<Trip, Boolean> result = planSelectService.getTripStatus(List.of(readyTrip, notReadyTrip));

            assertTrue(result.get(readyTrip));
            assertFalse(result.get(notReadyTrip));
        }

        @Test
        @DisplayName("DatePlan이 없는 trip은 일정 생성 전이므로 false")
        void falseWhenNoDatePlan() {
            Trip trip = createTrip(1L);
            when(datePlanRepository.findAllByTripIdIn(List.of(1L))).thenReturn(List.of());

            Map<Trip, Boolean> result = planSelectService.getTripStatus(List.of(trip));

            assertSame(Boolean.FALSE, result.get(trip));
        }
    }

    @Nested
    @DisplayName("단일 trip 상태 조회")
    class GetTripStatusSingle {

        @Test
        @DisplayName("모든 DatePlan이 AI_PLANNED 이상이면 true")
        void trueWhenAllReady() {
            Trip trip = createTrip(1L);
            when(datePlanDBPort.datePlans(1L)).thenReturn(List.of(
                    createDatePlan(1L, PlanStatus.AI_PLANNED),
                    createDatePlan(1L, PlanStatus.EDIT)));

            assertTrue(planSelectService.getTripStatus(trip));
        }

        @Test
        @DisplayName("하나라도 AI_PLANNED 미만이면 false")
        void falseWhenAnyNotReady() {
            Trip trip = createTrip(1L);
            when(datePlanDBPort.datePlans(1L)).thenReturn(List.of(
                    createDatePlan(1L, PlanStatus.AI_PLANNED),
                    createDatePlan(1L, PlanStatus.CREATED)));

            assertFalse(planSelectService.getTripStatus(trip));
        }

        @Test
        @DisplayName("DatePlan이 없으면 false")
        void falseWhenEmpty() {
            Trip trip = createTrip(1L);
            when(datePlanDBPort.datePlans(1L)).thenReturn(List.of());

            assertFalse(planSelectService.getTripStatus(trip));
        }
    }

}
