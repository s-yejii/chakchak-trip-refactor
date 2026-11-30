package com.tripbiseo.live.service;

import static com.tripbiseo.common.exception.ApiException.fail;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.RecommendPlace;
import com.tripbiseo.live.dto.RecommendRequest;
import com.tripbiseo.live.dto.RecommendResponse;
import com.tripbiseo.trip.dto.OpenInfo;
import com.tripbiseo.trip.dto.Place;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.dto.Trip;
import com.tripbiseo.trip.service.PlaceService;

import lombok.RequiredArgsConstructor;

/**
 * ④ 근처 가게 추천 (POST /live/recommend). LiveServiceImpl이 채팅·추천·일정 넣기를 다 해서 "추천"만 따로 뺌.
 * 장소를 찾아서 줄 세우기만 하고 DB에 쓰지 않아요. LiveServiceImpl 안에서만 쓰는 도우미라 인터페이스 없이 @Component
 * (AlternativeApplier와 같은 방식). 머무는 시간 기본값(getStay)은 일정에 넣기도 같이 써요.
 */
@Component
@RequiredArgsConstructor
public class PlaceRecommender {

    private static final int MIN_RADIUS_M = 100;
    private static final int MAX_RADIUS_M = 3000;
    private static final int RECOMMEND_COUNT = 3;
    private static final int PRIOR_REVIEW_COUNT = 100;    // 보정 평점: 리뷰 100개 몫의 평균 평점을 섞음
    private static final double PRIOR_RATING = 4.6;       // 보정 평점: 섞는 평균 평점
    private static final int CAFE_STAY_MIN = 30;          // 카페·디저트·베이커리 30분, 아니면 60분 (API.md)
    private static final int OTHER_STAY_MIN = 60;
    private static final double WALK_METERS_PER_MIN = 75; // 도착 예상: 걸어서 분당 75m, 길 돌아감 1.3배
    private static final double ROAD_FACTOR = 1.3;
    private static final String FOOD_WORDS = ".*(식당|맛집|음식|밥|한식|중식|일식|양식|고기|분식).*";
    private static final String NOT_FOOD_WORDS = ".*(카페|디저트|베이커리|숙박|관광|문화|공원|쇼핑).*";
    private static final String DRINK_WORDS = ".*(주점|이자카야|호프|맥주|와인|포차|칵테일).*";

    private final PlaceService placeService;     // 반경 검색·영업 정보·장소 카드 (②)
    private final LiveTripReader liveTripReader; // 공통 오류 검사 + 진행 중인 여행 (④ 도우미)

    /**
     * 반경 안 추천 3곳: PostGIS 반경 검색 → 평점 없는 곳 빼기 → 보정 평점 순
     * → 도착할 때 닫힌 곳 빼기(closedSkipped) → 영업 정보
     */
    public RecommendResponse recommend(long memberId, long tripId, RecommendRequest request) {
        if (request.getRadius() == null) {
            throw fail(400, "radius 값이 필요해요.");
        }
        Trip trip = liveTripReader.getOngoingTrip(memberId, tripId, request.getLat(), request.getLng());
        if (request.getRadius() < MIN_RADIUS_M || request.getRadius() > MAX_RADIUS_M) {
            throw fail(400, "반경은 100m~3km예요.");
        }
        List<Place> candidates = findCandidates(request);
        int stay = getStay(request.getCategory());
        if (request.getSimilarTo() != null) {
            // 11/12: 놓친 예약과 비슷한 가게 (업종이 겹치는 곳만, 머무는 시간은 놓친 칸 그대로)
            Place missed = placeService.getPlace(request.getSimilarTo()); // 없으면 404
            candidates = keepSimilarPlaces(candidates, missed, trip);
            stay = getMissedStay(trip, missed, stay);
        }
        sortByRating(candidates);
        return pickOpenPlaces(candidates, stay, RECOMMEND_COUNT);
    }

    /** 카페·디저트·베이커리면 30분, 아니면 60분 (일정에 넣기도 같이 씀) */
    public int getStay(String category) {
        boolean isCafe = category != null && (category.contains("카페") || category.contains("디저트") || category.contains("베이커리"));
        return isCafe ? CAFE_STAY_MIN : OTHER_STAY_MIN;
    }

    // ---------------------------------------------------------------- 후보 찾기·줄 세우기

    /** 반경 안 후보 (평점 있는 곳만). 식당·술집은 분류 말이 여러 가지라 SQL은 전체로 찾고 여기서 거름 */
    private List<Place> findCandidates(RecommendRequest request) {
        String category = request.getCategory() == null ? "" : request.getCategory().trim();
        boolean isFood = category.matches(FOOD_WORDS);
        boolean isDrink = category.contains("술");
        String sqlCategory = isFood || isDrink || category.isEmpty() ? null : category;
        List<Place> candidates = new ArrayList<>();
        for (Place place : placeService.getNearbyPlaceList(request.getLat(), request.getLng(), request.getRadius(), sqlCategory)) {
            if (place.getRating() == null) {
                continue;
            }
            String placeCategory = place.getCategory() == null ? "" : place.getCategory();
            if (isFood && placeCategory.matches(NOT_FOOD_WORDS)) {
                continue;
            }
            if (isDrink && !placeCategory.matches(DRINK_WORDS)) {
                continue;
            }
            candidates.add(place);
        }
        return candidates;
    }

