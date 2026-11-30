package com.tripbiseo.live.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.tripbiseo.common.exception.ApiException;
import com.tripbiseo.common.external.FoundArea;
import com.tripbiseo.common.external.FoundLocation;
import com.tripbiseo.common.external.LocationSearchClient;
import com.tripbiseo.common.external.RouteClient;
import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.AskArea;
import com.tripbiseo.live.dto.AskSituation;
import com.tripbiseo.live.dto.LocationRequest;
import com.tripbiseo.live.dto.NextRoute;
import com.tripbiseo.live.dto.StatusResponse;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.dto.Trip;

import lombok.RequiredArgsConstructor;

/**
 * ④ AI에게 묻기의 "준비": AI SQL의 빈칸(:me, :next, :route, :slack, :prev)에 넣을 값을 모아요.
 * "강남역 근처"처럼 다른 곳 기준이면 :me를 그곳으로 옮기는 것도 여기서 해요.
 * PlaceAskServiceImpl이 너무 커서(주입 11개) 준비만 따로 뺌. SQL 받기·검사·실행은 PlaceAskServiceImpl이 해요.
 * PlaceAskServiceImpl 안에서만 쓰는 도우미라 인터페이스 없이 @Component (AlternativeApplier와 같은 방식).
 */
@Component
@RequiredArgsConstructor
public class AskSituationMaker {

    private static final Logger log = LoggerFactory.getLogger(AskSituationMaker.class); // 장소 이름을 못 찾았을 때 남김

    // 빈칸 이름 (PlaceAskServiceImpl도 검사할 때 씀)
    static final String ROUTE = "route";
    static final String ME = "me";
    static final String NEXT = "next";
    static final String SLACK = "slack";
    static final String PREV = "prev";
    private static final int MAX_PREV_IDS = 10; // 앞 결과는 많아야 10곳 (AI SQL LIMIT 상한과 같음)

    private final StatusService statusService;   // 다음 칸·가는 길·여유 (④)
    private final RouteClient routeClient;       // 걸어가는 구간인지 (공통)
    private final LocationSearchClient locationSearchClient; // "강남역 근처"처럼 다른 곳 이름 → 좌표 (카카오 검색, 공통)

    /** 빈칸 값: 내 위치는 항상, 다음 칸·여유는 남은 일정이 있으면, 가는 길은 걸어가는 구간일 때만, 앞 결과는 이어지는 질문일 때만 */
    public AskSituation collect(long memberId, long tripId, Trip trip, double lat, double lng, List<String> prevPlaceIds) {
        StatusResponse status = statusService.getStatus(memberId, tripId, toLocation(lat, lng));
        AskSituation situation = new AskSituation();
        situation.setMe(toPoint(lat, lng));
        situation.setMeLat(lat);
        situation.setMeLng(lng);
        situation.setPrev(toPrev(prevPlaceIds));
        if (status.getArea() != null) {
            situation.setSlack(status.getArea().getSlackMin());
        }
        Stop nextStop = findNextStop(trip, status.getNext());
        if (nextStop == null) {
            return situation;
        }
        situation.setNext(toPoint(nextStop.getLat(), nextStop.getLng()));
        situation.setNextLat(nextStop.getLat());
        situation.setNextLng(nextStop.getLng());
        List<double[]> coords = status.getNext().getCoords();
        boolean hasRoute = coords != null && coords.size() >= 2;
        if (hasRoute && isWalkingToNext(trip, nextStop, lat, lng)) {
            situation.setRoute(toLine(coords));
        }
        return situation;
    }

    /** 지금 값이 있는 빈칸 (프롬프트에 "지금 쓸 수 있는 빈칸"으로 알려 줌) */
    public Set<String> findUsable(AskSituation situation) {
        Set<String> usable = new LinkedHashSet<>();
        if (situation.getRoute() != null) {
            usable.add(ROUTE);
        }
        usable.add(ME);
        if (situation.getNext() != null) {
            usable.add(NEXT);
        }
        if (situation.getSlack() != null) {
            usable.add(SLACK);
        }
        if (situation.getPrev() != null) {
            usable.add(PREV);
        }
        return usable;
    }

