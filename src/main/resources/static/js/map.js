const VWORLD_KEY = 'EDB026CB-B7E9-3EF4-A458-ACE66F5B45D0'; // 본인 키 사용

// 1. 기본 배경 지도 (VWorld)
const vworldLayer = new ol.layer.Tile({
    source: new ol.source.XYZ({
        url: `https://api.vworld.kr/req/wmts/1.0.0/${VWORLD_KEY}/Base/{z}/{y}/{x}.png`
    })
});

// 2. 지도 생성
const map = new ol.Map({
    target: 'map',
    layers: [vworldLayer],
    view: new ol.View({
        center: ol.proj.fromLonLat([127.1000, 37.4000]), // 성남시 중심
        zoom: 13
    })
});

// ==========================================
// ✅ 격자 위험도 레이어
// ==========================================
const gridSource = new ol.source.Vector();
const gridLayer = new ol.layer.Vector({
    source: gridSource,
    zIndex: 5,
    visible: false
});

map.addLayer(gridLayer);

// 위험도 → 색상 (파랑 기반)
function getRiskColor(risk) {
    if (risk >= 0.75) return 'rgba(220, 20, 60, 0.35)';   // 빨강
    if (risk >= 0.55) return 'rgba(255, 140, 0, 0.35)';  // 주황
    if (risk >= 0.40) return 'rgba(255, 215, 0, 0.35)';  // 노랑
    if (risk >= 0.25) return 'rgba(0, 128, 0, 0.35)'; // 초록
    return 'rgba(30, 144, 255, 0.35)';                 // 파랑
}

// meter → 위경도 변환
function meterToLat(m) {
    return m / 111320;
}
function meterToLon(m) {
    return m / (111320 * Math.cos(37.4 * Math.PI / 180));
}

// 격자 토글 함수
window.toggleGridPolygon = async function (checked) {
    gridLayer.setVisible(checked);

    if (!checked) return;

    // 처음 한 번만 서버에서 데이터 로딩
    if (gridSource.getFeatures().length === 0) {
        const res = await fetch('/api/map/grid');
        const list = await res.json();

        const STEP_METER = 200; // 격자 반경 크기

        const features = list.map(g => {
            const center = ol.proj.fromLonLat([g.centerLng, g.centerLat]);

            const circle = new ol.geom.Circle(
                center,
                STEP_METER * 0.9   // 반지름 (겹치게 해서 부드러움)
            );

            // 원형 격자
            const f = new ol.Feature({ geometry: circle });

            // 위험도 점수 기반 색상 적용
            f.setStyle(new ol.style.Style({
                fill: new ol.style.Fill({
                    color: getRiskColor(g.riskScore)
                }),
                stroke: null

            }));

            return f;
        });

        gridSource.addFeatures(features);
        console.log('✅ 격자 폴리곤 로드 완료:', features.length);
    }

    gridLayer.setVisible(true);
};

// ==========================================
// 4. [기능 2] 개별 포인트 레이어 (CCTV, 가로등, 경찰서)
// ==========================================

// 점 스타일 정의
const pointStyles = {
    'streetlight': new ol.style.Style({
        image: new ol.style.Circle({
            radius: 6,
            fill: new ol.style.Fill({ color: '#FFD700' }), // 노란색
            stroke: new ol.style.Stroke({ color: '#fff', width: 1 })
        })
    }),
    'cctv': new ol.style.Style({
        image: new ol.style.Circle({
            radius: 5,
            fill: new ol.style.Fill({ color: '#FF4500' }), // 주황색
            stroke: new ol.style.Stroke({ color: '#fff', width: 1 })
        })
    }),
    'police': new ol.style.Style({
        image: new ol.style.Circle({
            radius: 7,
            fill: new ol.style.Fill({ color: '#1E90FF' }), // 파란색
            stroke: new ol.style.Stroke({ color: '#fff', width: 2 })
        })
    })
};

// 각 타입별 레이어 저장소
const layerMap = {};

// 레이어 껍데기를 미리 만들어둠
['streetlight', 'cctv', 'police'].forEach(type => {
    const source = new ol.source.Vector();
    const layer = new ol.layer.Vector({
        source: source,
        style: pointStyles[type],
        visible: true,
        zIndex: 20
    });
    map.addLayer(layer);
    layerMap[type] = source; // 나중에 데이터를 넣었다 뺐다 하기 위해 source 저장
});

