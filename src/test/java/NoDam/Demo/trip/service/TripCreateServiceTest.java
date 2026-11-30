package NoDam.Demo.trip.service;

import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.ScheduleType;
import NoDam.Demo.trip.domain.Trip;
import NoDam.Demo.trip.domain.TripMemberRole;
import NoDam.Demo.trip.dto.request.TripCreateDto;
import NoDam.Demo.trip.repository.TripRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    TripCreateService 단위 test (TripRepository, TripMemberService, TransactionTemplate mock)

    TransactionTemplate은 callback을 그대로 실행하도록 stub 한다
    uuid unique 제약 위반(DataIntegrityViolationException) 시 멱등성 처리를 확인한다
 */
@ExtendWith(MockitoExtension.class)
class TripCreateServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long SAVED_TRIP_ID = 1L;
    private static final String UUID = "11111111-2222-3333-4444-555555555555";
    private static final List<String> REGION_CODES = List.of("jp-tokyo", "jp-osaka");

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripMemberService tripMemberService;

    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private TripCreateService tripCreateService;

    private TripCreateDto createRequest() {
        return new TripCreateDto("도쿄 여행", UUID, 3, ScheduleType.TIGHT, PriceType.NORMAL,
                "2026-01-01", "2026-01-03");
    }

    private void runTransactionCallback() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    private void setId(Trip trip, Long id) {
        try {
            Field field = Trip.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(trip, id);
        } catch (Exception e) {
            throw new IllegalStateException("id 설정 실패", e);
        }
    }

    @Nested
    @DisplayName("신규 생성")
    class Create {

        @Test
        @DisplayName("요청값으로 Trip을 만들어 저장한다 (scheduleType은 요청과 무관하게 LOOSE)")
        void createTrip() {
            when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> {
                Trip trip = invocation.getArgument(0);
                setId(trip, SAVED_TRIP_ID);
                return trip;
            });
            runTransactionCallback();

            Trip result = tripCreateService.createTrip(USER_ID, createRequest(), REGION_CODES);

            ArgumentCaptor<Trip> captor = ArgumentCaptor.forClass(Trip.class);
            verify(tripRepository).save(captor.capture());
            Trip saved = captor.getValue();
            assertSame(saved, result);
            assertEquals("도쿄 여행", saved.getName());
            assertEquals(USER_ID, saved.getUserId());
            assertEquals(UUID, saved.getUuid());
            assertEquals(3, saved.getPersonCount());
            assertEquals(ScheduleType.LOOSE, saved.getScheduleType());
            assertEquals(PriceType.NORMAL, saved.getPriceType());
            assertEquals(LocalDate.of(2026, 1, 1), saved.getStartDate());
            assertEquals(LocalDate.of(2026, 1, 3), saved.getEndDate());
            assertEquals(REGION_CODES, saved.getRegionCodes());
        }

        @Test
        @DisplayName("저장된 여행의 id로 생성자를 OWNER 멤버로 등록한다")
        void createTripRegistersOwner() {
            when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> {
                Trip trip = invocation.getArgument(0);
                setId(trip, SAVED_TRIP_ID);
                return trip;
            });
            runTransactionCallback();

            tripCreateService.createTrip(USER_ID, createRequest(), REGION_CODES);

            verify(tripMemberService).addMember(SAVED_TRIP_ID, USER_ID, TripMemberRole.OWNER);
        }
    }

    @Nested
    @DisplayName("멱등성 (uuid unique 제약)")
    class Idempotent {

        @Test
        @DisplayName("같은 uuid로 이미 생성된 여행이 있으면 기존 여행을 반환하고 OWNER를 다시 등록하지 않는다")
        void createTripDuplicateUuid() {
            Trip existing = Trip.builder()
                    .name("도쿄 여행")
                    .userId(USER_ID)
                    .uuid(UUID)
                    .personCount(3)
                    .startDate(LocalDate.of(2026, 1, 1))
                    .endDate(LocalDate.of(2026, 1, 3))
                    .build();
            when(tripRepository.save(any(Trip.class)))
                    .thenThrow(new DataIntegrityViolationException("uk_trip_uuid"));
            when(tripRepository.findByUuid(UUID)).thenReturn(Optional.of(existing));
            runTransactionCallback();

            Trip result = tripCreateService.createTrip(USER_ID, createRequest(), REGION_CODES);

            assertSame(existing, result);
            verify(tripMemberService, never()).addMember(anyLong(), anyLong(), any());
        }

        @Test
        @DisplayName("uuid로도 여행을 찾지 못하면 원래 예외를 다시 던진다")
        void createTripOtherIntegrityViolation() {
            DataIntegrityViolationException original = new DataIntegrityViolationException("other constraint");
            when(tripRepository.save(any(Trip.class))).thenThrow(original);
            when(tripRepository.findByUuid(UUID)).thenReturn(Optional.empty());
            runTransactionCallback();

            DataIntegrityViolationException exception = assertThrows(DataIntegrityViolationException.class,
                    () -> tripCreateService.createTrip(USER_ID, createRequest(), REGION_CODES));
            assertSame(original, exception);
        }
    }

}
