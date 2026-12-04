package NoDam.Demo.place.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.common.type.PlaceType;
import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.SeasonType;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.common.type.WeatherType;
import NoDam.Demo.place.PlaceRepository;
import NoDam.Demo.place.domain.Place;
import NoDam.Demo.place.dto.RecommendPlaceResult;
import NoDam.Demo.region.domain.Region;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    PlaceSelectService 단위 test (PlaceRepository mock)

    - 단건/다건 조회 : 없으면 NOT_FOUND, googleId 다건 조회는 요청 순서대로 정렬
    - recommendPlaces : 제외 목록이 null/empty면 excludeIds = [-1], 아니면 place id 목록으로 조회하고
                        조회 결과를 PlaceInfo + TypeWeight 점수로 변환한다
    - recommendPlacesByType : includePlaceTypes가 비어 있으면 모든 PlaceType으로 추천한다
    tokyo(1, 도쿄), ramen(10, g-ramen, RESTAURANT, NORMAL / SUMMER / FOOD / SUNNY), cafe(11, g-cafe, CAFE)
 */
@ExtendWith(MockitoExtension.class)
class PlaceSelectServiceTest {

    @Mock
    private PlaceRepository placeRepository;

    @InjectMocks
    private PlaceSelectService placeSelectService;

    private final Region tokyo = Region.builder().id(1L).name("도쿄").code("jp-tokyo").build();

    private Place createPlace(Long id, String googleId, PlaceType placeType) {
        Place place = Place.builder()
                .regionId(1L)
                .googleId(googleId)
                .name(googleId)
                .placeType(placeType)
                .priceType(PriceType.NORMAL)
                .recommendSeasonType(SeasonType.SUMMER)
                .recommendTripThemeType(TripThemeType.FOOD)
                .recommendWeatherType(WeatherType.SUNNY)
                .build();
        ReflectionTestUtils.setField(place, "id", id);
        return place;
    }

    private final Place ramen = createPlace(10L, "g-ramen", PlaceType.RESTAURANT);
    private final Place cafe = createPlace(11L, "g-cafe", PlaceType.CAFE);

    @Nested
    @DisplayName("단건 / 다건 조회")
    class Find {

        @Test
        @DisplayName("findById : 있으면 place를 반환한다")
        void findById() {
            when(placeRepository.findById(10L)).thenReturn(Optional.of(ramen));

            assertSame(ramen, placeSelectService.findById(10L));
        }

        @Test
        @DisplayName("findById : 없으면 NOT_FOUND")
        void findByIdNotFound() {
            when(placeRepository.findById(99L)).thenReturn(Optional.empty());

            CustomException exception = assertThrows(CustomException.class,
                    () -> placeSelectService.findById(99L));
            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }

        @Test
        @DisplayName("findByGoogleId : repository 결과(Optional)를 그대로 반환한다")
        void findByGoogleId() {
            when(placeRepository.findByGoogleId("g-ramen")).thenReturn(Optional.of(ramen));

            assertSame(ramen, placeSelectService.findByGoogleId("g-ramen").orElseThrow());
        }

        @Test
        @DisplayName("findAllByGoogleId : 요청한 googleId 순서대로 정렬해서 반환한다")
        void findAllByGoogleIdSorted() {
            List<String> googleIds = List.of("g-cafe", "g-ramen");
            when(placeRepository.findAllByGoogleId(googleIds)).thenReturn(List.of(ramen, cafe));

            List<Place> result = placeSelectService.findAllByGoogleId(googleIds);

            assertEquals(2, result.size());
            assertSame(cafe, result.get(0));
            assertSame(ramen, result.get(1));
        }
    }

    @Nested
    @DisplayName("recommendPlaces")
    class RecommendPlaces {

