package NoDam.Demo.trip.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.trip.domain.Trip;
import NoDam.Demo.trip.domain.TripMember;
import NoDam.Demo.trip.domain.TripMemberRole;
import NoDam.Demo.trip.repository.TripRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    TripSelectService 단위 test (TripRepository, TripMemberService mock)

    접근 권한은 작성자(trip.userId)가 아닌 멤버십(TripMemberService.isMember)으로 판단한다
    멤버 : userId 10, 멤버 아님 : userId 99
 */
@ExtendWith(MockitoExtension.class)
class TripSelectServiceTest {

    private static final Long TRIP_ID = 1L;
    private static final Long USER_ID = 10L;
    private static final Long OTHER_ID = 99L;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripMemberService tripMemberService;

    @InjectMocks
    private TripSelectService tripSelectService;

    private Trip createTrip(String name, LocalDate startDate) {
        return Trip.builder()
                .name(name)
                .userId(USER_ID)
                .uuid(name + "-uuid")
                .personCount(2)
                .startDate(startDate)
                .endDate(startDate.plusDays(2))
                .build();
    }

    private TripMember createMembership(Long tripId, TripMemberRole role) {
        return TripMember.builder()
                .tripId(tripId)
                .userId(USER_ID)
                .role(role)
                .build();
    }

    @Nested
    @DisplayName("내 여행 목록")
    class GetTripList {

        @Test
        @DisplayName("OWNER/MEMBER 무관하게 참여 중인 여행을 시작일 순으로 반환한다")
        void getTripListSortedByStartDate() {
            when(tripMemberService.getMyMemberships(USER_ID)).thenReturn(List.of(
                    createMembership(1L, TripMemberRole.OWNER),
                    createMembership(2L, TripMemberRole.MEMBER),
                    createMembership(3L, TripMemberRole.MEMBER)));

            Trip late = createTrip("late", LocalDate.of(2026, 3, 1));
            Trip early = createTrip("early", LocalDate.of(2026, 1, 1));
            Trip middle = createTrip("middle", LocalDate.of(2026, 2, 1));
            when(tripRepository.findAllById(List.of(1L, 2L, 3L))).thenReturn(List.of(late, early, middle));

            List<Trip> result = tripSelectService.getTripList(USER_ID);

            assertEquals(List.of(early, middle, late), result);
        }

        @Test
        @DisplayName("참여 중인 여행이 없으면 빈 목록을 반환한다")
        void getTripListEmpty() {
            when(tripMemberService.getMyMemberships(USER_ID)).thenReturn(List.of());
            when(tripRepository.findAllById(List.of())).thenReturn(List.of());

            assertTrue(tripSelectService.getTripList(USER_ID).isEmpty());
        }
    }

    @Nested
    @DisplayName("여행 단건 조회 (멤버 전용)")
    class FindById {

        @Test
        @DisplayName("여행 멤버면 여행을 반환한다")
        void findById() {
            Trip trip = createTrip("trip", LocalDate.of(2026, 1, 1));
            when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));
            when(tripMemberService.isMember(TRIP_ID, USER_ID)).thenReturn(true);

            assertSame(trip, tripSelectService.findById(TRIP_ID, USER_ID));
        }

        @Test
        @DisplayName("여행이 없으면 NOT_FOUND, 멤버십은 확인하지 않는다")
        void findByIdNotFound() {
            when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.empty());

            CustomException exception = assertThrows(CustomException.class,
                    () -> tripSelectService.findById(TRIP_ID, USER_ID));
            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
            verify(tripMemberService, never()).isMember(anyLong(), anyLong());
        }

        @Test
        @DisplayName("여행 멤버가 아니면 NOT_AUTHOR")
        void findByIdNotMember() {
            when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(createTrip("trip", LocalDate.of(2026, 1, 1))));
            when(tripMemberService.isMember(TRIP_ID, OTHER_ID)).thenReturn(false);

            CustomException exception = assertThrows(CustomException.class,
                    () -> tripSelectService.findById(TRIP_ID, OTHER_ID));
            assertEquals(ErrorCode.NOT_AUTHOR, exception.errorCode);
        }
    }

    @Nested
    @DisplayName("여행 단건 조회 (공개)")
    class FindByIdPublic {

        @Test
        @DisplayName("멤버십 확인 없이 여행을 반환한다")
        void findByIdPublic() {
            Trip trip = createTrip("trip", LocalDate.of(2026, 1, 1));
            when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));

            assertSame(trip, tripSelectService.findByIdPublic(TRIP_ID));
            verify(tripMemberService, never()).isMember(any(), any());
        }

        @Test
        @DisplayName("여행이 없으면 NOT_FOUND")
        void findByIdPublicNotFound() {
            when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.empty());

            CustomException exception = assertThrows(CustomException.class,
                    () -> tripSelectService.findByIdPublic(TRIP_ID));
            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }
    }

}
