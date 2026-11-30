package NoDam.Demo.trip.domain;

import NoDam.Demo.common.type.PriceType;
import NoDam.Demo.common.type.ScheduleType;
import NoDam.Demo.common.type.TripThemeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
    Trip domain 단위 test (DB 없음)

    기본 상태 : name "도쿄 여행", personCount 2, isFixed false, theme 없음
 */
class TripTest {

    private Trip trip;

    @BeforeEach
    void setUp() {
        trip = Trip.builder()
                .name("도쿄 여행")
                .userId(1L)
                .uuid("trip-uuid")
                .personCount(2)
                .scheduleType(ScheduleType.LOOSE)
                .priceType(PriceType.NORMAL)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 1, 3))
                .regionCodes(List.of("jp-tokyo"))
                .build();
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        @DisplayName("regionCodes가 null이면 빈 목록으로 저장한다")
        void nullRegionCodes() {
            Trip noRegion = Trip.builder()
                    .name("여행")
                    .userId(1L)
                    .uuid("uuid")
                    .personCount(1)
                    .startDate(LocalDate.of(2026, 1, 1))
                    .endDate(LocalDate.of(2026, 1, 1))
                    .regionCodes(null)
                    .build();

            assertTrue(noRegion.getRegionCodes().isEmpty());
        }

        @Test
        @DisplayName("isPlanning은 false, tripThemeType은 null로 시작한다")
        void defaultValues() {
            assertFalse(trip.getIsPlanning());
            assertNull(trip.getTripThemeType());
            assertFalse(trip.isFixed());
            assertEquals(List.of("jp-tokyo"), trip.getRegionCodes());
        }
    }

    @Nested
    @DisplayName("테마 설정")
    class UpdateTheme {

        @Test
        @DisplayName("테마가 없으면 전달된 테마로 설정한다")
        void updateTheme() {
            trip.updateTheme(TripThemeType.FOOD);

            assertEquals(TripThemeType.FOOD, trip.getTripThemeType());
        }

        @Test
        @DisplayName("이미 테마가 있으면 바꾸지 않는다")
        void updateThemeAlreadySet() {
            trip.updateTheme(TripThemeType.FOOD);
            trip.updateTheme(TripThemeType.HEALING);

            assertEquals(TripThemeType.FOOD, trip.getTripThemeType());
        }

        @Test
        @DisplayName("null이면 무시한다")
        void updateThemeNull() {
            trip.updateTheme(null);

            assertNull(trip.getTripThemeType());
        }
    }

    @Nested
    @DisplayName("정보 수정")
    class UpdateInfo {

        @Test
        @DisplayName("name, personCount를 모두 수정한다")
        void updateInfo() {
            trip.updateInfo("오사카 여행", 4);

            assertEquals("오사카 여행", trip.getName());
            assertEquals(4, trip.getPersonCount());
        }

        @Test
        @DisplayName("null 값은 기존 값을 유지한다")
        void updateInfoNull() {
            trip.updateInfo(null, null);

            assertEquals("도쿄 여행", trip.getName());
            assertEquals(2, trip.getPersonCount());
        }

        @Test
        @DisplayName("공백 name은 무시한다")
        void updateInfoBlankName() {
            trip.updateInfo("   ", 3);

            assertEquals("도쿄 여행", trip.getName());
            assertEquals(3, trip.getPersonCount());
        }
    }

    @Nested
    @DisplayName("상태 변경")
    class UpdateStatus {

        @Test
        @DisplayName("updateFixed : 확정 여부를 바꾼다")
        void updateFixed() {
            trip.updateFixed(true);
            assertTrue(trip.isFixed());

            trip.updateFixed(false);
            assertFalse(trip.isFixed());
        }

        @Test
        @DisplayName("updatePlanning : 일정 생성 중 여부를 바꾼다")
        void updatePlanning() {
            trip.updatePlanning(true);

            assertTrue(trip.getIsPlanning());
        }
    }

}