    /** 보정 평점 높은 순 정렬 (sort에 넘기는 규칙: 두 장소의 점수를 거꾸로 비교해서 큰 게 앞) */
    private void sortByRating(List<Place> places) {
        places.sort((first, second) -> Double.compare(getAdjustedRating(second), getAdjustedRating(first)));
    }

    /** 보정 평점: 리뷰가 적으면 평균(4.6) 쪽으로 당김 = (리뷰 수 × 평점 + 100 × 4.6) ÷ (리뷰 수 + 100). ② PlaceMapper SQL과 같은 식 */
    private double getAdjustedRating(Place place) {
        int reviewCount = place.getReviewCount() == null ? 0 : place.getReviewCount();
        double rating = place.getRating() == null ? 0 : place.getRating();
        return (reviewCount * rating + PRIOR_REVIEW_COUNT * PRIOR_RATING) / (reviewCount + PRIOR_REVIEW_COUNT);
    }

    /** 앞에서부터 보면서 도착할 때 열려 있는 곳 count개. 닫힌 곳은 세서 closedSkipped */
    private RecommendResponse pickOpenPlaces(List<Place> places, int stay, int count) {
        RecommendResponse response = new RecommendResponse();
        LocalDate today = Geo.now().toLocalDate();
        int closedSkipped = 0;
        for (Place place : places) {
            int walkMinutes = (int) Math.ceil(place.getDistance() * ROAD_FACTOR / WALK_METERS_PER_MIN);
            OpenInfo open = placeService.getOpenInfo(place, today, Geo.nowMinutes() + walkMinutes, stay);
            if (Boolean.FALSE.equals(open.getOpen())) {
                closedSkipped++;
                continue;
            }
            response.getPlaces().add(toRecommendPlace(place, open));
            if (response.getPlaces().size() == count) {
                break;
            }
        }
        response.setClosedSkipped(closedSkipped);
        return response;
    }

    /** 장소 카드 + 영업 정보 */
    private RecommendPlace toRecommendPlace(Place place, OpenInfo open) {
        RecommendPlace recommend = new RecommendPlace();
        recommend.setId(place.getId());
        recommend.setName(place.getName());
        recommend.setCategory(place.getCategory());
        recommend.setAddress(place.getAddress());
        recommend.setLat(place.getLat());
        recommend.setLng(place.getLng());
        recommend.setRating(place.getRating());
        recommend.setReviewCount(place.getReviewCount());
        recommend.setNaverUrl(placeService.getPlaceCard(place, null, null).getNaverUrl());
        recommend.setDistance((int) Math.round(place.getDistance()));
        recommend.setOpen(open.getOpen());
        recommend.setCloseAt(open.getCloseAt());
        recommend.setMinutesLeft(open.getMinutesLeft());
        recommend.setClosingSoon(Boolean.TRUE.equals(open.getClosingSoon()));
        return recommend;
    }

    // ---------------------------------------------------------------- 놓친 예약과 비슷한 가게 (11/12)

    /** 놓친 가게와 업종 낱말이 하나라도 겹치는 곳만. 이미 일정에 있는 곳(놓친 가게 포함)은 뺌 */
    private List<Place> keepSimilarPlaces(List<Place> candidates, Place missed, Trip trip) {
        Set<String> missedTypes = splitTypes(missed.getCategory());
        Set<String> inTripIds = new HashSet<>();
        for (Stop stop : trip.getStops()) {
            if (stop.getPlaceId() != null) {
                inTripIds.add(stop.getPlaceId());
            }
        }
        List<Place> similar = new ArrayList<>();
        for (Place place : candidates) {
            if (!inTripIds.contains(place.getId()) && hasCommonType(missedTypes, place.getCategory())) {
                similar.add(place);
            }
        }
        return similar;
    }

    /** biz_type("일식,초밥")을 낱말 묶음으로 */
    private Set<String> splitTypes(String bizType) {
        Set<String> types = new HashSet<>();
        if (bizType == null) {
            return types;
        }
        for (String word : bizType.split(",")) {
            if (word.isBlank()) {
                continue;
            }
            types.add(word.trim());
        }
        return types;
    }

    /** 낱말 묶음과 이 업종이 하나라도 겹치는지 */
    private boolean hasCommonType(Set<String> types, String bizType) {
        for (String word : splitTypes(bizType)) {
            if (types.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /** 놓친 칸에서 머물려던 시간 (일정에서 못 찾으면 기본값) */
    private int getMissedStay(Trip trip, Place missed, int defaultStay) {
        for (Stop stop : trip.getStops()) {
            if (missed.getId().equals(stop.getPlaceId()) && stop.getStay() != null) {
                return stop.getStay();
            }
        }
        return defaultStay;
    }
}
