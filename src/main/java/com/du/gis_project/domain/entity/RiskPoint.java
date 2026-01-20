package com.du.gis_project.domain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "risk_point")
public class RiskPoint {

    @Id
    @GeneratedValue
    private Long id;

    private double latitude; // 위도
    private double longitude; // 경도
    private double weight; // 가중치

    @Enumerated(EnumType.STRING)
    private RiskType type; // 데이터 타입

}
