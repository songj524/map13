package com.du.gis_project.controller;

import com.du.gis_project.domain.entity.RiskGrid;
import com.du.gis_project.domain.entity.RiskPoint;
import com.du.gis_project.domain.entity.RiskType;
import com.du.gis_project.repository.RiskGridRepository;
import com.du.gis_project.repository.RiskPointRepository;
import com.du.gis_project.service.CsvImportService;
import com.du.gis_project.service.RiskGridService;
import com.du.gis_project.service.RiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/map")
@RequiredArgsConstructor
public class RiskApiController {

    private final CsvImportService csvImportService;
    private final RiskService riskService;
    private final RiskPointRepository riskPointRepository;
    private final RiskGridRepository riskGridRepository;
    private final RiskGridService riskGridService;

    @GetMapping("/load")
    public String load() {
        riskService.initDatabase();
        return "DB 로드 성공";
    }

    // 종류별로 가져오기
    @GetMapping("/{type}")
    public List<RiskPoint> getRiskPoints(@PathVariable String type) {
        String typeName = type.toUpperCase();

        if (typeName.equals("STREETLIGHT")) {
            typeName = "STREET_LIGHT";
        }

        try {
            RiskType riskType = RiskType.valueOf(typeName);
            return riskPointRepository.findByType(riskType);
        } catch (IllegalArgumentException e) {
            return new ArrayList<>(); // 에러 시 빈 리스트 반환해서 500 에러 방지
        }
    }

    // 종합 히트맵
    @GetMapping("/all")
    public List<RiskPoint> getAllRiskPoints() {
        return riskService.getAllPointsForMap();
    }

    // 주소 검색
    @GetMapping("/search")
    public String proxySearch(@RequestParam String query) {
        String apiKey = "EDB026CB-B7E9-3EF4-A458-ACE66F5B45D0";
        // 브이월드 검색 URL
        String url = "https://api.vworld.kr/req/search?service=search&request=search&version=2.0&crs=EPSG:3857&size=1&type=address&category=road&query="
                + query + "&key=" + apiKey;

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.getForObject(url, String.class); // 결과를 그대로 리턴
    }

    // 인구 제외 히트맵
//    @GetMapping("/no-population-grid")
//    public List<RiskGrid> noPopulationGrid() {
//        return riskGridService.getFullGridExcludingPopulation();
//    }

    // 격자 생성
    @GetMapping("/grid/generate")
    public String generateGrid() {
        riskGridService.generateGridRisk();
        return "격자 생성 완료";
    }
    // 격자 히트맵
    @GetMapping("/grid")
    public List<RiskGrid> gridHeatmap() {
        return riskGridRepository.findAll();
    }

    // 클릭 좌표
    @GetMapping("/reverse")
    public String reverseGeocode(
            @RequestParam double lat,
            @RequestParam double lon
    ) {
        String apiKey = "EDB026CB-B7E9-3EF4-A458-ACE66F5B45D0";

        String url =
                "https://api.vworld.kr/req/address?" +
                        "service=address" +
                        "&request=getaddress" +
                        "&version=2.0" +
                        "&crs=epsg:4326" +
                        "&point=" + lon + "," + lat +
                        "&type=road" +
                        "&format=json" +
                        "&key=" + apiKey;

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.getForObject(url, String.class);
    }

}