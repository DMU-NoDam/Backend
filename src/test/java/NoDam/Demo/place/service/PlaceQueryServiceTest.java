package NoDam.Demo.place.service;

import NoDam.Demo.common.type.PlaceStatus;
import NoDam.Demo.common.type.PlaceType;
import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.SeasonType;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.common.type.WeatherType;
import NoDam.Demo.place.PlaceRepository;
import NoDam.Demo.place.domain.Place;
import NoDam.Demo.place.dto.PlaceRequestDto;
import NoDam.Demo.region.domain.Region;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/*
    PlaceQueryService 단위 test (PlaceRepository mock)

    saveAll : PlaceRequestDto를 Place로 변환해서 저장한다
    - 앱 lazy 생성이므로 status는 항상 CREATED
    - regionId는 dto.region의 id
    - dto의 weather/theme/season type은 place의 recommend* type으로 옮겨진다
    repository.saveAll은 받은 list를 그대로 돌려준다고 가정한다
 */
@ExtendWith(MockitoExtension.class)
class PlaceQueryServiceTest {

    @Mock
    private PlaceRepository placeRepository;

    @InjectMocks
    private PlaceQueryService placeQueryService;

    private final Region tokyo = Region.builder().id(1L).name("도쿄").code("jp-tokyo").build();

    private PlaceRequestDto createDto(String googleId, String name) {
        return new PlaceRequestDto(
                tokyo,
                PlaceType.RESTAURANT,
                googleId,
                name,
                "도쿄 어딘가",
                139.7,
                35.6,
                WeatherType.SUNNY,
                TripThemeType.FOOD,
                SeasonType.SUMMER,
                PriceType.NORMAL
        );
    }

    @Nested
    @DisplayName("saveAll")
    class SaveAll {

        @Test
        @DisplayName("dto의 값을 place로 옮기고 status는 CREATED로 저장한다")
        void mapping() {
            when(placeRepository.saveAll(ArgumentMatchers.<Place>anyList()))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            List<Place> result = placeQueryService.saveAll(List.of(createDto("g-1", "라멘집")));

            assertEquals(1, result.size());
            Place place = result.getFirst();
            assertEquals(PlaceStatus.CREATED, place.getStatus());
            assertEquals(1L, place.getRegionId());
            assertEquals(PlaceType.RESTAURANT, place.getPlaceType());
            assertEquals("g-1", place.getGoogleId());
            assertEquals("라멘집", place.getName());
            assertEquals("도쿄 어딘가", place.getAddress());
            assertEquals(139.7, place.getLon());
            assertEquals(35.6, place.getLat());
            assertEquals(WeatherType.SUNNY, place.getRecommendWeatherType());
            assertEquals(TripThemeType.FOOD, place.getRecommendTripThemeType());
            assertEquals(SeasonType.SUMMER, place.getRecommendSeasonType());
            assertEquals(PriceType.NORMAL, place.getPriceType());
        }

        @Test
        @DisplayName("크롤 전용 값(nameEn, nameJp, score, summary)은 비어 있다")
        void crawlFieldsEmpty() {
            when(placeRepository.saveAll(ArgumentMatchers.<Place>anyList()))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            Place place = placeQueryService.saveAll(List.of(createDto("g-1", "라멘집"))).getFirst();

            assertNull(place.getNameEn());
            assertNull(place.getNameJp());
            assertNull(place.getScore());
            assertNull(place.getSummary());
        }

        @Test
        @DisplayName("여러 dto는 요청 순서대로 변환된다")
        void keepOrder() {
            when(placeRepository.saveAll(ArgumentMatchers.<Place>anyList()))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            List<Place> result = placeQueryService.saveAll(List.of(
                    createDto("g-1", "라멘집"),
                    createDto("g-2", "스시집")
            ));

            assertEquals(2, result.size());
            assertEquals("g-1", result.get(0).getGoogleId());
            assertEquals("g-2", result.get(1).getGoogleId());
        }

        @Test
        @DisplayName("빈 list면 빈 list를 저장한다")
        void empty() {
            when(placeRepository.saveAll(ArgumentMatchers.<Place>anyList()))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            List<Place> result = placeQueryService.saveAll(List.of());

            assertTrue(result.isEmpty());
        }
    }
}
