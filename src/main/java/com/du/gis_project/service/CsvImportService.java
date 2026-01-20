package com.du.gis_project.service;

import com.du.gis_project.domain.dto.RiskPointDto;
import com.du.gis_project.domain.entity.RiskType;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class CsvImportService {

    public List<RiskPointDto> readCsv(String type) {
        List<RiskPointDto> list = new ArrayList<>();

        // 파일명 매핑: light -> streetlight3 (가장 최신 파일 사용)
        String realFileName = type;
        if (type.equals("light")) realFileName = "streetlight";

        String path = "static/data/" + realFileName + ".csv";

        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new ClassPathResource(path).getInputStream(),
                java.nio.charset.Charset.forName("MS949")    // 한글깨짐
        ))) {

            String line;
            // 첫 번째 줄(헤더) 읽어서 컬럼 위치 파악하기
            String headerLine = br.readLine();
            String[] headers = headerLine.split(",");

            // 헤더 위치 찾기 (자동 탐지)
            int latIdx = -1, lonIdx = -1, weightIdx = -1;

            for(int i=0; i<headers.length; i++) {
                String h = headers[i].replace("\"", "").trim().toLowerCase();
                if(h.equals("latitude") || h.equals("lat") || h.equals("y") || h.equals("위도")) latIdx = i;
                else if(h.equals("longitude") || h.equals("lon") || h.equals("x") || h.equals("경도")) lonIdx = i;
                else if(h.equals("weight") || h.equals("가중치")) weightIdx = i;
            }

            // 만약 헤더를 못 찾았으면 수동 매핑 (비상용)
            if (type.equals("police")) { latIdx = 1; lonIdx = 0; weightIdx = 14; }
            else if (type.equals("cctv")) { latIdx = 9; lonIdx = 10; weightIdx = 12; }
            else if (realFileName.contains("streetlight")) { latIdx = 6; lonIdx = 7; weightIdx = 8; } // streetlight3 기준

            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;

                // 쉼표로 자르기 (따옴표 안 쉼표 무시 정규식)
                String[] cols = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);

                // 따옴표 제거
                for (int i = 0; i < cols.length; i++) {
                    cols[i] = cols[i].replace("\"", "").trim();
                }

                try {
                    // 좌표값이 비어있거나 이상하면 건너뛰기
                    if(cols[latIdx].isEmpty() || cols[lonIdx].isEmpty()) continue;

                    double lat = Double.parseDouble(cols[latIdx]);
                    double lon = Double.parseDouble(cols[lonIdx]);
                    double weight = (weightIdx != -1 && cols.length > weightIdx)
                            ? Double.parseDouble(cols[weightIdx]) : 0.5;

                    RiskType rType = RiskType.STREET_LIGHT;
                    if(type.equals("cctv")) rType = RiskType.CCTV;
                    else if(type.equals("police")) rType = RiskType.POLICE;

                    list.add(RiskPointDto.builder()
                            .latitude(lat)
                            .longitude(lon)
                            .weight(weight)
                            .type(rType)
                            .build());

                } catch (Exception e) {
                    // 숫자 변환 실패 등 에러 발생 시 해당 줄만 무시하고 계속 진행
                    continue;
                }
            }
        } catch (Exception e) {
            System.err.println("파일 읽기 에러 (" + type + "): " + e.getMessage());
        }
        return list;
    }

}