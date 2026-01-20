package com.du.gis_project.domain.dto;

import com.du.gis_project.domain.entity.RiskType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RiskPointDto {
    private Double latitude;   // 위도
    private Double longitude;  // 경도
    private Double weight;     // 가중치
    private RiskType type;       // 데이터 구분
}
