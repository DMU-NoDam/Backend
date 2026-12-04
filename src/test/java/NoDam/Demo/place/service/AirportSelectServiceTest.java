package NoDam.Demo.place.service;

import NoDam.Demo.common.type.PlaceType;
import NoDam.Demo.place.PlaceRepository;
import NoDam.Demo.place.domain.Place;
import NoDam.Demo.region.domain.Region;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/*
    AirportSelectService 단위 test (PlaceRepository mock)

    region의 id로 AIRPORT type place를 1개(PageRequest.of(0, 1))만 조회하고,
    있으면 첫 번째 공항을, 없으면 RuntimeException(region 이름 포함)을 던지는지 확인한다
    tokyo(1, 도쿄), haneda(AIRPORT, regionId 1)
 */
@ExtendWith(MockitoExtension.class)
class AirportSelectServiceTest {

    @Mock
    private PlaceRepository placeRepository;

    @InjectMocks
    private AirportSelectService airportSelectService;

    private final Region tokyo = Region.builder().id(1L).name("도쿄").code("jp-tokyo").build();

    private final Place haneda = Place.builder()
            .name("하네다 공항")
            .placeType(PlaceType.AIRPORT)
            .regionId(1L)
            .build();

    @Nested
    @DisplayName("findAirportByRegion")
    class FindAirportByRegion {

        @Test
        @DisplayName("region에 공항이 있으면 첫 번째 공항을 반환한다")
        void found() {
            when(placeRepository.findByPlaceTypeAndRegionId(PlaceType.AIRPORT, 1L, PageRequest.of(0, 1)))
                    .thenReturn(List.of(haneda));

            Place result = airportSelectService.findAirportByRegion(tokyo);

            assertSame(haneda, result);
        }

        @Test
        @DisplayName("region에 공항이 없으면 region 이름을 담은 RuntimeException")
        void notFound() {
            when(placeRepository.findByPlaceTypeAndRegionId(PlaceType.AIRPORT, 1L, PageRequest.of(0, 1)))
                    .thenReturn(List.of());

            RuntimeException exception = assertThrows(RuntimeException.class,
                    () -> airportSelectService.findAirportByRegion(tokyo));
            assertTrue(exception.getMessage().contains("도쿄"));
        }
    }
}
