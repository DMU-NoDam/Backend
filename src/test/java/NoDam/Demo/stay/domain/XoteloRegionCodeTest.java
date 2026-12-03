package NoDam.Demo.stay.domain;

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
    XoteloRegionCode 단위 test (DB 없음)

    getByRegionCode : 앱 region code(jp-tokyo 등) -> Xotelo 지역 코드, 지원하지 않는 지역은 BAD_REQUEST
 */
class XoteloRegionCodeTest {

    @Nested
    @DisplayName("region code로 조회")
    class GetByRegionCode {

        @Test
        @DisplayName("지원하는 region code면 해당 enum을 반환한다")
        void getByRegionCode() {
            assertEquals(XoteloRegionCode.TOKYO, XoteloRegionCode.getByRegionCode("jp-tokyo"));
            assertEquals(XoteloRegionCode.OSAKA, XoteloRegionCode.getByRegionCode("jp-osaka"));
            assertEquals(XoteloRegionCode.FUKUOKA, XoteloRegionCode.getByRegionCode("jp-fukuoka"));
        }

        @Test
        @DisplayName("Xotelo 지역 코드를 가진다")
        void xoteloCode() {
            assertEquals("g298184", XoteloRegionCode.getByRegionCode("jp-tokyo").getXoteloCode());
        }

        @Test
        @DisplayName("지원하지 않는 region code면 BAD_REQUEST")
        void unknownRegionCode() {
            CustomException exception = assertThrows(CustomException.class,
                    () -> XoteloRegionCode.getByRegionCode("jp-nagoya"));

            assertEquals(ErrorCode.BAD_REQUEST, exception.errorCode);
        }

        @Test
        @DisplayName("대소문자가 다르면 찾지 않는다 (BAD_REQUEST)")
        void caseSensitive() {
            CustomException exception = assertThrows(CustomException.class,
                    () -> XoteloRegionCode.getByRegionCode("JP-TOKYO"));

            assertEquals(ErrorCode.BAD_REQUEST, exception.errorCode);
        }

        @Test
        @DisplayName("null이면 BAD_REQUEST")
        void nullRegionCode() {
            CustomException exception = assertThrows(CustomException.class,
                    () -> XoteloRegionCode.getByRegionCode(null));

            assertEquals(ErrorCode.BAD_REQUEST, exception.errorCode);
        }
    }

    @Nested
    @DisplayName("코드 값")
    class Codes {

        @Test
        @DisplayName("region code는 서로 겹치지 않는다")
        void uniqueRegionCode() {
            List<String> regionCodes = Arrays.stream(XoteloRegionCode.values())
                    .map(XoteloRegionCode::getRegionCode)
                    .toList();

            assertEquals(regionCodes.size(), regionCodes.stream().distinct().count());
        }
    }
}
