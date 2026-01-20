package com.du.gis_project.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "grid")
public class GridProperties {

    private Area area = new Area();

    /** 격자 간격 (meter 단위) */
    private double stepMeter;

    @Getter
    @Setter
    public static class Area {
        private double minLat;
        private double maxLat;
        private double minLng;
        private double maxLng;
    }
}