    /**
     * 다른 곳 기준으로 찾기: :me를 그곳 좌표로 바꾸고, 내 일정에 묶인 값(가는 길·다음 장소·여유)은 지움.
     * 그곳을 못 찾으면 false (상황은 그대로)
     */
    public boolean moveTo(AskSituation situation, String place) {
        double[] point = findPlacePoint(place, situation.getMeLat(), situation.getMeLng());
        if (point == null) {
            log.info("AI에게 묻기: 장소 이름 '{}'을 찾지 못함", place);
            return false;
        }
        situation.setMe(toPoint(point[0], point[1]));
        situation.setMeLat(point[0]);
        situation.setMeLng(point[1]);
        situation.setRoute(null);
        situation.setNext(null);
        situation.setNextLat(null);
        situation.setNextLng(null);
        situation.setSlack(null);
        return true;
    }

    /** 기준으로 삼은 곳 (moveTo가 바꿔 둔 :me 좌표). 화면이 "강남역에서 300m"처럼 그곳 기준 거리를 보여 줌 */
    public AskArea toArea(String place, AskSituation situation) {
        AskArea area = new AskArea();
        area.setName(place);
        area.setLat(situation.getMeLat());
        area.setLng(situation.getMeLng());
        return area;
    }

    // ---------------------------------------------------------------- 도우미

    /** 지금 상황의 다음 칸 (좌표 없으면 null) */
    private Stop findNextStop(Trip trip, NextRoute next) {
        if (next == null || next.getId() == null) {
            return null;
        }
        for (Stop stop : trip.getStops()) {
            if (next.getId().equals(stop.getId()) && stop.getLat() != null && stop.getLng() != null) {
                return stop;
            }
        }
        return null;
    }

    /** 다음 칸까지 걸어가는지 (길찾기와 같은 규칙: 고른 수단, 없으면 700m 안은 도보). 대중교통이면 "가는 길" 근처는 의미 없음 */
    private boolean isWalkingToNext(Trip trip, Stop nextStop, double lat, double lng) {
        double meters = Geo.distanceMeters(lat, lng, nextStop.getLat(), nextStop.getLng());
        return "walk".equals(routeClient.chooseMode(nextStop.getMode(), meters, trip.getTransports()));
    }

    /**
     * 장소 이름 → {위도, 경도}. "○○구·○○동"이면 지역 가운데, 아니면 역·건물·가게 키워드 검색 첫 번째(내 위치 쪽).
     * 카카오 검색에 내 위치를 보내는 건 괜찮아요 (Gemini에는 안 보냄). 못 찾거나 키가 없으면 null
     */
    private double[] findPlacePoint(String place, double myLat, double myLng) {
        try {
            if (place.endsWith("구") || place.endsWith("동")) {
                List<FoundArea> areas = locationSearchClient.searchAreas(place);
                if (!areas.isEmpty()) {
                    return new double[] {areas.get(0).getLat(), areas.get(0).getLng()};
                }
            }
            List<FoundLocation> locations = locationSearchClient.searchLocations(place, myLat, myLng);
            if (!locations.isEmpty()) {
                return new double[] {locations.get(0).getLat(), locations.get(0).getLng()};
            }
        } catch (ApiException e) { // 카카오 키가 없거나 호출 실패
            log.warn("AI에게 묻기: 장소 이름 검색 실패 - {}", e.getMessage());
        }
        return null;
    }

    private LocationRequest toLocation(double lat, double lng) {
        LocationRequest location = new LocationRequest();
        location.setLat(lat);
        location.setLng(lng);
        return location;
    }

    /** 앞 결과 id 목록 → "123,456" (빈 칸은 빼고 많아야 10개). 없으면 null = 이어지는 질문 아님 */
    private String toPrev(List<String> prevPlaceIds) {
        if (prevPlaceIds == null) {
            return null;
        }
        List<String> ids = new ArrayList<>();
        for (String id : prevPlaceIds) {
            if (id != null && !id.isBlank() && ids.size() < MAX_PREV_IDS) {
                ids.add(id.trim());
            }
        }
        return ids.isEmpty() ? null : String.join(",", ids);
    }

    /** 위도·경도 → 'SRID=4326;POINT(경도 위도)' (PostGIS는 경도가 먼저) */
    private String toPoint(double lat, double lng) {
        return "SRID=4326;POINT(" + lng + " " + lat + ")";
    }

    /** 길 좌표 [[위도, 경도], …] → 'SRID=4326;LINESTRING(경도 위도, …)' */
    private String toLine(List<double[]> coords) {
        StringBuilder line = new StringBuilder("SRID=4326;LINESTRING(");
        for (int i = 0; i < coords.size(); i++) {
            if (i > 0) {
                line.append(", ");
            }
            line.append(coords.get(i)[1]).append(' ').append(coords.get(i)[0]);
        }
        return line.append(')').toString();
    }
}
