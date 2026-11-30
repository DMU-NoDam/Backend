package NoDam.Demo.trip.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.memo.service.MemoService;
import NoDam.Demo.plan.domain.DatePlan;
import NoDam.Demo.plan.repository.DatePlanDBPort;
import NoDam.Demo.trip.domain.Trip;
import NoDam.Demo.trip.dto.request.TripCreateDto;
import NoDam.Demo.trip.dto.request.TripCreateFacadeRequestDto;
import NoDam.Demo.trip.dto.request.TripUpdateDto;
import NoDam.Demo.trip.dto.response.TripInfoDto;
import NoDam.Demo.trip.repository.UserFixedTripRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    TripFacadeService 단위 test (domain service, port, repository, TransactionTemplate mock)

    facade는 흐름만 책임지므로 "어떤 domain service를 어떤 순서/인자로 호출하는지"를 검증한다
    TransactionTemplate은 callback을 그대로 실행하도록 stub 한다
    OWNER : userId 10, tripId 1
 */
@ExtendWith(MockitoExtension.class)
class TripFacadeServiceTest {

    private static final Long TRIP_ID = 1L;
    private static final Long USER_ID = 10L;

    @Mock
    private TripCreateService tripCreateService;

    @Mock
    private TripRequestService tripRequestService;

    @Mock
    private TripFixedService tripFixedService;

    @Mock
    private TripSelectService tripSelectService;

    @Mock
    private TripDeleteService tripDeleteService;

    @Mock
    private TripMemberService tripMemberService;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private DatePlanDBPort datePlanDBPort;

    @Mock
    private TripInvitationService tripInvitationService;

    @Mock
    private UserFixedTripRepository userFixedTripRepository;

    @Mock
    private MemoService memoService;

    @InjectMocks
    private TripFacadeService tripFacadeService;

