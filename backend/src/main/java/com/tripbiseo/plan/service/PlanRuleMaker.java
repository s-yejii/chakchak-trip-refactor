package com.tripbiseo.plan.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.exception.ApiException;
import com.tripbiseo.common.util.Geo;
import com.tripbiseo.plan.dto.AiDraftStop;
import com.tripbiseo.plan.dto.FixedVisit;
import com.tripbiseo.plan.dto.PlanArea;
import com.tripbiseo.plan.dto.PlanConditions;
import com.tripbiseo.plan.dto.PlanGenerateResponse;
import com.tripbiseo.plan.dto.PlanStay;
import com.tripbiseo.trip.dto.OpenInfo;
import com.tripbiseo.trip.dto.Place;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.service.PlaceService;

import lombok.RequiredArgsConstructor;

/**
 * ③ 하루 칸 틀과 칸 채우기 (11/03). 고른 칩(종류)은 서버가 지키고, Gemini는 칸 안에서 고르기·이유만 맡아요.
 *   하루 틀: 정해 둔 칸(S1 10:00 관광·전시·쇼핑, S2 12:00 점심, S3 13:40 카페 …) 중 고른 종류가 있는 칸만
 *   칸 채우기: Gemini가 고른 곳이 조건(후보 안·칸 종류·안 겹침·도착 때 영업)을 지키면 그대로, 어기면 그 칸만 규칙으로
 *   규칙 = 칸 종류 후보 중 "점수 − 거리"가 가장 큰 곳 (영업 안 하는 곳 빼고)
 *   점수 = 보정 평점 + 고른 태그 가산점 (PlanCandidateFinder.scoreOf), 거리는 앞 장소(첫 장소는 출발지·숙소)에서 1km마다 0.3점 뺌
 *   11/04 가까운 곳 우선: 걸어서 15분 안이면 가산점, 1.5km 넘으면 더 뺌, 그날 첫 장소 쪽으로 되돌아가면 뺌. AI가 고른 곳도 2km 넘게 멀면 다시 고름
 * 숙소: 체크인 날 마지막 일정으로 넣고, 다음 날 첫 장소는 숙소에서 가까운 곳부터 (addStayStops · dayStartPoint)
 */
@Component
@RequiredArgsConstructor
public class PlanRuleMaker {

    private final PlaceService placeService;               // 영업시간 확인
    private final PlanCandidateFinder planCandidateFinder; // 꼭 갈 곳인지 · 종류 이름

