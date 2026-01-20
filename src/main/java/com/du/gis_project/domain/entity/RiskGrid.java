package com.du.gis_project.domain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "risk_grid")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskGrid {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double centerLat;
    private double centerLng;

    private double riskScore; // 최종 위험도 (0~1)
}
