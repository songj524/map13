package com.du.gis_project.service;

import com.du.gis_project.config.GridProperties;
import com.du.gis_project.domain.entity.RiskGrid;
import com.du.gis_project.domain.entity.RiskPoint;
import com.du.gis_project.repository.RiskGridRepository;
import com.du.gis_project.repository.RiskPointRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RiskGridService {

    private final RiskPointRepository riskPointRepository;
    private final RiskGridRepository riskGridRepository;
    private final GridProperties gridProperties;

    // 가중치 기준
    private static final double MAX_SAFETY_SCORE = 1.0; // 안전도 정규화 기준값

    private static final double CCTV_WEIGHT = 0.7;
    private static final double STREET_LIGHT_WEIGHT = 0.4;
    private static final double POLICE_WEIGHT = 1.0;

    private static final double BASE_WEIGHT = 2.0;
    private static final double BASE_RISK = 0.9;

    // 통합 격자 히트맵
    @Transactional
    public void generateGridRisk() {

        System.out.println("🔥 generateGridRisk 실행");

        riskGridRepository.deleteAll();

        List<RiskPoint> points = riskPointRepository.findAll();

        List<RiskGrid> grids = new ArrayList<>();

        // ===== 설정값 =====
        double minLat = gridProperties.getArea().getMinLat();
        double maxLat = gridProperties.getArea().getMaxLat();
        double minLng = gridProperties.getArea().getMinLng();
        double maxLng = gridProperties.getArea().getMaxLng();
        double stepMeter = gridProperties.getStepMeter(); // 200m

        // ===== meter → 위경도 변환 =====
        double baseLat = (minLat + maxLat) / 2.0;

        double latStep = stepMeter / 111_000.0;
        double lngStep = stepMeter / (111_000.0 * Math.cos(Math.toRadians(baseLat)));

        System.out.println("latStep = " + latStep + ", lngStep = " + lngStep);

        // ===== 격자 생성 =====
        for (double lat = minLat; lat <= maxLat; lat += latStep) {
            for (double lng = minLng; lng <= maxLng; lng += lngStep) {

                double score = calculateRisk(lat, lng, points);

//                if (score < MIN_THRESHOLD) {
//                    continue;
//                }

                grids.add(RiskGrid.builder()
                        .centerLat(lat)
                        .centerLng(lng)
                        .riskScore(score)
                        .build());
            }
        }

        riskGridRepository.saveAll(grids);
        System.out.println("✅ 격자 위험도 생성 완료: " + grids.size());
    }

    // 통합 격자 히트맵 (인구 완전 제거 버전)
    public List<RiskGrid> getFullGrid() {

        double stepMeter = gridProperties.getStepMeter();

        double minLat = gridProperties.getArea().getMinLat();
        double maxLat = gridProperties.getArea().getMaxLat();
        double minLng = gridProperties.getArea().getMinLng();
        double maxLng = gridProperties.getArea().getMaxLng();

        double baseLat = (minLat + maxLat) / 2.0;

        double latStep = stepMeter / 111_000.0;
        double lngStep = stepMeter / (111_000.0 * Math.cos(Math.toRadians(baseLat)));

        // 모든 안전 시설 로딩
        List<RiskPoint> points = riskPointRepository.findAll();

        // 격자별로 포인트를 묶기 위한 맵
        Map<String, List<RiskPoint>> gridMap = new HashMap<>();

        // 포인트 -> 격자 셀 인덱싱
        for (RiskPoint p : points) {
            int gx = (int) Math.floor((p.getLongitude() - minLng) / lngStep);
            int gy = (int) Math.floor((p.getLatitude() - minLat) / latStep);
            String key = gx + "_" + gy;

            gridMap.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        }

        List<RiskGrid> result = new ArrayList<>();

        int xCount = (int) Math.ceil((maxLng - minLng) / lngStep);
        int yCount = (int) Math.ceil((maxLat - minLat) / latStep);

        // 각 격자별 안전도 계산
        for (int x = 0; x < xCount; x++) {
            for (int y = 0; y < yCount; y++) {

                String key = x + "_" + y;
                List<RiskPoint> cell = gridMap.get(key);

                double centerLng = minLng + (x + 0.5) * lngStep;
                double centerLat = minLat + (y + 0.5) * latStep;

                double safetyScore = 0.0;

                if (cell != null && !cell.isEmpty()) {
                    for (RiskPoint p : cell) {
                        switch (p.getType()) {
                            case CCTV -> safetyScore += CCTV_WEIGHT;
                            case STREET_LIGHT -> safetyScore += STREET_LIGHT_WEIGHT;
                            case POLICE -> safetyScore += POLICE_WEIGHT;
                        }
                    }
                }

                // 안전도 정규화(0~1)
                double normalizedSafety =
                        Math.min(safetyScore / MAX_SAFETY_SCORE, 1.0);

                // 위험도 계산
                double risk = (1 - normalizedSafety) * BASE_WEIGHT;
                risk = Math.max(0.0, Math.min(1.0, risk));

                RiskGrid g = new RiskGrid();
                g.setCenterLat(centerLat);
                g.setCenterLng(centerLng);
                g.setRiskScore(risk);

                result.add(g);
            }
        }
        return result;
    }

    // =====================================================
    // 위험도 계산
    // =====================================================
    private double calculateRisk(double lat, double lng, List<RiskPoint> points) {

        double safetyScore = 0.0;

        // 모든 안전 시설과의 거리 기반 영향도 합산
        for (RiskPoint p : points) {
            double dist = distanceMeter(lat, lng, p.getLatitude(), p.getLongitude());

            // ---------- 안전 시설 ----------
            if (dist <= 300) {
                double distanceWeight =
                        1.0 - (dist / 300.0);  // 가까울수록 1, 멀수록 0
                switch (p.getType()) {
                    case CCTV -> safetyScore += CCTV_WEIGHT * distanceWeight;
                    case STREET_LIGHT -> safetyScore += STREET_LIGHT_WEIGHT * distanceWeight;
                    case POLICE -> safetyScore += POLICE_WEIGHT * distanceWeight;
                }
            }
        }

        // 안전도 정규화 (0~1)
        double normalizedSafety =
                Math.min(safetyScore / MAX_SAFETY_SCORE, 1.0);

        // 안전도가 높을수록 위험을 깎는 구조
        double risk = BASE_RISK - (normalizedSafety * 0.7);

        // 완전 파랑/투명 방지용 하한선
        risk = Math.max(0.05, Math.min(1.0, risk));

        return risk;
    }

    // =====================================================
    // 두 좌표 간 거리 (meter)
    // =====================================================
    private double distanceMeter(double lat1, double lng1, double lat2, double lng2) {

        final double R = 6371000; // 지구 반지름 (m)

        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c;
    }

}