package NoDam.Demo.place.domain;

import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.SeasonType;
import NoDam.Demo.common.type.TripThemeType;
import NoDam.Demo.common.type.WeatherType;
import NoDam.Demo.place.dto.RecommendPlaceResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/*
    TypeWeight 단위 test (DB 없음)

    장소 추천 점수 : 조건이 장소의 추천 type과 같을 때만 가중치를 더한다
    PRICE 10, SEASON 5, THEME 5, WEATHER 3 (총 23)
    기준 장소 : NORMAL / SUMMER / FOOD / SUNNY
 */
class TypeWeightTest {

    private Place createPlace() {
        return Place.builder()
                .name("테스트 장소")
                .priceType(PriceType.NORMAL)
                .recommendSeasonType(SeasonType.SUMMER)
                .recommendTripThemeType(TripThemeType.FOOD)
                .recommendWeatherType(WeatherType.SUNNY)
                .build();
    }

    @Nested
    @DisplayName("가중치")
    class Weight {

        @Test
        @DisplayName("type별 가중치 값")
        void weight() {
            assertEquals(10, TypeWeight.PRICE.getWeight());
            assertEquals(5, TypeWeight.SEASON.getWeight());
            assertEquals(5, TypeWeight.THEME.getWeight());
            assertEquals(3, TypeWeight.WEATHER.getWeight());
        }
    }

    @Nested
    @DisplayName("점수 계산")
    class ComputeDetail {

        @Test
        @DisplayName("모든 조건이 같으면 모든 가중치를 더한다")
        void allMatch() {
            RecommendPlaceResult.ScoreDetail detail = TypeWeight.computeDetail(createPlace(),
                    PriceType.NORMAL, SeasonType.SUMMER, TripThemeType.FOOD, WeatherType.SUNNY);

            assertEquals(10, detail.getPrice());
            assertEquals(5, detail.getSeason());
            assertEquals(5, detail.getTheme());
            assertEquals(3, detail.getWeather());
            assertEquals(23, detail.getTotal());
        }

        @Test
        @DisplayName("다른 조건은 0점이다")
        void partialMatch() {
            RecommendPlaceResult.ScoreDetail detail = TypeWeight.computeDetail(createPlace(),
                    PriceType.LUXURY, SeasonType.SUMMER, TripThemeType.HEALING, WeatherType.SUNNY);

            assertEquals(0, detail.getPrice());
            assertEquals(5, detail.getSeason());
            assertEquals(0, detail.getTheme());
            assertEquals(3, detail.getWeather());
            assertEquals(8, detail.getTotal());
        }

        @Test
        @DisplayName("조건이 null이면 점수를 주지 않는다")
        void nullCondition() {
            RecommendPlaceResult.ScoreDetail detail = TypeWeight.computeDetail(createPlace(),
                    null, null, null, null);

            assertEquals(0, detail.getTotal());
        }

        @Test
        @DisplayName("장소의 추천 type이 null이면 조건이 있어도 점수를 주지 않는다")
        void placeTypeNull() {
            Place place = Place.builder().name("정보 없는 장소").build();

            RecommendPlaceResult.ScoreDetail detail = TypeWeight.computeDetail(place,
                    PriceType.NORMAL, SeasonType.SUMMER, TripThemeType.FOOD, WeatherType.SUNNY);

            assertEquals(0, detail.getTotal());
        }
    }
}
