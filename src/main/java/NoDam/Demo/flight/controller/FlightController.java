package NoDam.Demo.flight.controller;

import NoDam.Demo.common.SuccessResponse;
import NoDam.Demo.flight.dto.FlightInfoResponseDto;
import NoDam.Demo.flight.service.AirLabsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Flight", description = "항공편 정보 관련 API")
@RestController
@RequestMapping("/flight/public")
@RequiredArgsConstructor
public class FlightController {

    private final AirLabsService airLabsService;

    // 편명 + 여행 날짜 범위(startDate ~ endDate) 입력
    // → 해당 범위 내에서 운항하는 항공편의 출발지/도착지/시간 반환
    // 예: GET /flight/public/BX164?startDate=2026-05-18&endDate=2026-05-22
    @Operation(summary = "항공편 조회", description = "편명(IATA, 예: BX164)과 날짜(yyyy-MM-dd)로 해당 요일에 운항하는 항공편의 출발/도착 공항과 시간을 조회합니다. 도착 시간이 출발보다 이르면 다음날 도착으로 계산합니다.")
    @GetMapping("/{flightIata}")
    public ResponseEntity<SuccessResponse<FlightInfoResponseDto>> getFlight(
            @PathVariable String flightIata,
            @RequestParam String date
    ) {
        return ResponseEntity.ok().body(
                new SuccessResponse<>("success", airLabsService.getFlightInfo(flightIata, date))
        );
    }
}
