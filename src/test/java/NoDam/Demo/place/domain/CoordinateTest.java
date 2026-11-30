package NoDam.Demo.place.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    Coordinate 단위 test (DB 없음)

    isSameLocation : 위도, 경도 차이가 모두 0.001 이내면 같은 위치로 본다
    double 오차 때문에 정확히 0.001 차이는 경계값으로 쓰지 않는다
 */
class CoordinateTest {

    private static final double LAT = 35.6812;
    private static final double LNG = 139.7671;

    @Nested
    @DisplayName("같은 위치 판단")
    class IsSameLocation {

        @Test
        @DisplayName("좌표가 완전히 같으면 같은 위치다")
        void sameCoordinate() {
            assertTrue(Coordinate.isSameLocation(LAT, LNG, LAT, LNG));
        }

        @Test
        @DisplayName("위도, 경도 차이가 0.001 이내면 같은 위치다")
        void withinTolerance() {
            assertTrue(Coordinate.isSameLocation(LAT, LNG, LAT + 0.0005, LNG - 0.0005));
        }

        @Test
        @DisplayName("위도만 0.001보다 크게 차이나면 다른 위치다")
        void latitudeOutOfTolerance() {
            assertFalse(Coordinate.isSameLocation(LAT, LNG, LAT + 0.002, LNG));
        }

        @Test
        @DisplayName("경도만 0.001보다 크게 차이나면 다른 위치다")
        void longitudeOutOfTolerance() {
            assertFalse(Coordinate.isSameLocation(LAT, LNG, LAT, LNG - 0.002));
        }

        @Test
        @DisplayName("인자 순서를 바꿔도 결과가 같다")
        void symmetric() {
            assertEquals(
                    Coordinate.isSameLocation(LAT, LNG, LAT + 0.0005, LNG),
                    Coordinate.isSameLocation(LAT + 0.0005, LNG, LAT, LNG));
        }
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("위도, 경도를 그대로 보관한다")
        void create() {
            Coordinate coordinate = new Coordinate(LAT, LNG);

            assertEquals(LAT, coordinate.getLat());
            assertEquals(LNG, coordinate.getLng());
        }
    }
}