    private Trip createTrip() {
        Trip trip = Trip.builder()
                .name("도쿄 여행")
                .userId(USER_ID)
                .uuid("uuid-1")
                .personCount(2)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 1, 3))
                .isFixed(false)
                .regionCodes(List.of("jp-tokyo"))
                .build();
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        return trip;
    }

    private DatePlan datePlanWithTheme(TripThemeType themeType) {
        DatePlan datePlan = mock(DatePlan.class);
        when(datePlan.getTripThemeType()).thenReturn(themeType);
        return datePlan;
    }

    private void runTransactionCallback() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @Nested
    @DisplayName("여행 생성")
    class Create {

        @Test
        @DisplayName("createTrip : trip 생성 후 생성된 tripId로 요청 스냅샷(TripRequest)을 저장한다")
        void createTrip() {
            Trip trip = createTrip();
            TripCreateDto tripDto = new TripCreateDto();
            List<String> regions = List.of("jp-tokyo");
            TripCreateFacadeRequestDto request = new TripCreateFacadeRequestDto();
            request.setTrip(tripDto);
            request.setRegion(regions);
            when(tripCreateService.createTrip(USER_ID, tripDto, regions)).thenReturn(trip);

            Trip result = tripFacadeService.createTrip(USER_ID, request);

            assertSame(trip, result);
            InOrder order = inOrder(tripCreateService, tripRequestService);
            order.verify(tripCreateService).createTrip(USER_ID, tripDto, regions);
            order.verify(tripRequestService).create(TRIP_ID, request);
        }
    }

    @Nested
    @DisplayName("여행 조회")
    class Select {

        @Test
        @DisplayName("getTripList : 조회된 trip 목록을 TripInfoDto로 변환한다")
        void getTripList() {
            when(tripSelectService.getTripList(USER_ID)).thenReturn(List.of(createTrip()));

            List<TripInfoDto> result = tripFacadeService.getTripList(USER_ID);

            assertEquals(1, result.size());
            assertEquals(TRIP_ID, result.get(0).getId());
            assertEquals("도쿄 여행", result.get(0).getName());
            assertEquals("2026-01-01", result.get(0).getStartDate());
        }

        @Test
        @DisplayName("getTrip : 권한 확인이 포함된 findById 결과를 변환한다")
        void getTrip() {
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(createTrip());

            TripInfoDto result = tripFacadeService.getTrip(USER_ID, TRIP_ID);

            assertEquals(TRIP_ID, result.getId());
            assertEquals(List.of("jp-tokyo"), result.getRegionCodes());
        }

        @Test
        @DisplayName("getTodayTrip : 오늘 여행이 없으면 빈 Optional")
        void getTodayTripEmpty() {
            when(tripFixedService.getTodayTrip(USER_ID)).thenReturn(Optional.empty());

            assertTrue(tripFacadeService.getTodayTrip(USER_ID).isEmpty());
        }

        @Test
        @DisplayName("getTodayTrip : 오늘 여행이 있으면 TripInfoDto로 감싸 반환한다")
        void getTodayTrip() {
            when(tripFixedService.getTodayTrip(USER_ID)).thenReturn(Optional.of(createTrip()));

            Optional<TripInfoDto> result = tripFacadeService.getTodayTrip(USER_ID);

            assertTrue(result.isPresent());
            assertEquals(TRIP_ID, result.get().getId());
        }
    }

    @Nested
    @DisplayName("여행 수정")
    class Update {

        @Test
        @DisplayName("updateTripFixed : 권한 확인 후 fixed 변경을 위임한다")
        void updateTripFixed() {
            Trip trip = createTrip();
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(trip);
            when(tripFixedService.updateTripFixed(USER_ID, trip, true)).thenReturn(trip);

            Trip result = tripFacadeService.updateTripFixed(USER_ID, TRIP_ID, true);

            assertSame(trip, result);
            verify(tripFixedService).updateTripFixed(USER_ID, trip, true);
        }

        @Test
        @DisplayName("updateTripTheme : 선택한 theme이 아닌 DatePlan만 삭제한다")
        void updateTripTheme() {
            Trip trip = createTrip();
            DatePlan food = datePlanWithTheme(TripThemeType.FOOD);
            DatePlan healing = datePlanWithTheme(TripThemeType.HEALING);
            DatePlan landmark = datePlanWithTheme(TripThemeType.LANDMARK);
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(trip);
            when(tripFixedService.updateTripTheme(trip, TripThemeType.FOOD)).thenReturn(trip);
            when(datePlanDBPort.datePlans(TRIP_ID)).thenReturn(List.of(food, healing, landmark));

            Trip result = tripFacadeService.updateTripTheme(USER_ID, TRIP_ID, TripThemeType.FOOD);

            assertSame(trip, result);
            verify(datePlanDBPort).deleteDatePlans(List.of(healing, landmark));
        }

        @Test
        @DisplayName("updateTripInfo : 요청의 name, personCount를 그대로 전달한다")
        void updateTripInfo() {
            Trip trip = createTrip();
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(trip);
            when(tripFixedService.updateTripInfo(trip, "오사카 여행", 3)).thenReturn(trip);

            Trip result = tripFacadeService.updateTripInfo(USER_ID, TRIP_ID, new TripUpdateDto("오사카 여행", 3));

            assertSame(trip, result);
        }
    }

    @Nested
    @DisplayName("여행 삭제")
    class Delete {

        @Test
        @DisplayName("deleteTrip : OWNER면 연관 데이터를 정리한 뒤 마지막에 trip을 삭제한다")
        void deleteTrip() {
            Trip trip = createTrip();
            List<DatePlan> datePlans = List.of(mock(DatePlan.class));
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(trip);
            when(datePlanDBPort.datePlans(TRIP_ID)).thenReturn(datePlans);
            runTransactionCallback();

            tripFacadeService.deleteTrip(USER_ID, TRIP_ID);

            InOrder order = inOrder(tripMemberService, datePlanDBPort, tripRequestService,
                    tripInvitationService, userFixedTripRepository, memoService, tripDeleteService);
            order.verify(tripMemberService).requireOwner(TRIP_ID, USER_ID);
            order.verify(datePlanDBPort).deleteDatePlans(datePlans);
            order.verify(tripRequestService).deleteByTripId(TRIP_ID);
            order.verify(tripMemberService).deleteAllByTripId(TRIP_ID);
            order.verify(tripInvitationService).deleteAllByTripId(TRIP_ID);
            order.verify(userFixedTripRepository).deleteAllByTrip(trip);
            order.verify(memoService).deleteAllByTripId(TRIP_ID);
            order.verify(tripDeleteService).deleteTrip(trip);
        }

        @Test
        @DisplayName("deleteTrip : OWNER가 아니면 NOT_AUTHOR, transaction을 열지 않는다")
        void deleteTripNotOwner() {
            when(tripSelectService.findById(TRIP_ID, USER_ID)).thenReturn(createTrip());
            doThrow(new CustomException(ErrorCode.NOT_AUTHOR))
                    .when(tripMemberService).requireOwner(TRIP_ID, USER_ID);

            CustomException exception = assertThrows(CustomException.class,
                    () -> tripFacadeService.deleteTrip(USER_ID, TRIP_ID));

            assertEquals(ErrorCode.NOT_AUTHOR, exception.errorCode);
            verify(transactionTemplate, never()).execute(any());
            verify(tripDeleteService, never()).deleteTrip(any());
        }
    }

}
