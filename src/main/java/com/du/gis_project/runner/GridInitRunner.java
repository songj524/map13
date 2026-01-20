package com.du.gis_project.runner;

import com.du.gis_project.service.RiskGridService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GridInitRunner implements CommandLineRunner {
    private final RiskGridService riskGridService;

    @Override
    public void run(String... args) {
        System.out.println("🔥 서버 시작 → 격자 위험도 생성");
        riskGridService.generateGridRisk();
    }
}