        @Test
        @DisplayName("제외 목록이 null이면 excludeIds = [-1]로 조회한다")
        void excludeNull() {
            when(placeRepository.findPlacesByFilters(
                    PlaceType.RESTAURANT, 1L, null, null, null, null, List.of(-1L), PageRequest.of(0, 5)))
                    .thenReturn(List.of());

            List<RecommendPlaceResult> result = placeSelectService.recommendPlaces(
                    PlaceType.RESTAURANT, tokyo, null, null, null, null, null, 5);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("제외 목록이 비어 있으면 excludeIds = [-1]로 조회한다")
        void excludeEmpty() {
            placeSelectService.recommendPlaces(
                    PlaceType.RESTAURANT, tokyo, null, null, null, null, List.of(), 5);

            verify(placeRepository).findPlacesByFilters(
                    eq(PlaceType.RESTAURANT), eq(1L), any(), any(), any(), any(), eq(List.of(-1L)), eq(PageRequest.of(0, 5)));
        }

        @Test
        @DisplayName("제외 목록이 있으면 그 place들의 id로 조회한다")
        void excludePlaces() {
            placeSelectService.recommendPlaces(
                    PlaceType.RESTAURANT, tokyo, null, null, null, null, List.of(ramen, cafe), 3);

            verify(placeRepository).findPlacesByFilters(
                    eq(PlaceType.RESTAURANT), eq(1L), any(), any(), any(), any(), eq(List.of(10L, 11L)), eq(PageRequest.of(0, 3)));
        }

        @Test
        @DisplayName("조회 결과를 PlaceInfo와 TypeWeight 점수로 변환한다")
        void convertResult() {
            when(placeRepository.findPlacesByFilters(
                    PlaceType.RESTAURANT, 1L, PriceType.NORMAL, SeasonType.WINTER, null, WeatherType.SUNNY,
                    List.of(-1L), PageRequest.of(0, 5)))
                    .thenReturn(List.of(ramen));

            List<RecommendPlaceResult> result = placeSelectService.recommendPlaces(
                    PlaceType.RESTAURANT, tokyo, PriceType.NORMAL, SeasonType.WINTER, null, WeatherType.SUNNY,
                    List.of(), 5);

            assertEquals(1, result.size());
            RecommendPlaceResult recommend = result.getFirst();
            assertEquals(10L, recommend.getPlace().getId());
            assertEquals("g-ramen", recommend.getPlace().getGoogleId());
            // price(10) + season 불일치(0) + theme null(0) + weather(3)
            assertEquals(10, recommend.getScoreDetail().getPrice());
            assertEquals(0, recommend.getScoreDetail().getSeason());
            assertEquals(0, recommend.getScoreDetail().getTheme());
            assertEquals(3, recommend.getScoreDetail().getWeather());
            assertEquals(13, recommend.getScoreDetail().getTotal());
        }
    }

    @Nested
    @DisplayName("recommendPlacesByType")
    class RecommendPlacesByType {

        @Test
        @DisplayName("includePlaceTypes가 비어 있으면 모든 PlaceType으로 추천한다")
        void allTypes() {
            when(placeRepository.findPlacesByFilters(any(), any(), any(), any(), any(), any(), anyList(), any()))
                    .thenReturn(List.of());

            Map<PlaceType, List<RecommendPlaceResult>> result = placeSelectService.recommendPlacesByType(
                    tokyo, null, null, null, null, List.of(), List.of(), 5);

            assertEquals(PlaceType.values().length, result.size());
            for (PlaceType placeType : PlaceType.values()) {
                assertTrue(result.containsKey(placeType));
            }
            verify(placeRepository, times(PlaceType.values().length))
                    .findPlacesByFilters(any(), any(), any(), any(), any(), any(), anyList(), any());
        }

        @Test
        @DisplayName("includePlaceTypes가 있으면 해당 type만 추천한다")
        void onlyIncludedTypes() {
            when(placeRepository.findPlacesByFilters(
                    eq(PlaceType.CAFE), eq(1L), any(), any(), any(), any(), anyList(), any()))
                    .thenReturn(List.of(cafe));

            Map<PlaceType, List<RecommendPlaceResult>> result = placeSelectService.recommendPlacesByType(
                    tokyo, null, null, null, null, List.of(), List.of(PlaceType.CAFE), 5);

            assertEquals(1, result.size());
            assertEquals(1, result.get(PlaceType.CAFE).size());
            assertEquals(11L, result.get(PlaceType.CAFE).getFirst().getPlace().getId());
            verify(placeRepository, never()).findPlacesByFilters(
                    eq(PlaceType.RESTAURANT), any(), any(), any(), any(), any(), anyList(), any());
        }
    }
}