// 포인트 토글 함수
async function togglePoints(type, checked) {
    const realType = (type === 'light') ? 'streetlight' : type;
    const source = layerMap[realType];

    if (!checked) {
        source.clear();
        return;
    }

    if (source.getFeatures().length > 0) {
        return;
    }

    try {
        const response = await fetch(`/api/map/${realType}`);
        const dataList = await response.json();

        console.log(dataList[0]);
        console.log(`[${realType}] 서버에서 받은 데이터 개수: ${dataList.length}개`);

        const features = dataList.map(item => {
            const lat = item.Latitude || item.latitude;
            const lon = item.Longitude || item.longitude;

            if (!lat || !lon) return null;

            return new ol.Feature({
                geometry: new ol.geom.Point(
                    ol.proj.fromLonLat([parseFloat(lon), parseFloat(lat)])
                )
            });
        }).filter(f => f !== null);

        source.addFeatures(features);
        console.log(`[${realType}] 지도에 점 찍기 완료: ${features.length}개`);

    } catch (error) {
        console.error("에러 발생:", error);
    }
}

// ==========================================
// 5. [기능 3] 주소 검색 및 클릭 이벤트
// ==========================================

// 검색 마커용 레이어
const markerSource = new ol.source.Vector();
const markerLayer = new ol.layer.Vector({
    source: markerSource,
    style: new ol.style.Style({
        image: new ol.style.Icon({
            src: 'img/marker.png', // 브이월드 기본 마커 아이콘
            anchor: [0.5, 1],
            scale: 0.7
        })
    }),
    zIndex: 10
});
map.addLayer(markerLayer);

async function searchAddress() {
    const addr = document.getElementById('searchAddr').value;
    if (!addr) return alert("주소를 입력하세요.");

    try {
        // VWorld 검색 API 프록시 호출
        const response = await fetch(`/api/map/search?query=${encodeURIComponent(addr)}`);
        const result = await response.json();

        if (result.response.status === "OK") {
            const item = result.response.result.items[0];
            const x = parseFloat(item.point.x);
            const y = parseFloat(item.point.y);

            // 지도 이동
            map.getView().animate({ center: [x, y], zoom: 16, duration: 800 });

            // 마커 찍기
            markerSource.clear();
            const feature = new ol.Feature({
                geometry: new ol.geom.Point([x, y]) // 검색 결과는 이미 EPSG:3857 좌표일 수 있음 (확인 필요)
                // 만약 EPSG:4326으로 온다면 ol.proj.fromLonLat([x, y]) 사용해야 함.
                // VWorld Search API 2.0은 crs 파라미터에 따라 다름. 여기선 crs=EPSG:3857로 호출했다고 가정.
            });
            // 좌표계 확인: 브이월드 API 호출 시 crs=EPSG:3857로 요청했으므로 변환 불필요
            // 만약 이상한 곳에 찍히면 [x, y] 대신 ol.proj.fromLonLat([x, y]) 시도해보세요.

            // 브이월드 검색결과(EPSG:3857) 그대로 사용
            feature.setGeometry(new ol.geom.Point([x, y]));
            markerSource.addFeature(feature);

        } else {
            alert("검색 결과가 없습니다.");
        }
    } catch (e) {
        console.error(e);
        alert("검색 중 오류 발생");
    }
}

// ==================
// 클릭 좌표?
// ==================
// 지도 클릭 이벤트 추가
map.on('click', async function (evt) {
    // 클릭한 좌표 (EPSG:3857)
    const coord3857 = evt.coordinate;

    // 위경도(EPSG:4326)로 변환
    const coord4326 = ol.proj.toLonLat(coord3857);

    const lon = coord4326[0];
    const lat = coord4326[1];

    console.log('위도:', lat, '경도:', lon);

    // 2단계: 주소 조회
    await fetchAddress(lat, lon);
});
async function fetchAddress(lat, lon) {
    try {
        const res = await fetch(`/api/map/reverse?lat=${lat}&lon=${lon}`);
        const data = await res.json();

        let address = '주소 정보 없음';

        if (data.response?.result?.length > 0) {
            address = data.response.result[0].text;
        }

        showPopup(lat, lon, address);
    } catch (e) {
        console.error(e);
    }
}
const popupEl = document.getElementById('popup');
const popupContent = document.getElementById('popup-content');

const popupOverlay = new ol.Overlay({
    element: popupEl,
    positioning: 'bottom-center',
    offset: [0, -12]
});
map.addOverlay(popupOverlay);

function showPopup(lat, lon, address) {
    popupContent.innerHTML = `
        <b>📍 위치 정보</b><br/>
        위도: ${lat.toFixed(6)}<br/>
        경도: ${lon.toFixed(6)}<br/>
        🛣 ${address}
    `;

    popupOverlay.setPosition(
        ol.proj.fromLonLat([lon, lat])
    );
}