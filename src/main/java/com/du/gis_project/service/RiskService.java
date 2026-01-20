package com.du.gis_project.service;

import com.du.gis_project.domain.dto.RiskPointDto;
import com.du.gis_project.domain.entity.RiskPoint;
import com.du.gis_project.domain.entity.RiskType;
import com.du.gis_project.repository.RiskPointRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RiskService {

    private final RiskPointRepository riskPointRepository;
    private final CsvImportService csvImportService;

    /**
     * CSV 파일들을 읽어서 DB에 한 번에 저장하는 메소드
     */
    @Transactional
    public void initDatabase() {
        // 1. 기존 데이터가 있다면 중복 방지를 위해 삭제 (선택 사항)
        riskPointRepository.deleteAll();

        // 2. 각 타입별로 CSV를 읽어서 저장
        String[] types = {"cctv", "police", "streetlight"};

        for (String type : types) {
            // CsvImportService에서 이미 구현하신 readCsv 호출
            List<RiskPointDto> dtos = csvImportService.readCsv(type);

            // DTO를 Entity로 변환
            List<RiskPoint> entities = dtos.stream()
                    .map(dto -> RiskPoint.builder()
                            .latitude(dto.getLatitude())
                            .longitude(dto.getLongitude())
                            .weight(dto.getWeight())
                            .type(dto.getType())
                            .build())
                    .toList();

            // DB에 일괄 저장
            riskPointRepository.saveAll(entities);
            System.out.println(type + " 저장 완료: " + entities.size() + "건");
        }
    }

    /**
     * DB에 저장된 모든 데이터를 가져오는 메소드 (지도의 히트맵용)
     */
    public List<RiskPoint> getAllPointsForMap() {
        return riskPointRepository.findAll();
    }
    @EventListener(ApplicationReadyEvent.class)
    public void autoInit() {
        System.out.println("====== 서버 시작: 자동으로 데이터를 로드합니다 ======");
        this.initDatabase(); // 우리가 만든 DB 저장 메소드 호출
        System.out.println("====== 데이터 자동 로드 완료! ======");
    }

}
