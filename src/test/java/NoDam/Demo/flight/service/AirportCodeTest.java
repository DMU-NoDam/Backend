package NoDam.Demo.flight.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/*
    AirportCode 단위 test (DB 없음)

    from : IATA 코드 문자열 -> enum (대소문자, 앞뒤 공백 무시), 없는 코드는 NOT_FOUND
    placeId : init.sql의 공항 place id와 맞춰야 하므로 중복이 없어야 한다
 */
class AirportCodeTest {

    @Nested
    @DisplayName("IATA 코드 변환")
    class From {

        @Test
        @DisplayName("대문자 코드를 enum으로 변환한다")
        void from() {
            assertEquals(AirportCode.ICN, AirportCode.from("ICN"));
            assertEquals(AirportCode.NRT, AirportCode.from("NRT"));
        }

        @Test
        @DisplayName("소문자 코드도 변환한다")
        void fromLowerCase() {
            assertEquals(AirportCode.KIX, AirportCode.from("kix"));
        }

        @Test
        @DisplayName("앞뒤 공백은 무시한다")
        void fromWithSpace() {
            assertEquals(AirportCode.HND, AirportCode.from("  hnd "));
        }

        @Test
        @DisplayName("없는 코드면 NOT_FOUND")
        void fromUnknown() {
            CustomException exception = assertThrows(CustomException.class, () -> AirportCode.from("LAX"));

            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }

        @Test
        @DisplayName("빈 문자열이면 NOT_FOUND")
        void fromBlank() {
            CustomException exception = assertThrows(CustomException.class, () -> AirportCode.from(" "));

            assertEquals(ErrorCode.NOT_FOUND, exception.errorCode);
        }
    }

    @Nested
    @DisplayName("공항 정보")
    class Info {

        @Test
        @DisplayName("place id와 이름을 가진다")
        void info() {
            assertEquals(1L, AirportCode.ICN.getPlaceId());
            assertEquals("인천국제공항", AirportCode.ICN.getName());
        }

        @Test
        @DisplayName("place id는 공항마다 달라야 한다")
        void uniquePlaceId() {
            List<Long> placeIds = Arrays.stream(AirportCode.values())
                    .map(AirportCode::getPlaceId)
                    .toList();

            assertEquals(placeIds.size(), placeIds.stream().distinct().count());
        }
    }
}