    private static final double DISTANCE_PENALTY_PER_KM = 0.3; // 평점 0.3점 = 1km 더 가는 것과 같게 봄
    private static final int NEAR_WALK_M = 1125;               // 걸어서 15분 (시속 4.5km)
    private static final double NEAR_BONUS = 0.5;              // 그 안이면 더하는 점수
    private static final int FAR_FROM_M = 1500;                // 이보다 멀면
    private static final double FAR_PENALTY_PER_KM = 1.0;      // 넘은 1km마다 더 뺌
    private static final double BACKWARD_PENALTY = 0.5;        // 온 방향으로 되돌아가면 뺌
    private static final int MAX_CAFES_PER_DAY = 2;            // 하루 카페 수
    private static final int AI_PICK_LIMIT_M = 2000;           // AI가 고른 곳이 앞 장소에서 이보다 멀면 다시 고름
    private static final int TODAY_START_AFTER_MIN = 60;       // 오늘 출발이면 지금부터 1시간 뒤 칸부터
    private static final int TODAY_LAST_END_MIN = 23 * 60;     // 오늘 당겨 쓴 칸은 23:00 안에 끝나는 것만
    private static final int MIDDLE_DAY_START_MIN = 10 * 60;   // 여러 날 여행: 고른 시작 시각은 첫날만, 다른 날은 10:00부터 (11/06)
    private static final int MORNING_LIMIT_MIN = 12 * 60;      // 1일차 시작이 이 시각까지면 2일차부터도 같은 시각 (11/13)
    private static final int MIDDLE_DAY_END_MIN = 20 * 60;     // 고른 끝 시각은 마지막 날만, 다른 날은 20:00까지 (화면 기본값과 같음)
    private static final int BOARDING_TRAVEL_MIN = 40;         // 역·터미널·공항 고정 일정 앞은 40분 비움 (11/06 영등포 타임스퀘어→서울역 대중교통 42분 실측 기준)
    private static final int SLOT_GAP_MIN = 30;                // 당겨 쓴 칸 앞뒤 이동 여유
    private static final int TIME_STEP_MIN = 10;               // 당긴 시각은 10분 단위로 (17:43 → 17:50)
    private static final int PULL_LATEST_DAY_KIND_MIN = 19 * 60;   // 관광·전시·쇼핑 칸을 당겨 넣을 때 늦어도 이 시각에 시작
    private static final int PULL_LATEST_NIGHT_KIND_MIN = 21 * 60; // 맛집·카페·술집 칸은 이 시각까지
    private static final List<String> NIGHT_KINDS = List.of("food", "cafe", "bar");
    private static final int STAY_MIN = 30;                    // 숙소 칸 머무는 시간 (일정표 표시용)
    private static final int STAY_AFTER_LAST_MIN = 30;         // 마지막 일정이 끝나고 숙소까지 여유
    private static final int LATEST_STAY_MIN = 23 * 60 + 30;   // 숙소 칸은 늦어도 23:30
    private static final String CAFE_KIND = "cafe";
    private static final List<String> DEFAULT_KINDS = List.of("food", CAFE_KIND);
    private static final List<String> ALWAYS_KINDS = List.of("food", CAFE_KIND, "tour"); // 고른 것과 상관없이 넣는 밥·카페·들를 곳
    private static final int LUNCH_START_MIN = 11 * 60 + 30;   // 점심 칸은 이 사이에 시작 (시작·끝 시간을 고른 경우)
    private static final int LUNCH_END_MIN = 13 * 60 + 30;
    private static final int DINNER_START_MIN = 17 * 60 + 30;  // 저녁 칸
    private static final int DINNER_END_MIN = 19 * 60 + 30;
    private static final int BAR_FROM_MIN = 18 * 60;           // 술집 칸은 이때부터
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PlanRuleMaker.class); // 서버 기록 (AI가 고른 곳을 바꾼 이유)
    private static final String GU_SUFFIX = "구";
    private static final List<String> SIGHT_FAMILY = List.of("tour", "culture"); // 볼거리끼리는 서로 칸을 바꿔 써도 됨
    private static final int MEAL_APART_MIN = 120;             // 밥과 밥 사이는 적어도 2시간 (11/14)
    private static final int MAX_EXTEND_MIN = 20;              // 가까운 곳이면 앞 곳에 더 머무는 최대 분 (11/14)
    private static final int TIMED_GAP_MIN = 20;               // 칸 사이 이동 여유
    private static final int MIN_SLOT_MIN = 40;                // 남은 시간이 이보다 적으면 칸을 안 만듦
    private static final String FOOD_KIND = "food";
    private static final int DEFAULT_KEPT_STAY_MIN = 60;       // 담은 곳의 머무는 분을 모를 때
    private static final String BAR_KIND = "bar";
    // 종류별 머무는 분 (11/12: 카페 60→50, 관광 80→70, 전시 90, 쇼핑 60. 예전엔 밥·카페·술집 말고는 다 80분)
    private static final Map<String, Integer> KIND_STAY_MIN = Map.of(FOOD_KIND, 70, CAFE_KIND, 50, BAR_KIND, 90, "tour", 70, "culture", 90, "shop", 60);
    private static final int OTHER_STAY_MIN = 70;
    private static final int CHOSEN_KIND_EXTRA_MIN = 15;       // "어디 위주로"에서 고른 맛집·카페는 더 오래 (11/06)
    private static final int SHORTEST_STAY_MIN = 40;           // 동행에 맞춰 줄여도 이보다 짧게는 안 함
    private static final int DEFAULT_EXTRA_STAY_MIN = 90;      // 꼭 갈 곳·고정 일정의 머무는 분을 모를 때
    private static final int OPEN_MOVE_STEP_MIN = 15;          // 꼭 갈 곳이 문을 안 열었으면 이만큼씩 뒤로 (11/06)
    private static final int OPEN_MOVE_LATEST_MIN = 21 * 60;   // 이 시각까지만 미뤄 봄
    private static final String MOVE_CATEGORY = "교통";         // 역·터미널 예약을 칸 만들 때 쓰는 분류 (11/12)
    private static final String MOVE_KIND = "move";
    private static final int SAME_SPOT_M = 50;                 // 같은 종류가 이 안이면 같은 곳으로 봄 (11/12)
    private static final List<String> FALLBACK_KINDS = List.of("tour", "culture", "shop", "cafe"); // 볼거리 칸이 빌 때 넣어 볼 종류 (11/12)

    // 하루 칸: "시각/머무는 분/이 칸에 넣을 종류(앞이 먼저)". 고른 종류가 하나도 없는 칸은 건너뜀
    // 칸 사이는 이동 20~40분을 비워 둠 (10:00~11:30 → 12:00 점심)
    private static final List<String> DAY_SLOTS = List.of(
            "10:00/90/tour,culture,shop",
            "12:00/70/food",
            "13:40/60/cafe,culture,tour",
            "15:10/80/culture,tour,shop",
            "16:50/60/shop,tour,culture,cafe", // 카페는 13:40에 이미 있으니 볼거리가 없을 때만
            "18:30/80/food",
            "20:30/90/bar");
    // 한 종류만 골랐을 때는 그 종류로 하루 3곳
    private static final Map<String, List<String>> SINGLE_SLOTS = Map.of(
            "food", List.of("11:30/70", "15:00/50", "18:30/80"),
            "cafe", List.of("11:00/60", "14:00/60", "17:00/60"),
            "bar", List.of("18:00/90", "20:00/90", "22:00/60"),
            "tour", List.of("10:30/90", "13:30/90", "16:00/90"),
            "culture", List.of("10:30/90", "13:30/90", "16:00/80"),
            "shop", List.of("11:00/80", "14:00/80", "16:30/80"));

    /** 사용자가 고른 종류 그대로 (없으면 맛집·카페) */
    public List<String> chosenKindsOf(PlanConditions conditions) {
        return conditions.getKinds() == null || conditions.getKinds().isEmpty() ? DEFAULT_KINDS : conditions.getKinds();
    }

    /** 일정에 넣을 종류: 고른 종류 + 밥·카페·들를 곳 (고른 건 "위주"라서 끼니와 산책할 곳은 항상 넣음). 빼 달라고 한 종류는 안 넣음 */
    public List<String> kindsOf(PlanConditions conditions) {
        List<String> kinds = new ArrayList<>(chosenKindsOf(conditions));
        for (String kind : ALWAYS_KINDS) {
            boolean isAvoided = conditions.getAvoidKinds() != null && conditions.getAvoidKinds().contains(kind);
            if (!isAvoided && !kinds.contains(kind)) {
                kinds.add(kind);
            }
        }
        return kinds;
    }

    /** 오늘 출발인데 지금 시각으로는 넣을 칸이 하나도 없는지 (밤늦게 만들 때) */
    public boolean isTodayOver(PlanConditions conditions) {
        if (hasDayTime(conditions)) {
            return false; // 사용자가 시작·끝 시간을 직접 골랐으면 그대로
        }
        for (String[] slot : pullToNow(getSlotList(conditions))) {
            if (slot != null) {
                return false;
            }
        }
        return true;
    }

    /** 하루 칸 목록: [넣을 종류들(쉼표), "HH:mm", 머무는 분]. 칸 번호는 순서대로 S1, S2 … */
    public List<String[]> getSlotList(PlanConditions conditions) {
        return getSlotList(conditions, 1);
    }

    /** 그날 칸 목록 (담은 곳이 있으면 그 시간은 비워 둠) */
    private List<String[]> getSlotList(PlanConditions conditions, int day) {
        if (hasDayTime(conditions)) {
            int start = day == 1 ? Geo.toMinutes(conditions.getStartTime()) : laterDayStartMin(conditions, day);
            int end = day == lastDayOf(conditions) ? Geo.toMinutes(conditions.getEndTime()) : MIDDLE_DAY_END_MIN;
            // 담은 곳 + 그날 예약(고정 일정)을 피해서 칸을 만듦 (11/12: 예약 시간은 빼고 칸을 만들다 보니 19:00 회식과 겹친 저녁 칸이 통째로 빠져 오후가 비었어요)
            List<Stop> blocks = keptOfDay(conditions, day);
            blocks.addAll(fixedBlocksOfDay(conditions, day));
            blocks.sort((first, second) -> first.getTime().compareTo(second.getTime())); // 시각 글자 순
            return timedSlotsOf(conditions, start, end, blocks);
        }
        boolean isCafeChosen = conditions.getKinds() != null && conditions.getKinds().contains(CAFE_KIND);
        return slotsOf(kindsOf(conditions), isCafeChosen);
    }

    /**
     * 날마다 칸 채우기. picks = Gemini가 고른 것 (Gemini가 안 되면 꼭 갈 곳·고정 일정만).
     * 칸 없이 온 것(꼭 갈 곳·시간 고정)은 그 시각 그대로 두고, 그 시간과 겹치는 칸은 비움.
     * 칸마다 Gemini가 고른 곳이 조건을 어기면 그 칸만 규칙으로 다시 고르고, 바꾼 수·못 채운 종류는 warnings에 적음
     * 11/04: lastDayEndMin(끝 장소로 가야 해서 마지막 날 일정이 끝나야 하는 시각, 없으면 null) 뒤 칸은 비움,
     *        maxWalkMeters(한 번에 걷는 거리 상한, 없으면 null)보다 먼 곳은 가까운 곳이 하나도 없을 때만 고름
     */
    public List<AiDraftStop> fillSlots(PlanConditions conditions, Map<String, Place> candidates, Map<String, Double> scores,
                                       int days, String startDate, List<AiDraftStop> picks, List<String> warnings,
                                       Integer lastDayEndMin, Integer maxWalkMeters) {
        List<AiDraftStop> extras = new ArrayList<>();
        Map<String, AiDraftStop> slotPicks = new HashMap<>(); // "1/S2"(날/칸) → Gemini가 고른 것
        for (AiDraftStop pick : picks) {
            if (isUserNamed(pick, conditions, candidates)) {
                pick.setSlot(null);
                extras.add(pick); // 사용자가 말한 곳은 칸에 넣지 않고 그 시각에 (칸 종류 검사에 걸려 빠지지 않게, 11/06)
            } else if (pick.getSlot() == null || pick.getSlot().isBlank()) {
                continue; // 칸 없이 오는 건 사용자가 말한 곳만 (Gemini가 멋대로 더한 곳은 뺌)
            } else {
                slotPicks.put(dayOf(pick) + "/" + pick.getSlot().trim().toUpperCase(), pick);
            }
        }
        clampToHours(conditions, days, extras);
        moveToOpenTimes(extras, candidates, startDate, conditions, days);
        List<AiDraftStop> stops = new ArrayList<>(extras);
        Set<String> used = new HashSet<>();
        for (AiDraftStop extra : extras) {
            if (extra.getId() != null) {
                used.add(extra.getId());
            }
            addUsedByName(extra.getName(), candidates, used); // 번호 없이 이름만 온 곳도 칸에 또 안 들어가게
        }
        int replaced = 0;
        List<PlanArea> areas = orderAreas(conditions, startDate, candidates);
        for (int day = 1; day <= days; day++) {
            Integer dayEndMin = day == days ? lastDayEndMin : null; // 끝 장소 마감은 마지막 날만
            replaced += fillDay(conditions, candidates, scores, startDate, day, days, areas, extras, slotPicks, used, stops, dayEndMin, maxWalkMeters);
        }
        if (replaced > 0) {
            // 11/12: "AI가 틀렸다"처럼 읽혀서, 서버가 확인하고 바꾼 일로 말함
            warnings.add("영업시간·이동 거리를 확인해 " + replaced + "곳을 문 연 곳·가까운 곳으로 바꿨어요");
        }
        removeOutsideHours(conditions, candidates, days, stops);
        addMissingKindWarnings(conditions, candidates, stops, warnings);
        return stops;
    }

    /**
     * 꼭 갈 곳(고정 일정 말고)이 고른 시간 밖에 오면 시간 안으로 옮김 (Gemini가 15:00 시작인데 14:00에 둔 경우, 11/06).
     * 겹치면 다음 단계(moveToOpenTimes)가 뒤로 밀어요
     */
    private void clampToHours(PlanConditions conditions, int days, List<AiDraftStop> extras) {
        if (!hasDayTime(conditions)) {
            return;
        }
        for (AiDraftStop extra : extras) {
            if (Boolean.TRUE.equals(extra.getFixed()) || extra.getTime() == null || !extra.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            int day = dayOf(extra);
            int start = day == 1 ? Geo.toMinutes(conditions.getStartTime()) : laterDayStartMin(conditions, day);
            int end = day == days ? Geo.toMinutes(conditions.getEndTime()) : MIDDLE_DAY_END_MIN;
            int stay = extra.getStay() == null ? DEFAULT_EXTRA_STAY_MIN : extra.getStay();
            int time = Math.max(start, Math.min(Geo.toMinutes(extra.getTime()), end - stay));
            extra.setTime(Geo.toHhmm(time));
        }
    }

    /**
     * 고른 시간 밖의 칸을 뺌 (사용자가 말한 곳·고정 일정은 그대로). 15:00 시작인데 14:00 칸이 들어오던 문제 (11/06)
     * 시작은 첫날만, 끝은 마지막 날만 (getSlotList와 같은 기준)
     */
    private void removeOutsideHours(PlanConditions conditions, Map<String, Place> candidates, int days, List<AiDraftStop> stops) {
        if (!hasDayTime(conditions)) {
            return;
        }
        List<AiDraftStop> outside = new ArrayList<>();
        for (AiDraftStop stop : stops) {
            if (Boolean.TRUE.equals(stop.getFixed()) || isUserNamed(stop, conditions, candidates) || stop.getTime() == null) {
                continue;
            }
            int day = dayOf(stop);
            int start = day == 1 ? Geo.toMinutes(conditions.getStartTime()) : laterDayStartMin(conditions, day);
            int end = day == days ? Geo.toMinutes(conditions.getEndTime()) : MIDDLE_DAY_END_MIN;
            int stopStart = Geo.toMinutes(stop.getTime());
            int stay = stop.getStay() == null ? 0 : stop.getStay();
            if (stopStart < start || stopStart + stay > end) {
                outside.add(stop);
            }
        }
        stops.removeAll(outside);
    }

    /** 역·터미널·공항 고정 일정인지 (PlanServiceImpl.isBoardingPlace와 같은 기준) */
    private boolean isBoardingExtra(AiDraftStop extra) {
        if (!Boolean.TRUE.equals(extra.getFixed()) || extra.getName() == null) {
            return false;
        }
        String name = extra.getName().replace("KTX", "").replace("SRT", "").trim();
        return name.endsWith("역") || name.contains("터미널") || name.contains("공항");
    }

    /**
     * 숙소: 체크인 날 마지막 일정 뒤에 숙소 칸 (마지막 일정 끝 + 거기서 숙소까지 이동 분, 체크인 시각보다 이르지 않게, 23:30까지).
     * 11/14: 예전엔 늘 30분을 더해서 끝 21:00인데 숙소 칸이 21:30이 됐어요 → 실제 거리로 어림 (가까우면 5~10분)
     */
    public void addStayStops(PlanGenerateResponse response, PlanConditions conditions, int days) {
        if (conditions.getStays() == null) {
            return;
        }
        for (PlanStay stay : conditions.getStays()) {
            int day = dayOf(response.getStartDate(), stay.getCheckInDate());
            if (day < 1 || day > days || stay.getLat() == null) {
                continue; // 여행 기간 밖이거나 위치가 없는 숙소
            }
            int clock = stay.getCheckInTime() == null ? 0 : Geo.toMinutes(stay.getCheckInTime());
            double[] stayPoint = new double[] {stay.getLat(), stay.getLng()};
            trimLastStopForStay(response.getStops(), day, stayPoint, dayEndOf(conditions, day, days, null));
            for (Stop stop : response.getStops()) {
                if (stop.getDay() == day) {
                    int move = stop.getLat() == null ? STAY_AFTER_LAST_MIN : PlanTravelTime.minutesBetween(new double[] {stop.getLat(), stop.getLng()}, stayPoint);
                    clock = Math.max(clock, roundUp(Geo.toMinutes(stop.getTime()) + stop.getStay() + move));
                }
            }
            response.getStops().add(toStayStop(stay, day, Math.min(clock, LATEST_STAY_MIN)));
        }
    }

    /**
     * 숙소 칸이 하루 끝 시각을 넘지 않게 (11/17): 그날 마지막 칸이 끝나고 숙소까지 가면 하루 끝을 넘을 때,
     * 마지막 칸이 예약(고정)이 아니면 머무는 시간을 줄여요 (SHORTEST_STAY_MIN보다 짧게는 안 함).
     * 예약이 늦게 끝나면(19:00 회식 120분) 숙소가 하루 끝보다 늦는 건 실제로 그렇게 가야 해서 그대로 둬요
     */
    void trimLastStopForStay(List<Stop> stops, int day, double[] stayPoint, int dayEnd) {
        Stop last = null;
        for (Stop stop : stops) {
            if (stop.getDay() == day && stop.getTime() != null && (last == null || endOf(stop) > endOf(last))) {
                last = stop;
            }
        }
        if (last == null || Boolean.TRUE.equals(last.getFixed()) || last.getLat() == null || last.getStay() == null) {
            return;
        }
        int move = PlanTravelTime.minutesBetween(new double[] {last.getLat(), last.getLng()}, stayPoint);
        int over = roundUp(endOf(last) + move) - dayEnd;
        if (over > 0) {
            last.setStay(Math.min(last.getStay(), Math.max(SHORTEST_STAY_MIN, last.getStay() - over))); // 원래보다 길어지지는 않게
        }
    }

    /**
     * 동선 정리(순서 바꾸기) 뒤 마지막 확인 (11/12): 날마다 시각 순으로 걸으며
     * 앞 일정 끝 + 이동 시간보다 일찍 시작하는 칸은 뒤로 밀고, 그 때문에 다음 예약(고정)까지 못 가면 머무는 시간을 줄이고,
     * 그래도 30분이 안 되면 그 칸을 뺌. 예약·숙소 칸은 시각을 안 바꿈
     */
    public void fixTravelTimes(PlanGenerateResponse response) {
        List<Stop> removed = new ArrayList<>();
        Map<Integer, List<Stop>> byDay = new HashMap<>();
        for (Stop stop : response.getStops()) {
            byDay.computeIfAbsent(stop.getDay(), key -> new ArrayList<>()).add(stop); // computeIfAbsent: 없으면 새 목록을 만들어 넣음
        }
        for (List<Stop> dayStops : byDay.values()) {
            dayStops.sort((first, second) -> first.getTime().compareTo(second.getTime()));
            fixDayTimes(dayStops, removed);
        }
        response.getStops().removeAll(removed);
    }

    private void fixDayTimes(List<Stop> dayStops, List<Stop> removed) {
        Stop previous = null;
        for (int i = 0; i < dayStops.size(); i++) {
            Stop stop = dayStops.get(i);
            if (previous == null || isLocked(stop)) {
                previous = stop;
                continue;
            }
            int earliest = roundUp(endOf(previous) + PlanTravelTime.minutesBetween(pointOf(previous), pointOf(stop)));
            int start = Math.max(Geo.toMinutes(stop.getTime()), earliest);
            Stop nextLocked = nextLocked(dayStops, i);
            int latestEnd = nextLocked == null ? Integer.MAX_VALUE
                    : Geo.toMinutes(nextLocked.getTime()) - PlanTravelTime.minutesBetween(pointOf(stop), pointOf(nextLocked));
            int stay = Math.min(stop.getStay() == null ? 0 : stop.getStay(), latestEnd - start);
            if (stay < SHORTEST_STAY_MIN) {
                removed.add(stop); // 이동까지 넣으면 들를 시간이 없음
                continue;
            }
            stop.setTime(Geo.toHhmm(start));
            stop.setStay(stay);
            previous = stop;
        }
    }

    /** 시각을 바꾸면 안 되는 칸: 예약(고정)·숙소 */
    private boolean isLocked(Stop stop) {
        return Boolean.TRUE.equals(stop.getFixed()) || "숙소".equals(stop.getCategory());
    }

    private Stop nextLocked(List<Stop> dayStops, int index) {
        for (int k = index + 1; k < dayStops.size(); k++) {
            if (isLocked(dayStops.get(k))) {
                return dayStops.get(k);
            }
        }
        return null;
    }

    private int endOf(Stop stop) {
        return Geo.toMinutes(stop.getTime()) + (stop.getStay() == null ? 0 : stop.getStay());
    }

    private double[] pointOf(Stop stop) {
        return stop.getLat() == null || stop.getLng() == null ? null : new double[] {stop.getLat(), stop.getLng()};
    }

    // ---------------------------------------------------------------- 도우미

    /** 마지막 날 번호 (끝 날짜가 없으면 1). 15:00 시작·19:00 끝이 둘째 날 오전까지 막지 않게 (11/06) */
    private int lastDayOf(PlanConditions conditions) {
        if (conditions.getStartDate() == null || conditions.getEndDate() == null) {
            return 1;
        }
        return (int) ChronoUnit.DAYS.between(LocalDate.parse(conditions.getStartDate()), LocalDate.parse(conditions.getEndDate())) + 1;
    }

    /** 시작·끝 시간을 골랐는지 */
    private boolean hasDayTime(PlanConditions conditions) {
        return conditions.getStartTime() != null && conditions.getEndTime() != null;
    }

    /**
     * 고른 시간 안에서 하루 칸 만들기 (11/04): 첫 칸은 시작 시각, 마지막 칸은 끝 시각 안에 끝남.
     * 시계를 앞으로 돌리며, 점심(11:30~13:30)·저녁(17:30~19:30) 때가 되면 식사 칸, 그 밖에는 볼거리·카페 칸
     */
    private List<String[]> timedSlotsOf(PlanConditions conditions, int startMin, int endMin, List<Stop> kept) {
        List<String> kinds = kindsOf(conditions);
        List<String[]> slots = new ArrayList<>();
        boolean hasFood = kinds.contains(FOOD_KIND);
        boolean isLunchDone = !hasFood || hasKeptMeal(kept, LUNCH_START_MIN, LUNCH_END_MIN);
        boolean isDinnerDone = !hasFood || hasKeptMeal(kept, DINNER_START_MIN, DINNER_END_MIN);
        String previous = "";
        int clock = startMin;
        while (endMin - clock >= MIN_SLOT_MIN) {
            Stop nextKept = nextKeptAfter(kept, clock);
            int limit = nextKept == null ? endMin : Geo.toMinutes(nextKept.getTime()) - TIMED_GAP_MIN; // 담은 곳 전에 끝나게
            if (nextKept != null && limit - clock < MIN_SLOT_MIN) {
                clock = roundUp(keptEndOf(nextKept) + TIMED_GAP_MIN); // 사이에 칸이 안 들어가면 담은 곳 뒤로
                previous = kindOfKept(nextKept);
                continue;
            }
            boolean isLunchTime = !isLunchDone && clock >= LUNCH_START_MIN && clock < LUNCH_END_MIN;
            boolean isDinnerTime = !isDinnerDone && clock >= DINNER_START_MIN && clock < DINNER_END_MIN;
            String slotKinds = isLunchTime || isDinnerTime ? FOOD_KIND : outingKindsOf(kinds, clock, previous);
            if (slotKinds.isEmpty()) {
                clock += TIME_STEP_MIN; // 넣을 볼거리가 없으면 다음 식사 때까지 기다림
                continue;
            }
            isLunchDone = isLunchDone || isLunchTime;
            isDinnerDone = isDinnerDone || isDinnerTime;
            int stay = Math.min(stayOfSlot(slotKinds, conditions), limit - clock);
            slots.add(new String[] {slotKinds, Geo.toHhmm(clock), String.valueOf(stay)});
            previous = slotKinds;
            clock = roundUp(clock + stay + TIMED_GAP_MIN);
        }
        return slots;
    }

    /** 그날 담은 곳 (시각 순). 시각이 없는 칸은 뺌 */
    private List<Stop> keptOfDay(PlanConditions conditions, int day) {
        List<Stop> kept = new ArrayList<>();
        if (conditions.getKeptStops() == null) {
            return kept;
        }
        for (Stop stop : conditions.getKeptStops()) {
            boolean isThisDay = (stop.getDay() == null ? 1 : stop.getDay()) == day;
            if (isThisDay && stop.getTime() != null && stop.getTime().matches("\\d{2}:\\d{2}")) {
                kept.add(stop);
            }
        }
        kept.sort((first, second) -> first.getTime().compareTo(second.getTime())); // 시각 글자 순
        return kept;
    }

    /**
     * 그날 예약(고정 일정)을 칸 만들 때 피할 자리로 (11/12). 머무는 분은 모르니 90분으로 봄.
     * 식사 시간대의 예약은 그 끼니로 셈 (예약은 대부분 식당). 역·터미널은 끼니가 아니게 분류를 "교통"으로
     */
    private List<Stop> fixedBlocksOfDay(PlanConditions conditions, int day) {
        List<Stop> blocks = new ArrayList<>();
        if (conditions.getFixed() == null) {
            return blocks;
        }
        for (FixedVisit fixed : conditions.getFixed()) {
            int fixedDay = fixed.getDay() == null ? 1 : fixed.getDay();
            if (fixedDay != day || fixed.getTime() == null || !fixed.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            Stop block = new Stop();
            block.setDay(day);
            block.setName(fixed.getName());
            block.setTime(fixed.getTime());
            block.setStay(DEFAULT_EXTRA_STAY_MIN);
            block.setCategory(isBoardingName(fixed.getName()) ? MOVE_CATEGORY : "");
            blocks.add(block);
        }
        return blocks;
    }

    /** 역·터미널·공항 이름인지 (isBoardingExtra와 같은 기준) */
    private boolean isBoardingName(String rawName) {
        if (rawName == null) {
            return false;
        }
        String name = rawName.replace("KTX", "").replace("SRT", "").trim();
        return name.endsWith("역") || name.contains("터미널") || name.contains("공항");
    }

    /** clock 뒤에 끝나는 첫 담은 곳 (없으면 null) */
    private Stop nextKeptAfter(List<Stop> kept, int clock) {
        for (Stop stop : kept) {
            if (keptEndOf(stop) > clock) {
                return stop;
            }
        }
        return null;
    }

    private int keptEndOf(Stop stop) {
        return Geo.toMinutes(stop.getTime()) + (stop.getStay() == null ? DEFAULT_KEPT_STAY_MIN : stop.getStay());
    }

    /** 이 시간대에 담아 둔 식사가 있는지 */
    private boolean hasKeptMeal(List<Stop> kept, int fromMin, int toMin) {
        for (Stop stop : kept) {
            int start = Geo.toMinutes(stop.getTime());
            if (start >= fromMin && start < toMin && FOOD_KIND.equals(kindOfKept(stop))) {
                return true;
            }
        }
        return false;
    }

    /** 담은 곳의 종류: 우리 DB에 있으면 그 종류, 없으면(카카오에서 찾은 곳) 분류 글자로 */
    private String kindOfKept(Stop stop) {
        if (stop.getPlaceId() != null) {
            try {
                return placeService.getPlace(stop.getPlaceId()).getKind();
            } catch (ApiException e) {
                // 없어진 장소면 아래 분류 글자로
            }
        }
        String category = stop.getCategory() == null ? "" : stop.getCategory();
        if (MOVE_CATEGORY.equals(category)) {
            return MOVE_KIND; // 역·터미널 예약은 끼니도 볼거리도 아님
        }
        if (category.matches(".*(카페|커피|디저트|베이커리).*")) {
            return CAFE_KIND;
        }
        return category.matches(".*(관광|문화|쇼핑|공원|산책|거리).*") ? "tour" : FOOD_KIND;
    }

    /** 식사 때가 아닌 칸의 종류 (앞이 먼저): 밤엔 술집, 식사 뒤엔 카페, 오전엔 볼거리. 카페 다음에 또 카페는 안 넣음 */
    private String outingKindsOf(List<String> kinds, int clock, String previous) {
        if (kinds.contains(BAR_KIND) && clock >= BAR_FROM_MIN && !previous.equals(BAR_KIND)) {
            return BAR_KIND;
        }
        List<String> order = previous.equals(FOOD_KIND) ? List.of(CAFE_KIND, "culture", "tour", "shop") : List.of("tour", "culture", "shop", CAFE_KIND);
        List<String> chosen = new ArrayList<>();
        for (String kind : order) {
            boolean isCafeAgain = kind.equals(CAFE_KIND) && previous.equals(CAFE_KIND);
            if (kinds.contains(kind) && !isCafeAgain) {
                chosen.add(kind);
            }
        }
        return String.join(",", chosen);
    }

    /**
     * 칸의 첫 종류로 머무는 분 (11/06): 기본 분 + "어디 위주로"에서 고른 맛집·카페면 15분 + 누구랑에 따라 더하거나 뺌.
     * 맛집·카페를 골랐다는 건 거기에 시간을 더 쓰고 싶다는 뜻이라서
     */
    private int stayOfSlot(String slotKinds, PlanConditions conditions) {
        String kind = slotKinds.split(",")[0];
        int stay = KIND_STAY_MIN.getOrDefault(kind, OTHER_STAY_MIN);
        boolean isChosen = conditions.getKinds() != null && conditions.getKinds().contains(kind);
        if (isChosen && (FOOD_KIND.equals(kind) || CAFE_KIND.equals(kind))) {
            stay += CHOSEN_KIND_EXTRA_MIN;
        }
        stay += companionExtraMin(conditions.getCompanion(), kind);
        return Math.max(SHORTEST_STAY_MIN, stay);
    }

    /**
     * 누구랑에 따라 더하는 분 (11/06). 워크숍: 회식·카페 길게 / 친구: 밥·카페 조금 길게 / 연인: 카페 길게 /
     * 가족: 밥 조금 길게 / 아이와: 오래 못 머물러서 짧게 / 혼자: 밥·카페 짧게
     */
    private int companionExtraMin(String companion, String kind) {
        boolean isFood = FOOD_KIND.equals(kind) || BAR_KIND.equals(kind);
        boolean isCafe = CAFE_KIND.equals(kind);
        if ("워크숍".equals(companion)) {
            return isFood ? 30 : isCafe ? 20 : 0;
        }
        if ("친구".equals(companion)) {
            return isFood || isCafe ? 10 : 0;
        }
        if ("연인".equals(companion)) {
            return isCafe ? 20 : isFood ? 10 : 0;
        }
        if ("가족".equals(companion)) {
            return isFood ? 10 : 0;
        }
        if ("아이와".equals(companion)) {
            return -10;
        }
        if ("혼자".equals(companion)) {
            return isFood ? -20 : isCafe ? -10 : 0;
        }
        return 0;
    }

    /** 하루 칸 채우기. Gemini가 고른 곳을 규칙으로 바꾼 칸 수를 돌려줌 */
    private int fillDay(PlanConditions conditions, Map<String, Place> candidates, Map<String, Double> scores, String startDate,
                        int day, int days, List<PlanArea> areas, List<AiDraftStop> extras, Map<String, AiDraftStop> slotPicks, Set<String> used, List<AiDraftStop> stops,
                        Integer dayEndMin, Integer maxWalkMeters) {
        LocalDate date = LocalDate.parse(startDate).plusDays(day - 1);
        boolean isToday = date.equals(Geo.now().toLocalDate());
        List<Stop> kept = keptOfDay(conditions, day);
        double[] point = dayStartPoint(conditions, startDate, day, candidates);
        double[] firstPoint = null; // 그날 첫 장소 (하루 동선의 방향을 정해요)
        String lastKind = "";       // 앞 칸 종류 (카페 연달아 안 가게)
        int cafeCount = 0;          // 오늘 넣은 카페 수
        if (!kept.isEmpty() && realStartOf(conditions, startDate, day) == null) {
            point = new double[] {kept.get(0).getLat(), kept.get(0).getLng()}; // 담은 곳 근처부터
        }
        for (Stop stop : kept) {
            cafeCount += CAFE_KIND.equals(kindOfKept(stop)) ? 1 : 0;
        }
        List<String[]> slots = getSlotList(conditions, day);
        if (isToday && !hasDayTime(conditions)) {
            slots = pullToNow(slots); // 오늘 출발이면 지난 칸을 버리지 않고 남은 시간으로 당김 (11/04)
        }
        int replaced = 0;
        // 11/12 이동 시간: 앞 일정이 끝나는 분. 출발지를 정했으면 첫 칸도 출발지에서 오는 시간만큼 늦게 시작 (모르면 -1 = 첫 칸은 그 시각 그대로)
        int prevEnd = realStartOf(conditions, startDate, day) != null && !slots.isEmpty() && slots.get(0) != null
                ? Geo.toMinutes(slots.get(0)[1]) : -1;
        int dayEnd = dayEndOf(conditions, day, days, dayEndMin);
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i) == null) {
                continue; // 오늘 남은 시간에 못 들어가는 칸
            }
            int start = Geo.toMinutes(slots.get(i)[1]);
            Stop keptBefore = lastKeptBefore(kept, start);
            if (keptBefore != null && (firstPoint == null || isLater(keptBefore, stops, day, start))) {
                point = new double[] {keptBefore.getLat(), keptBefore.getLng()}; // 바로 앞이 담은 곳이면 거기서 가까운 곳
                firstPoint = firstPoint == null ? point : firstPoint;
                lastKind = kindOfKept(keptBefore);
                prevEnd = Math.max(prevEnd, keptEndOf(keptBefore));
            }
            AiDraftStop extraBefore = lastExtraBefore(extras, day, start);
            if (extraBefore != null && extraEndOf(extraBefore) > prevEnd) { // 바로 앞이 예약이면 예약이 끝난 뒤, 예약 자리에서 출발
                prevEnd = extraEndOf(extraBefore);
                Place extraPlace = locateExtra(extraBefore, candidates);
                point = extraPlace == null || extraPlace.getLat() == null ? point : new double[] {extraPlace.getLat(), extraPlace.getLng()};
            }
            List<String> slotKinds = withoutExtraCafe(Arrays.asList(slots.get(i)[0].split(",")), lastKind, cafeCount);
            if (isNearUserMeal(extras, candidates, day, start)) {
                slotKinds = withoutMeal(slotKinds, lastKind, cafeCount); // 꼭 갈 식당·예약 식당 앞뒤 2시간엔 또 밥 안 먹게 (11/14)
            }
            int stay = Integer.parseInt(slots.get(i)[2]);
            boolean isAfterEnd = dayEndMin != null && start + stay > dayEndMin; // 끝 장소로 가야 해서 못 쓰는 칸
            if (isAfterEnd || overlapsExtra(extras, day, start, stay)) {
                continue; // 마감 뒤이거나 꼭 갈 곳·고정 일정과 겹치는 칸
            }
            AiDraftStop pick = slotPicks.get(day + "/S" + (i + 1));
            // 여러 구면 이 칸은 정해진 구의 후보에서 먼저 (없으면 전체)
            Map<String, Place> slotCandidates = candidatesOfSlot(candidates, areas, singleGuOf(conditions), (day - 1) * slots.size() + i, days * slots.size());
            Set<String> blocked = withNearSameKind(used, candidates, stops); // 11/12 같은 곳 다른 이름(남대문·숭례문, DDP·역사문화공원)이 또 안 들어가게
            Place place = pick == null ? null : checkPick(pick, slotKinds, slotCandidates, blocked, conditions, date, start, stay, point, maxWalkMeters);
            String reason = place == null ? null : pick.getReason();
            if (pick != null && place == null) {
                replaced++;
            }
            for (int k = 0; place == null && k < slotKinds.size(); k++) { // 이 칸에 넣을 종류를 앞에서부터 (걷는 거리 안에서)
                place = pickBest(slotCandidates, scores, blocked, slotKinds.get(k), point, firstPoint, date, start, stay, maxWalkMeters);
            }
            for (int k = 0; place == null && slotCandidates != candidates && k < slotKinds.size(); k++) { // 그 구에 없으면 다른 구에서
                place = pickBest(candidates, scores, blocked, slotKinds.get(k), point, firstPoint, date, start, stay, maxWalkMeters);
            }
            for (int k = 0; place == null && maxWalkMeters != null && k < slotKinds.size(); k++) { // 가까운 곳이 없으면 거리 제한 없이
                place = pickBest(candidates, scores, blocked, slotKinds.get(k), point, firstPoint, date, start, stay, null);
            }
            if (place == null && !slotKinds.contains(FOOD_KIND)) {
                // 11/12 빈 칸 채우기: 볼거리 칸에 넣을 곳이 없으면 산책·카페 중 아직 안 쓴 곳으로 (끼니 칸은 그대로)
                List<String> fallback = withoutExtraCafe(FALLBACK_KINDS, lastKind, cafeCount);
                for (int k = 0; place == null && k < fallback.size(); k++) {
                    place = pickBest(candidates, scores, blocked, fallback.get(k), point, firstPoint, date, start, stay, null);
                }
            }
            if (place == null) {
                continue; // 넣을 종류 후보가 다 떨어짐
            }
            // 11/12 실제 시각: 앞 일정 끝 + 이동 시간보다 이르지 않게, 다음 예약(+ 거기까지 이동)·하루 끝 전에 끝나게 머무는 시간을 줄임
            double[] placePoint = new double[] {place.getLat(), place.getLng()};
            int travel = PlanTravelTime.minutesBetween(point, placePoint);
            int actualStart = prevEnd < 0 ? start : roundUp(Math.max(start, prevEnd + travel));
            if (prevEnd >= 0) {
                extendLastStay(stops, candidates, day, date, prevEnd, actualStart - travel); // 바로 옆이면 20분 띄우지 않고 앞 곳에 더 머묾 (11/14)
            }
            int latestEnd = Math.min(dayEnd, nextExtraLimit(extras, candidates, day, actualStart, placePoint));
            int actualStay = Math.min(Math.min(stay, latestEnd - actualStart), minutesUntilClose(place, date, actualStart, stay));
            if (actualStay < SHORTEST_STAY_MIN) {
                continue; // 이동까지 넣으면 이 칸은 시간이 모자람
            }
            stay = actualStay;
            prevEnd = actualStart + stay;
            used.add(place.getId());
            AiDraftStop stop = toDraftStop(place, day, Geo.toHhmm(actualStart), stay);
            stop.setReason(reason);
            stops.add(stop);
            point = new double[] {place.getLat(), place.getLng()};
            firstPoint = firstPoint == null ? point : firstPoint;
            lastKind = place.getKind();
            cafeCount += CAFE_KIND.equals(lastKind) ? 1 : 0;
        }
        return replaced;
    }

    /**
     * 실제 도착 시각에 닫을 때까지 남은 분 (11/14). 고를 때는 칸 시각으로 영업을 봤는데, 이동 시간 때문에 늦게 도착하면
     * 마감을 넘겼어요 (19:30 도착 40분 → 20:10, 마감 20:00). 닫혀 있으면 0, 모르면 stay 그대로
     */
    private int minutesUntilClose(Place place, LocalDate date, int start, int stay) {
        OpenInfo open = placeService.getOpenInfo(place, date, start, stay);
        if (Boolean.FALSE.equals(open.getOpen())) {
            return 0;
        }
        return open.getMinutesLeft() == null ? stay : open.getMinutesLeft();
    }

    /**
     * 칸 사이가 이동 시간보다 많이 남으면 앞 칸에 더 머물게 (11/14).
     * 칸은 20분 간격으로 미리 나눠 둬서, 57m 옆 가게로 가는데도 20분이 비었어요 → 그만큼(최대 20분) 앞 곳에 더 있어요.
     * 식사·예약 시각은 그대로라 뒤 칸이 당겨지지 않아요. 앞 곳이 그때 닫으면 늘리지 않음
     */
    private void extendLastStay(List<AiDraftStop> stops, Map<String, Place> candidates, int day, LocalDate date, int prevEnd, int leaveBy) {
        if (stops.isEmpty()) {
            return;
        }
        AiDraftStop last = stops.get(stops.size() - 1);
        if (dayOf(last) != day || last.getTime() == null || last.getStay() == null) {
            return;
        }
        int lastStart = Geo.toMinutes(last.getTime());
        if (lastStart + last.getStay() != prevEnd) {
            return; // 바로 앞이 예약·담은 곳이면 그대로
        }
        int spare = Math.min(MAX_EXTEND_MIN, (leaveBy - prevEnd) / TIME_STEP_MIN * TIME_STEP_MIN);
        Place place = last.getId() == null ? null : candidates.get(last.getId());
        if (spare < TIME_STEP_MIN || place == null || !isOpenFor(place, date, lastStart, last.getStay() + spare)) {
            return;
        }
        last.setStay(last.getStay() + spare);
    }

    /**
     * 이미 쓴 곳 + 이미 넣은 곳(여행 전체)과 50m 안의 같은 종류 후보 (11/12).
     * 이름은 달라도 같은 곳(관광특구 "남대문" 점과 숭례문, DDP와 동대문역사문화공원)이 연달아 들어가던 문제
     */
    private Set<String> withNearSameKind(Set<String> used, Map<String, Place> candidates, List<AiDraftStop> stops) {
        Set<String> blocked = new HashSet<>(used);
        for (AiDraftStop stop : stops) {
            Place placed = stop.getId() == null ? null : candidates.get(stop.getId()); // 다른 날 넣은 곳도 (1일차 DDP, 2일차 동대문역사문화공원)
            if (placed == null || placed.getLat() == null) {
                continue;
            }
            for (Place place : candidates.values()) {
                boolean isSameKind = place.getKind() != null && place.getKind().equals(placed.getKind());
                if (isSameKind && place.getLat() != null
                        && Geo.distanceMeters(place.getLat(), place.getLng(), placed.getLat(), placed.getLng()) <= SAME_SPOT_M) {
                    blocked.add(place.getId());
                }
            }
        }
        return blocked;
    }

    /** 그날 이 칸이 끝나야 하는 하루 끝 (끝 장소 마감이 있으면 그것, 시간을 골랐으면 고른 끝·다른 날 20:00, 아니면 23:00) */
    private int dayEndOf(PlanConditions conditions, int day, int days, Integer dayEndMin) {
        if (dayEndMin != null) {
            return dayEndMin;
        }
        if (!hasDayTime(conditions)) {
            return TODAY_LAST_END_MIN;
        }
        return day == days ? Geo.toMinutes(conditions.getEndTime()) : MIDDLE_DAY_END_MIN;
    }

    /** start 전에 시작한 그날 마지막 꼭 갈 곳·예약 (없으면 null) */
    private AiDraftStop lastExtraBefore(List<AiDraftStop> extras, int day, int start) {
        AiDraftStop last = null;
        for (AiDraftStop extra : extras) {
            if (dayOf(extra) == day && extra.getTime() != null && extra.getTime().matches("\\d{2}:\\d{2}")
                    && Geo.toMinutes(extra.getTime()) < start && (last == null || extra.getTime().compareTo(last.getTime()) > 0)) {
                last = extra;
            }
        }
        return last;
    }

    /** 꼭 갈 곳·예약의 위치: 후보에 있으면 그것, 없으면(강남 예약처럼 고른 구 밖) 이름으로 우리 DB에서. 못 찾으면 null */
    private Place locateExtra(AiDraftStop extra, Map<String, Place> candidates) {
        Place place = findPlaceOf(extra, candidates);
        if (place != null || extra.getName() == null) {
            return place;
        }
        try {
            return placeService.getPlaceByName(extra.getName(), null, null);
        } catch (ApiException e) {
            return null; // 위치를 모르면 이동 시간은 기본 20분으로
        }
    }

    private int extraEndOf(AiDraftStop extra) {
        return Geo.toMinutes(extra.getTime()) + (extra.getStay() == null ? DEFAULT_EXTRA_STAY_MIN : extra.getStay());
    }

    /**
     * 이 칸이 늦어도 끝나야 하는 분: start 뒤 그날 첫 꼭 갈 곳·예약 시각 − 거기까지 이동 시간 (11/12).
     * 역·터미널은 타러 갈 시간(40분)과 비교해 더 긴 쪽. 뒤에 예약이 없으면 하루 끝까지
     */
    private int nextExtraLimit(List<AiDraftStop> extras, Map<String, Place> candidates, int day, int start, double[] from) {
        int limit = Integer.MAX_VALUE;
        for (AiDraftStop extra : extras) {
            if (dayOf(extra) != day || extra.getTime() == null || !extra.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            int extraStart = Geo.toMinutes(extra.getTime());
            if (extraStart <= start) {
                continue;
            }
            Place place = locateExtra(extra, candidates);
            int travel = place == null || place.getLat() == null ? TIMED_GAP_MIN
                    : PlanTravelTime.minutesBetween(from, new double[] {place.getLat(), place.getLng()});
            if (isBoardingExtra(extra)) {
                travel = Math.max(travel, BOARDING_TRAVEL_MIN);
            }
            limit = Math.min(limit, extraStart - travel);
        }
        return limit;
    }

    /** 후보 중 이름이 같은 곳을 이미 쓴 곳으로 */
    private void addUsedByName(String name, Map<String, Place> candidates, Set<String> used) {
        if (name == null) {
            return;
        }
        for (Place place : candidates.values()) {
            if (place.getId() != null && planCandidateFinder.isSameName(place.getName(), name)) {
                used.add(place.getId());
            }
        }
    }

    /**
     * 꼭 갈 곳·가능하면 갈 곳이 문을 열기 전(또는 닫은 뒤) 시각에 잡혔으면 15분씩 미뤄서 여는 시각에 맞춤 (11/06).
     * 시간 고정 일정은 사용자가 정한 시각이라 안 바꾸고, 영업시간을 모르는 곳·21시까지 못 찾으면 그대로 둠
     */
    private void moveToOpenTimes(List<AiDraftStop> extras, Map<String, Place> candidates, String startDate, PlanConditions conditions, int days) {
        for (AiDraftStop extra : extras) {
            Place place = findPlaceOf(extra, candidates);
            if (Boolean.TRUE.equals(extra.getFixed()) || place == null || extra.getTime() == null || !extra.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            LocalDate date = LocalDate.parse(startDate).plusDays(dayOf(extra) - 1);
            int stay = extra.getStay() == null ? DEFAULT_EXTRA_STAY_MIN : extra.getStay();
            int start = Geo.toMinutes(extra.getTime());
            int moved = start;
            while (moved <= OPEN_MOVE_LATEST_MIN && (!isOpenFor(place, date, moved, stay) || overlapsOtherExtra(extras, extra, moved, stay))) {
                moved += OPEN_MOVE_STEP_MIN;
            }
            int latest = latestStartOf(conditions, days, dayOf(extra), stay);
            if (moved > latest) {
                moved = findEarlierFreeTime(extras, extra, place, date, stay, conditions, latest); // 뒤로 밀다 하루가 끝나면 그날 앞쪽 빈 시간 (11/06)
            }
            if (moved != start && moved <= OPEN_MOVE_LATEST_MIN) {
                extra.setTime(Geo.toHhmm(moved));
            }
        }
    }

    /** 그날 이 칸을 시작할 수 있는 가장 늦은 시각: 고른 끝 시각(마지막 날) 또는 20:00 − 머묾. 시간을 안 골랐으면 미뤄 볼 수 있는 끝 */
    private int latestStartOf(PlanConditions conditions, int days, int day, int stay) {
        if (!hasDayTime(conditions)) {
            return OPEN_MOVE_LATEST_MIN;
        }
        int end = day == days ? Geo.toMinutes(conditions.getEndTime()) : MIDDLE_DAY_END_MIN;
        return end - stay;
    }

    /** 그날 시작부터 latest까지 15분씩 보며 열려 있고 안 겹치는 첫 시각. 없으면 OPEN_MOVE_LATEST_MIN + 1 (안 옮김) */
    private int findEarlierFreeTime(List<AiDraftStop> extras, AiDraftStop extra, Place place, LocalDate date, int stay,
                                    PlanConditions conditions, int latest) {
        int dayStart = dayOf(extra) != 1 ? laterDayStartMin(conditions, dayOf(extra))
                : !hasDayTime(conditions) ? MIDDLE_DAY_START_MIN : Geo.toMinutes(conditions.getStartTime());
        for (int time = dayStart; time <= latest; time += OPEN_MOVE_STEP_MIN) {
            if (isOpenFor(place, date, time, stay) && !overlapsOtherExtra(extras, extra, time, stay)) {
                return time;
            }
        }
        return OPEN_MOVE_LATEST_MIN + 1;
    }

    /** 일정 칸의 실제 장소: 번호로 찾고, 번호가 없으면 이름이 서로 포함되는 후보 */
    private Place findPlaceOf(AiDraftStop stop, Map<String, Place> candidates) {
        if (stop.getId() != null && candidates.get(stop.getId()) != null) {
            return candidates.get(stop.getId());
        }
        if (stop.getName() == null) {
            return null;
        }
        for (Place place : candidates.values()) {
            if (planCandidateFinder.isSameName(place.getName(), stop.getName())) {
                return place;
            }
        }
        return null;
    }

    /** 같은 날 다른 꼭 갈 곳·고정 일정과 시간이 겹치는지 (자기 자신은 뺌) */
    private boolean overlapsOtherExtra(List<AiDraftStop> extras, AiDraftStop self, int start, int stay) {
        List<AiDraftStop> others = new ArrayList<>(extras);
        others.remove(self);
        return overlapsExtra(others, dayOf(self), start, stay);
    }

    /** 사용자가 말한 곳인지: 이름이 고정 일정·꼭 갈 곳·가능하면 갈 곳에 있음 (Gemini가 붙인 fixed 표시는 믿지 않음) */
    private boolean isUserNamed(AiDraftStop pick, PlanConditions conditions, Map<String, Place> candidates) {
        Place place = pick.getId() == null ? null : candidates.get(pick.getId());
        String name = place != null ? place.getName() : pick.getName();
        return name != null && (isInNames(name, conditions.getMustVisit()) || isInNames(name, conditions.getWishVisit()) || isInFixed(name, conditions));
    }

    private boolean isInFixed(String name, PlanConditions conditions) {
        if (conditions.getFixed() == null) {
            return false;
        }
        for (FixedVisit fixed : conditions.getFixed()) {
            if (planCandidateFinder.isSameName(name, fixed.getName())) {
                return true;
            }
        }
        return false;
    }

    /** 이름이 서로 포함되면 같은 곳 */
    private boolean isInNames(String name, List<String> names) {
        if (names == null) {
            return false;
        }
        for (String item : names) {
            if (planCandidateFinder.isSameName(name, item) && !planCandidateFinder.isInnerSpot(name, item)) { // 띄어쓰기 무시 (11/06), 박물관 안 정원은 박물관이 아님 (11/14)
                return true;
            }
        }
        return false;
    }

    /** 고른 구를 출발지(없으면 첫 구)에서 가까운 순으로 이어 왔다 갔다 하지 않게. 하나 이하면 그대로 */
    private List<PlanArea> orderAreas(PlanConditions conditions, String startDate, Map<String, Place> candidates) {
        List<PlanArea> left = conditions.getAreas() == null ? new ArrayList<>() : new ArrayList<>(conditions.getAreas());
        if (left.size() < 2) {
            return left;
        }
        double[] point = conditions.getOriginLat() != null ? new double[] {conditions.getOriginLat(), conditions.getOriginLng()}
                : new double[] {left.get(0).getLat(), left.get(0).getLng()};
        List<PlanArea> ordered = new ArrayList<>();
        while (!left.isEmpty()) {
            PlanArea nearest = left.get(0);
            for (PlanArea area : left) {
                if (distanceTo(point, area) < distanceTo(point, nearest)) {
                    nearest = area;
                }
            }
            ordered.add(nearest);
            left.remove(nearest);
            point = new double[] {nearest.getLat(), nearest.getLng()};
        }
        return ordered;
    }

    private double distanceTo(double[] point, PlanArea area) {
        return Geo.distanceMeters(point[0], point[1], area.getLat(), area.getLng());
    }

    /**
     * 이 칸의 후보: 칸을 구 수만큼 나눠 차례로 그 구의 장소만. 그 구에 후보가 없으면 전체.
     * 11/16: 구를 하나만 골랐을 때도 그 구 장소 먼저 (예전엔 전체라 강남구 1박 2일의 2일차가 다리 건너 성수로만 갔어요)
     */
    private Map<String, Place> candidatesOfSlot(Map<String, Place> candidates, List<PlanArea> areas, String singleGu, int slotIndex, int slotTotal) {
        String name;
        if (areas.size() >= 2) {
            name = areas.get(slotIndex * areas.size() / slotTotal).getName();
        } else if (singleGu != null) {
            name = singleGu;
        } else {
            return candidates;
        }
        Map<String, Place> inArea = new LinkedHashMap<>();
        for (Place place : candidates.values()) {
            if (place.getAddress() != null && place.getAddress().contains(name)) {
                inArea.put(place.getId(), place);
            }
        }
        return inArea.isEmpty() ? candidates : inArea;
    }

    /** 고른 구가 하나면 그 이름 ("강남구"). 지도로 골랐으면 areas, 검색·말로 골랐으면 지역 글자의 마지막 낱말. 동·여러 구·모르면 null */
    String singleGuOf(PlanConditions conditions) {
        if (conditions.getAreas() != null && conditions.getAreas().size() == 1) {
            String name = conditions.getAreas().get(0).getName();
            return name != null && name.endsWith(GU_SUFFIX) ? name : null;
        }
        if ((conditions.getAreas() == null || conditions.getAreas().isEmpty()) && conditions.getRegion() != null) {
            String[] words = conditions.getRegion().trim().split("\\s+");
            String last = words[words.length - 1];
            return last.endsWith(GU_SUFFIX) && last.length() > 1 ? last : null;
        }
        return null;
    }

    /** Gemini가 고른 곳 검사: 후보 안 · 아직 안 씀 · 칸 종류와 같음(꼭 갈 곳은 예외) · 도착할 때 영업. 어기면 null */
    private Place checkPick(AiDraftStop pick, List<String> slotKinds, Map<String, Place> candidates, Set<String> used,
                            PlanConditions conditions, LocalDate date, int start, int stay, double[] point, Integer maxWalkMeters) {
        Place place = pick.getId() == null ? null : candidates.get(pick.getId()); // 후보 밖 id는 믿지 않음
        String reason = rejectReasonOf(place, pick, slotKinds, used, conditions, date, start, stay, point, maxWalkMeters);
        if (reason != null) {
            log.info("AI가 고른 곳 바꿈: {} · {}", pick.getName(), reason); // 11/16: "N곳 바꿨어요"가 왜 많은지 보려고
            return null;
        }
        return place;
    }

    /**
     * 볼거리끼리는 칸 종류가 달라도 됨: 관광(tour) 칸에 박물관(culture), 전시 칸에 공원 (11/16).
     * 예전엔 "칸 종류 다름"으로 AI가 고른 한성백제박물관·논현문화마루도서관을 갈아 끼워서 "N곳 바꿨어요"가 커졌어요
     */
    private boolean isSameSightKind(String kind, List<String> slotKinds) {
        return SIGHT_FAMILY.contains(kind) && (slotKinds.contains(SIGHT_FAMILY.get(0)) || slotKinds.contains(SIGHT_FAMILY.get(1)));
    }

    /** AI가 고른 곳을 못 쓰는 이유 (쓸 수 있으면 null) */
    private String rejectReasonOf(Place place, AiDraftStop pick, List<String> slotKinds, Set<String> used, PlanConditions conditions,
                                  LocalDate date, int start, int stay, double[] point, Integer maxWalkMeters) {
        if (place == null) {
            return pick.getId() == null ? "번호 없음" : "후보 밖 번호 또는 다른 구";
        }
        if (used.contains(place.getId())) {
            return "이미 넣은 곳(또는 50m 안 같은 종류)";
        }
        if (isTooFar(point, place, maxWalkMeters)) {
            return "걷는 거리 상한 넘음";
        }
        boolean isUserWish = planCandidateFinder.isMustVisit(place, conditions.getMustVisit()) || planCandidateFinder.isMustVisit(place, conditions.getWishVisit());
        if (!isUserWish && isTooFar(point, place, AI_PICK_LIMIT_M)) {
            return "앞 장소에서 2km 넘음"; // 사용자가 말한 곳이 아니면 앞 장소에서 2km 안에서
        }
        // 꼭 갈 곳·가능하면 갈 곳은 칸 종류와 달라도 됨 (사용자가 직접 말한 곳)
        if (!slotKinds.contains(place.getKind()) && !isUserWish && !isSameSightKind(place.getKind(), slotKinds)) {
            return "칸 종류 다름(" + place.getKind() + " ≠ " + slotKinds + ")";
        }
        return isOpenFor(place, date, start, stay) ? null : "그 시각 영업 안 함";
    }

    /** 도착 시각에 열려 있고 머무는 동안 안 닫는지. 영업시간 정보가 없으면 통과 (모르는 걸 틀렸다고 하지 않음) */
    private boolean isOpenFor(Place place, LocalDate date, int start, int stay) {
        OpenInfo open = placeService.getOpenInfo(place, date, start, stay);
        if (Boolean.FALSE.equals(open.getOpen())) {
            return false;
        }
        return open.getMinutesLeft() == null || open.getMinutesLeft() >= stay;
    }

    /** 그날 꼭 갈 곳·고정 일정과 시간이 겹치는지 (칸 [start, start+stay) 와 일정 [시각, 시각+머무는 분)) */
    private boolean overlapsExtra(List<AiDraftStop> extras, int day, int start, int stay) {
        for (AiDraftStop extra : extras) {
            if (dayOf(extra) != day || extra.getTime() == null || !extra.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            int extraStart = Geo.toMinutes(extra.getTime());
            int extraEnd = extraStart + (extra.getStay() == null ? DEFAULT_EXTRA_STAY_MIN : extra.getStay());
            int travelBefore = isBoardingExtra(extra) ? BOARDING_TRAVEL_MIN : 0; // KTX 타러 갈 시간까지 비움 (11/06)
            if (start < extraEnd && extraStart - travelBefore < start + stay) {
                return true;
            }
        }
        return false;
    }

    /** 고른 종류인데 일정에 한 곳도 못 넣었으면 안내 ("근처에 전시·문화 장소가 없어요") */
    private void addMissingKindWarnings(PlanConditions conditions, Map<String, Place> candidates, List<AiDraftStop> stops, List<String> warnings) {
        Set<String> placedKinds = new HashSet<>();
        for (AiDraftStop stop : stops) {
            Place place = stop.getId() == null ? null : candidates.get(stop.getId());
            if (place != null) {
                placedKinds.add(place.getKind());
            }
        }
        if (conditions.getKeptStops() != null) {
            for (Stop stop : conditions.getKeptStops()) {
                placedKinds.add(kindOfKept(stop)); // 담은 곳의 종류도 넣은 걸로
            }
        }
        for (String kind : kindsOf(conditions)) {
            if (placedKinds.contains(kind)) {
                continue;
            }
            String name = planCandidateFinder.kindName(kind);
            warnings.add(hasKind(candidates, kind) ? "일정 시간이 모자라거나 영업시간이 안 맞아 " + name + " 장소를 못 넣었어요"
                                                   : "고른 지역 근처에서 " + name + " 장소를 찾지 못해 일정에 못 넣었어요");
        }
    }

    /** 후보에 그 종류가 한 곳이라도 있는지 */
    private boolean hasKind(Map<String, Place> candidates, String kind) {
        for (Place place : candidates.values()) {
            if (kind.equals(place.getKind())) {
                return true;
            }
        }
        return false;
    }

    private int dayOf(AiDraftStop stop) {
        return stop.getDay() == null ? 1 : stop.getDay();
    }

    /**
     * 오늘 출발하는 날의 칸 (11/04). 예전엔 지난 칸을 그냥 버려서, 오후에 짜면 하루가 비고 숙소만 남았어요
     * (카페만 고르면 11:00·14:00·17:00 칸이 다 지남).
     * 1) 지금 1시간 뒤보다 늦은 칸은 그 시각 그대로 2) 지난 칸은 빈 시간에 순서대로 끼워 넣기
     *    (식사·술집 칸은 뒤에 같은 칸이 남아 있으면 안 넣음, 관광·쇼핑은 19:00·맛집·카페·술집은 21:00까지 시작, 23:00 안에 끝)
     * 못 넣는 칸은 null. 칸 번호(S1·S2…)는 그대로라 Gemini가 고른 칸과 짝이 맞아요
     */
    private List<String[]> pullToNow(List<String[]> slots) {
        int from = roundUp(Geo.nowMinutes() + TODAY_START_AFTER_MIN);
        List<String[]> pulled = new ArrayList<>();
        Set<String> laterKinds = new HashSet<>(); // 아직 안 지난 칸의 종류
        for (String[] slot : slots) {
            boolean isLater = Geo.toMinutes(slot[1]) >= from;
            pulled.add(isLater ? slot : null);
            if (isLater) {
                laterKinds.addAll(Arrays.asList(slot[0].split(",")));
            }
        }
        for (int i = 0; i < slots.size(); i++) {
            String[] slot = slots.get(i);
            if (pulled.get(i) != null || isRepeatedMeal(slot, laterKinds)) {
                continue;
            }
            int stay = Integer.parseInt(slot[2]);
            int start = findFreeStart(pulled, from, stay);
            if (start <= latestPullStart(slot[0]) && start + stay <= TODAY_LAST_END_MIN) {
                pulled.set(i, new String[] {slot[0], Geo.toHhmm(start), slot[2]});
            }
        }
        return pulled;
    }

    /** 지난 식사·술집 칸인데 뒤에 같은 칸이 남아 있는지 (점심을 저녁 앞에 또 넣지 않게) */
    private boolean isRepeatedMeal(String[] slot, Set<String> laterKinds) {
        boolean isMeal = slot[0].equals("food") || slot[0].equals("bar");
        return isMeal && laterKinds.contains(slot[0]);
    }

    /** from 뒤에서, 이미 넣은 칸과 앞뒤 30분 여유를 두고 stay분이 들어가는 가장 이른 시작 시각 */
    private int findFreeStart(List<String[]> pulled, int from, int stay) {
        List<int[]> placed = new ArrayList<>(); // [시작, 끝] (분)
        for (String[] slot : pulled) {
            if (slot != null) {
                int start = Geo.toMinutes(slot[1]);
                placed.add(new int[] {start, start + Integer.parseInt(slot[2])});
            }
        }
        placed.sort((a, b) -> a[0] - b[0]); // 시작 시각 순으로 (짧은 람다: 두 칸의 시작을 비교)
        int start = from;
        for (int[] time : placed) {
            if (start + stay + SLOT_GAP_MIN <= time[0]) {
                break; // 이 칸 앞에 들어감
            }
            start = Math.max(start, roundUp(time[1] + SLOT_GAP_MIN));
        }
        return start;
    }

    /** 당겨 넣을 때 늦어도 시작할 시각 (맛집·카페·술집이 들어간 칸은 저녁까지, 관광·전시·쇼핑은 이르게) */
    private int latestPullStart(String kinds) {
        for (String kind : kinds.split(",")) {
            if (NIGHT_KINDS.contains(kind)) {
                return PULL_LATEST_NIGHT_KIND_MIN;
            }
        }
        return PULL_LATEST_DAY_KIND_MIN;
    }

    /** 분을 10분 단위로 올림 (17:43 → 17:50) */
    private int roundUp(int minutes) {
        return (minutes + TIME_STEP_MIN - 1) / TIME_STEP_MIN * TIME_STEP_MIN;
    }

    /** 하루 칸 목록: [넣을 종류들(쉼표), "HH:mm", 머무는 분]. 고른 종류만 남기고, 하나도 없는 칸은 뺌 */
    private List<String[]> slotsOf(List<String> kinds, boolean isCafeChosen) {
        List<String[]> slots = new ArrayList<>();
        if (kinds.size() == 1) {
            for (String slot : SINGLE_SLOTS.getOrDefault(kinds.get(0), List.of())) {
                String[] parts = slot.split("/"); // "12:00/70" → [12:00, 70]
                slots.add(new String[] {kinds.get(0), parts[0], parts[1]});
            }
            return slots;
        }
        for (String slot : DAY_SLOTS) {
            String[] parts = slot.split("/"); // "13:40/60/cafe,culture,tour" → [13:40, 60, cafe,culture,tour]
            List<String> chosen = new ArrayList<>();
            for (String kind : parts[2].split(",")) {
                if (kinds.contains(kind)) {
                    chosen.add(kind);
                }
            }
            narrowCafe(chosen, isCafeChosen);
            boolean isCafeAgain = !slots.isEmpty() && chosen.equals(List.of(CAFE_KIND)) && CAFE_KIND.equals(slots.get(slots.size() - 1)[0]);
            if (!chosen.isEmpty() && !isCafeAgain) { // 카페 다음 칸에 또 카페는 넣지 않음
                slots.add(new String[] {String.join(",", chosen), parts[0], parts[1]});
            }
        }
        return slots;
    }

    /**
     * 카페가 먼저인 칸(점심 뒤)은 카페만. 다른 칸은 다른 종류가 있으면 카페를 뺌.
     * 다만 사용자가 카페를 골랐으면 늦은 오후 칸에도 카페를 먼저 넣음 (사이에 들를 곳이 있어 연달아 가지 않음)
     */
    private void narrowCafe(List<String> chosen, boolean isCafeChosen) {
        if (!chosen.contains(CAFE_KIND) || chosen.size() == 1) {
            return;
        }
        if (CAFE_KIND.equals(chosen.get(0)) || isCafeChosen) {
            chosen.clear();
            chosen.add(CAFE_KIND);
        } else {
            chosen.remove(CAFE_KIND);
        }
    }

    /** 사용자가 정한 그날 출발점: 1일차는 출발지, 그 뒤는 전날 숙소. 없으면 null */
    public double[] realStartOf(PlanConditions conditions, String startDate, int day) {
        if (day == 1 && conditions.getOriginLat() != null) {
            return new double[] {conditions.getOriginLat(), conditions.getOriginLng()};
        }
        if (day > 1 && conditions.getStays() != null) {
            for (PlanStay stay : conditions.getStays()) {
                if (stay.getLat() != null && dayOf(startDate, stay.getCheckInDate()) == day - 1) {
                    return new double[] {stay.getLat(), stay.getLng()};
                }
            }
        }
        return null;
    }

    /** 그날 첫 출발점: 1일차는 출발지, 그 뒤는 전날 숙소, 없으면 지역 중심 → 첫 후보 */
    private double[] dayStartPoint(PlanConditions conditions, String startDate, int day, Map<String, Place> candidates) {
        double[] start = realStartOf(conditions, startDate, day);
        if (start != null) {
            return start;
        }
        if (conditions.getAreaLat() != null) {
            return new double[] {conditions.getAreaLat(), conditions.getAreaLng()};
        }
        Place first = candidates.isEmpty() ? null : candidates.values().iterator().next();
        return first == null ? null : new double[] {first.getLat(), first.getLng()};
    }

    /** 그 종류 후보 중 아직 안 쓰고 그 시각에 영업하는 곳에서 (점수 − 거리 벌점)이 가장 큰 곳. 없으면 null */
    private Place pickBest(Map<String, Place> candidates, Map<String, Double> scores, Set<String> used, String kind, double[] point, double[] firstPoint,
                           LocalDate date, int start, int stay, Integer maxMeters) {
        Place best = null;
        double bestValue = Double.NEGATIVE_INFINITY;
        for (Place place : candidates.values()) {
            if (place.getId() == null || used.contains(place.getId()) || !kind.equals(place.getKind()) || isTooFar(point, place, maxMeters)) {
                continue;
            }
            if (!isOpenFor(place, date, start, stay)) {
                continue; // 도착할 때 문 닫았거나 휴무
            }
            double value = scores.getOrDefault(place.getId(), 0.0) - routePenaltyOf(place, point, firstPoint);
            if (value > bestValue) {
                bestValue = value;
                best = place;
            }
        }
        return best;
    }

    /** start 전에 시작한 마지막 담은 곳 (없으면 null) */
    private Stop lastKeptBefore(List<Stop> kept, int start) {
        Stop last = null;
        for (Stop stop : kept) {
            if (Geo.toMinutes(stop.getTime()) < start) {
                last = stop;
            }
        }
        return last;
    }

    /** 담은 곳이 AI가 그날 넣은 마지막 칸보다 뒤인지 (그러면 다음 칸의 앞 장소는 담은 곳) */
    private boolean isLater(Stop kept, List<AiDraftStop> stops, int day, int start) {
        int lastPicked = -1;
        for (AiDraftStop stop : stops) {
            if (dayOf(stop) == day && stop.getTime() != null && stop.getTime().matches("\\d{2}:\\d{2}") && Geo.toMinutes(stop.getTime()) < start) {
                lastPicked = Math.max(lastPicked, Geo.toMinutes(stop.getTime()));
            }
        }
        return Geo.toMinutes(kept.getTime()) > lastPicked;
    }

    /** 앞 칸이 카페이거나 오늘 카페를 2곳 넣었으면 이 칸 종류에서 카페를 뺌 */
    /**
     * 그날 사용자가 말한 식당(꼭 갈 곳·예약)이 이 칸 시작과 2시간 안에 있는지 (11/14).
     * 예전엔 꼭 갈 곳 "명동교자 본점" 12:30 앞 11:00 칸에 또 피자집이 들어가서 1시간 반 사이 두 끼가 됐어요
     */
    private boolean isNearUserMeal(List<AiDraftStop> extras, Map<String, Place> candidates, int day, int start) {
        for (AiDraftStop extra : extras) {
            if (dayOf(extra) != day || extra.getTime() == null || !extra.getTime().matches("\\d{2}:\\d{2}")) {
                continue;
            }
            Place place = findPlaceOf(extra, candidates);
            boolean isMeal = place != null && (FOOD_KIND.equals(place.getKind()) || BAR_KIND.equals(place.getKind()));
            if (isMeal && Math.abs(Geo.toMinutes(extra.getTime()) - start) < MEAL_APART_MIN) {
                return true;
            }
        }
        return false;
    }

    /** 칸 종류에서 밥집·술집을 뺌. 다 빠지면(끼니 칸) 볼거리·카페 칸으로 (카페·디저트는 밥이 아니라 그대로) */
    private List<String> withoutMeal(List<String> kinds, String lastKind, int cafeCount) {
        List<String> rest = new ArrayList<>(kinds);
        rest.remove(FOOD_KIND);
        rest.remove(BAR_KIND);
        return rest.isEmpty() ? withoutExtraCafe(FALLBACK_KINDS, lastKind, cafeCount) : rest;
    }

    private List<String> withoutExtraCafe(List<String> kinds, String lastKind, int cafeCount) {
        if (!CAFE_KIND.equals(lastKind) && cafeCount < MAX_CAFES_PER_DAY) {
            return kinds;
        }
        List<String> rest = new ArrayList<>(kinds);
        rest.remove(CAFE_KIND);
        return rest;
    }

    /** 동선 벌점 (작을수록 좋음): 거리 + 멀면 더 + 가까우면 덜 + 되돌아가면 더 */
    private double routePenaltyOf(Place place, double[] point, double[] firstPoint) {
        if (point == null) {
            return 0;
        }
        double meters = Geo.distanceMeters(point[0], point[1], place.getLat(), place.getLng());
        double penalty = DISTANCE_PENALTY_PER_KM * meters / 1000;
        if (meters <= NEAR_WALK_M) {
            penalty -= NEAR_BONUS;
        }
        if (meters > FAR_FROM_M) {
            penalty += FAR_PENALTY_PER_KM * (meters - FAR_FROM_M) / 1000;
        }
        if (isBackward(place, point, firstPoint)) {
            penalty += BACKWARD_PENALTY;
        }
        return penalty;
    }

    /** 그날 첫 장소 → 앞 장소 방향과 반대로 가는지 (두 방향의 내적이 음수면 반대. 경도는 위도에 맞춰 줄임) */
    private boolean isBackward(Place place, double[] point, double[] firstPoint) {
        if (firstPoint == null || firstPoint == point) {
            return false; // 아직 방향이 안 정해짐
        }
        double lngScale = Math.cos(Math.toRadians(point[0]));
        double wentLat = point[0] - firstPoint[0];
        double wentLng = (point[1] - firstPoint[1]) * lngScale;
        double goLat = place.getLat() - point[0];
        double goLng = (place.getLng() - point[1]) * lngScale;
        return wentLat * goLat + wentLng * goLng < 0;
    }

    /** 앞 장소에서 걷는 거리 상한보다 먼지 (상한이 없거나 앞 장소를 모르면 false) */
    private boolean isTooFar(double[] point, Place place, Integer maxMeters) {
        if (maxMeters == null || point == null) {
            return false;
        }
        return Geo.distanceMeters(point[0], point[1], place.getLat(), place.getLng()) > maxMeters;
    }

    /** 여행 첫날부터 몇째 날인지 (첫날 = 1) */
    /**
     * 2일차부터 하루 시작 시각 (11/13 주형: 체크아웃과 고른 시각을 섞어서).
     * 1일차에 고른 시작이 오전(12시까지)이면 그 시각, 오후거나 안 골랐으면 10:00.
     * 그날 숙소 체크아웃이 있으면 그보다 늦게 시작하지 않음 (예: 11:30 골랐는데 체크아웃 11:00 → 11:00)
     */
    public int laterDayStartMin(PlanConditions conditions, int day) {
        int start = MIDDLE_DAY_START_MIN;
        if (isTimeText(conditions.getStartTime()) && Geo.toMinutes(conditions.getStartTime()) <= MORNING_LIMIT_MIN) {
            start = Geo.toMinutes(conditions.getStartTime());
        }
        if (conditions.getStays() == null || conditions.getStartDate() == null) {
            return start;
        }
        for (PlanStay stay : conditions.getStays()) {
            boolean isCheckOutDay = dayOf(conditions.getStartDate(), stay.getCheckOutDate()) == day;
            if (isCheckOutDay && isTimeText(stay.getCheckOutTime())) {
                start = Math.min(start, Geo.toMinutes(stay.getCheckOutTime()));
            }
        }
        return start;
    }

    private boolean isTimeText(String time) {
        return time != null && time.matches("\\d{2}:\\d{2}");
    }

    private int dayOf(String startDate, String date) {
        if (date == null) {
            return -1;
        }
        return (int) ChronoUnit.DAYS.between(LocalDate.parse(startDate), LocalDate.parse(date)) + 1;
    }

    private AiDraftStop toDraftStop(Place place, int day, String time, int stay) {
        AiDraftStop stop = new AiDraftStop();
        stop.setDay(day);
        stop.setId(place.getId());
        stop.setName(place.getName());
        stop.setTime(time);
        stop.setStay(stay);
        stop.setFixed(false);
        return stop;
    }

    private Stop toStayStop(PlanStay stay, int day, int clock) {
        Stop stop = new Stop();
        stop.setDay(day);
        stop.setName(stay.getName());
        stop.setCategory("숙소");
        stop.setAddress(stay.getAddress());
        stop.setLat(stay.getLat());
        stop.setLng(stay.getLng());
        stop.setTime(Geo.toHhmm(clock));
        stop.setStay(STAY_MIN);
        stop.setFixed(false);
        stop.setState("todo");
        stop.setMemo("숙소 · 체크인 " + (stay.getCheckInTime() == null ? "" : stay.getCheckInTime()) + " · 다음 날 여기서 출발");
        return stop;
    }
}
