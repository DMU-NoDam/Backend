package NoDam.Demo.trip.domain;

import NoDam.Demo.flight.service.AirportCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    TripRequest domain 단위 test (DB 없음)

    생성 : null 목록은 빈 목록으로 바뀌고, 변환 결과(place id)는 비어 있어야 한다
    updateConvertedPlaces : 2번 작업(google/code -> place 변환) 결과 반영
 */
class TripRequestTest {

    private static final Long TRIP_ID = 1L;
    private static final LocalDateTime DEPART_TIME = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime ARRIVE_TIME = LocalDateTime.of(2026, 12, 1, 11, 30);

    private TripRequest createRequest(List<String> regionCodes, List<String> selectedPlaceGoogleIds) {
        return TripRequest.builder()
                .tripId(TRIP_ID)
                .regionCodes(regionCodes)
                .selectedPlaceGoogleIds(selectedPlaceGoogleIds)
                .hotelGoogleId("hotel-google-id")
                .departAirportCode(AirportCode.ICN)
                .departTime(DEPART_TIME)
                .arriveAirportCode(AirportCode.NRT)
                .arriveTime(ARRIVE_TIME)
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("입력값을 그대로 보관한다")
        void create() {
            TripRequest request = createRequest(List.of("jp-tokyo"), List.of("google-1", "google-2"));

            assertEquals(TRIP_ID, request.getTripId());
            assertEquals(List.of("jp-tokyo"), request.getRegionCodes());
            assertEquals(List.of("google-1", "google-2"), request.getSelectedPlaceGoogleIds());
            assertEquals("hotel-google-id", request.getHotelGoogleId());
            assertEquals(AirportCode.ICN, request.getDepartAirportCode());
            assertEquals(DEPART_TIME, request.getDepartTime());
            assertEquals(AirportCode.NRT, request.getArriveAirportCode());
            assertEquals(ARRIVE_TIME, request.getArriveTime());
        }

        @Test
        @DisplayName("null 목록은 빈 목록으로 저장한다")
        void createWithNullList() {
            TripRequest request = createRequest(null, null);

            assertTrue(request.getRegionCodes().isEmpty());
            assertTrue(request.getSelectedPlaceGoogleIds().isEmpty());
        }

        @Test
        @DisplayName("변환 결과는 생성 시점에 비어 있다")
        void createWithoutConvertedPlaces() {
            TripRequest request = createRequest(List.of("jp-tokyo"), List.of("google-1"));

            assertTrue(request.getSelectedPlaceIds().isEmpty());
            assertNull(request.getHotelPlaceId());
            assertNull(request.getDepartAirportPlaceId());
            assertNull(request.getArriveAirportPlaceId());
        }
    }

    @Nested
    @DisplayName("변환 결과 반영")
    class UpdateConvertedPlaces {

        @Test
        @DisplayName("변환된 place id들을 저장한다")
        void updateConvertedPlaces() {
            TripRequest request = createRequest(List.of("jp-tokyo"), List.of("google-1", "google-2"));

            request.updateConvertedPlaces(List.of(100L, 200L), 300L, 1L, 10L);

            assertEquals(List.of(100L, 200L), request.getSelectedPlaceIds());
            assertEquals(300L, request.getHotelPlaceId());
            assertEquals(1L, request.getDepartAirportPlaceId());
            assertEquals(10L, request.getArriveAirportPlaceId());
        }

        @Test
        @DisplayName("null 장소 목록은 빈 목록으로 저장한다")
        void updateConvertedPlacesWithNullList() {
            TripRequest request = createRequest(List.of("jp-tokyo"), null);

            request.updateConvertedPlaces(null, null, null, null);

            assertTrue(request.getSelectedPlaceIds().isEmpty());
            assertNull(request.getHotelPlaceId());
        }
    }
}
