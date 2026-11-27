package com.tripbiseo.live.service;

import static com.tripbiseo.common.exception.ApiException.fail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.AltStop;
import com.tripbiseo.live.dto.AppliedStop;
import com.tripbiseo.live.dto.ApplyRequest;
import com.tripbiseo.live.dto.ApplyResponse;
import com.tripbiseo.member.dto.Notification;
import com.tripbiseo.member.service.NotificationService;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.dto.Trip;
import com.tripbiseo.trip.service.TripService;

import lombok.RequiredArgsConstructor;

/**
 * ④ 고른 대안을 일정에 저장하기 (POST /live/apply). AlternativeServiceImpl이 900줄을 넘어서 "적용"만 따로 뺌.
 * 대안 만들기·미리보기는 AlternativeServiceImpl, 저장은 여기. AlternativeServiceImpl 안에서만 쓰는 도우미라
 * 인터페이스 없이 @Component (LiveAlertMaker와 같은 방식).
 * @Transactional은 부르는 쪽(AlternativeServiceImpl.applyAlternative)에 있어요: 여기서 ②를 여러 번 불러도 하나로 묶임
 */
@Component
@RequiredArgsConstructor
public class AlternativeApplier {

    private static final int LEAVE_ALERT_BEFORE_MIN = 10; // 출발 이만큼 전부터 알림
    private static final int MEMO_MAX_LENGTH = 200;       // trip_stop.memo 저장 규칙

    private final TripService tripService;                     // 오늘 칸 읽기·고치기 (②)
    private final LiveTripReader liveTripReader;               // 공통 오류 검사 + 진행 중인 여행 (④ 도우미)
    private final LiveStopFinder liveStopFinder;               // 오늘 칸·지금 칸·남은 칸 고르기 (④ 도우미)
    private final AlternativeCalculator alternativeCalculator; // 새 장소 → 새 칸 (④ 도우미)
    private final NotificationService notificationService;     // 적용했다는 알림 남기기 (①)

    /** 고른 대안을 일정에 반영 */
    public ApplyResponse apply(long memberId, long tripId, ApplyRequest request) {
        // 1. 공통 오류 검사 후 남은 일정 꺼내기 (고른 대안과 비교할 원래 일정)
        Trip trip = liveTripReader.getOngoingTrip(memberId, tripId, request.getLat(), request.getLng());
        if (request.getStops() == null || request.getStops().isEmpty()) {
            throw fail(400, "적용할 대안이 없어요.");
        }
        List<Stop> todayStops = liveStopFinder.getTodayStops(trip);
        Stop current = liveStopFinder.findCurrentStop(todayStops, request.getLat(), request.getLng());
        List<Stop> remainingStops = liveStopFinder.getRemainingStops(todayStops, current);

        // 2. 칸마다 ②에게 부탁: 남은 칸은 수정, 새 장소는 추가, 대안에 없는 남은 칸은 빼기
        Map<Long, String> noteMap = new HashMap<>(); // 칸 id → "60분 → 30분" (3단계 응답에 씀)
        List<Long> keptIds = applyChosenStops(memberId, tripId, trip, request.getStops(), remainingStops, noteMap);
        skipUnchosenStops(memberId, tripId, remainingStops, keptIds);

        // 3. 바뀐 일정을 다시 읽어서 응답 만들기
        List<Stop> updatedTodayStops = liveStopFinder.getTodayStops(tripService.getTrip(memberId, tripId));
        ApplyResponse response = new ApplyResponse();
        response.setKey(request.getKey());
        response.setMessage(getApplyMessage(remainingStops));
        response.setNextAlert(getNextAlert(updatedTodayStops));
        response.setStops(toAppliedStops(updatedTodayStops, todayStops, current, noteMap));
        sendApplyNotice(memberId, tripId, response);
        return response;
    }

    /** 대안을 적용했다는 알림 (적용할 때마다 하나씩 쌓임) */
    private void sendApplyNotice(long memberId, long tripId, ApplyResponse response) {
        Notification notice = new Notification();
        notice.setMemberId(memberId);
        notice.setKind("trip");
        notice.setLevel("ok");
        notice.setTitle(response.getMessage());    // 예: 공연장에 늦지 않게 일정을 바꿨어요!
        notice.setText(response.getNextAlert());   // 예: ○○에서 출발할 시각(15:52) 10분 전부터 1분마다 알려드릴게요… (없으면 null)
        notice.setLink("/trips/today?id=" + tripId);
        notificationService.send(notice);
    }

    // ---------------------------------------------------------------- 칸마다 저장

    /**
     * 고른 대안의 칸마다: id가 남은 칸이면 수정(updateStop), id가 없으면 새 칸 추가(createStop).
     * id가 있는데 남은 칸이 아니면(다녀온 칸·남의 칸) 무시. 대안에 남은 칸 id 목록을 돌려줌
     */
    private List<Long> applyChosenStops(long memberId, long tripId, Trip trip, List<AltStop> chosenStops,
                                        List<Stop> remainingStops, Map<Long, String> noteMap) {
        List<Long> keptIds = new ArrayList<>(); // 대안에 남은 칸 id (여기 없는 남은 칸은 나중에 뺌)
        for (AltStop chosen : chosenStops) {
            if (chosen.getId() == null) {
                addNewStop(memberId, tripId, trip, chosen); // 새 장소 → 넣어 줘
            } else {
                Stop original = liveStopFinder.findStopById(remainingStops, chosen.getId());
                if (original != null) {
                    updateChosenStop(memberId, tripId, original, chosen, noteMap); // 원래 칸 → 바꿔 줘
                    keptIds.add(original.getId());
                }
            }
        }
        return keptIds;
    }

    /** 고른 대안의 새 장소를 오늘 일정에 추가 (②의 createStop). 좌표가 없으면 건너뜀 (API.md) */
    private void addNewStop(long memberId, long tripId, Trip trip, AltStop chosen) {
        if (chosen.getLat() == null || chosen.getLng() == null) {
            return;
        }
        tripService.createStop(memberId, tripId, alternativeCalculator.toAddedStop(chosen, liveStopFinder.getToday(trip)));
    }

    /** 남은 칸 하나를 고른 대안대로 수정: 머묾, 시각(고정 일정은 그대로). 머묾이 바뀌면 "60분 → 30분"을 noteMap에 */
    private void updateChosenStop(long memberId, long tripId, Stop original, AltStop chosen, Map<Long, String> noteMap) {
        int beforeStay = liveStopFinder.getStay(original);
        int afterStay = chosen.getStay() == null ? AlternativeCalculator.DEFAULT_STAY_MIN : chosen.getStay();
        boolean isFixed = Boolean.TRUE.equals(original.getFixed());

        Stop update = new Stop();
        update.setTime(isFixed || chosen.getEta() == null ? original.getTime() : chosen.getEta());
        update.setStay(afterStay);
        update.setMode(original.getMode()); // ②의 updateStop은 mode·memo를 보낸 값으로 덮어써서, 원래 값을 그대로 보냄
        update.setMemo(original.getMemo());
        if (isFixed && chosen.getChange() != null && chosen.getChange().contains("지하철로 바로")) {
            update.setMemo(trimMemo(chosen.getChange())); // 지하철로 바로 가기: 메모로 남기고 대중교통으로 (11/08)
            update.setMode("transit");
            noteMap.put(original.getId(), chosen.getChange()); // 바뀐 일정 화면에 "지하철로 바로 가기"
        }
        tripService.updateStop(memberId, tripId, original.getId(), update);

        if (beforeStay != afterStay) {
            noteMap.put(original.getId(), Geo.toDuration(beforeStay) + " → " + Geo.toDuration(afterStay));
        }
    }

    /** 메모는 200자까지 (trip_stop.memo) */
    private String trimMemo(String text) {
        return text.length() > MEMO_MAX_LENGTH ? text.substring(0, MEMO_MAX_LENGTH) : text;
    }

    /** 대안에 없는 남은 칸을 한 번에 skipped로 (②의 skipStops) */
    private void skipUnchosenStops(long memberId, long tripId, List<Stop> remainingStops, List<Long> keptIds) {
        List<Long> skipIds = new ArrayList<>();
        for (Stop stop : remainingStops) {
            if (!keptIds.contains(stop.getId())) {
                skipIds.add(stop.getId());
            }
        }
        if (!skipIds.isEmpty()) {
            tripService.skipStops(memberId, tripId, skipIds);
        }
    }

    // ---------------------------------------------------------------- 적용 응답

    /** 적용 후 안내 문구: 남은 고정 일정이 있으면 "{고정 일정}에 늦지 않게 일정을 바꿨어요!" */
    private String getApplyMessage(List<Stop> remainingStops) {
        Stop fixedStop = liveStopFinder.findFixedStop(remainingStops, null);
        if (fixedStop == null) {
            return "일정을 바꿨어요!";
        }
        return fixedStop.getName() + "에 늦지 않게 일정을 바꿨어요!";
    }

    /** 다음 출발 알림 안내: 아직 갈 칸(고정 일정 제외) 중 "출발 10분 전"이 아직 안 지난 첫 칸. 없으면 null */
    private String getNextAlert(List<Stop> todayStops) {
        int now = Geo.nowMinutes();
        for (Stop stop : todayStops) {
            boolean isTodoStop = liveStopFinder.isTodo(stop) && !Boolean.TRUE.equals(stop.getFixed());
            int leaveAt = liveStopFinder.getLeaveMinutes(stop); // 도착(기록 없으면 계획 시각) + 머묾
            if (isTodoStop && leaveAt - LEAVE_ALERT_BEFORE_MIN > now) {
                return stop.getName() + "에서 출발할 시각(" + Geo.toHhmm(leaveAt) + ") " + LEAVE_ALERT_BEFORE_MIN
                        + "분 전부터 1분마다 알려드릴게요. 늦게 도착하면 도착한 시각 기준으로 다시 맞춰요.";
            }
        }
        return null;
    }

    /** 바뀐 오늘 칸(뺀 칸 제외)마다 표시를 붙여 화면용으로. note: "60분 → 30분"·"새로 추가" */
    private List<AppliedStop> toAppliedStops(List<Stop> updatedTodayStops, List<Stop> beforeTodayStops, Stop current,
                                             Map<Long, String> noteMap) {
        List<AppliedStop> appliedStops = new ArrayList<>();
        for (Stop stop : updatedTodayStops) {
            if (!"skipped".equals(stop.getState())) {
                String tag = getApplyTag(stop, beforeTodayStops, current, noteMap);
                String note = "added".equals(tag) ? "새로 추가" : noteMap.get(stop.getId());
                appliedStops.add(toAppliedStop(stop, tag, note));
            }
        }
        return appliedStops;
    }

    /** 칸 표시: done(다녀옴·지금 있는 곳) > added(적용 전에 없던 칸) > changed(머묾이 바뀜) > kept(그대로) */
    private String getApplyTag(Stop stop, List<Stop> beforeTodayStops, Stop current, Map<Long, String> noteMap) {
        boolean isHere = current != null && current.getId().equals(stop.getId());
        if (!liveStopFinder.isTodo(stop) || isHere) {
            return "done";
        }
        if (liveStopFinder.findStopById(beforeTodayStops, stop.getId()) == null) {
            return "added";
        }
        if (noteMap.containsKey(stop.getId())) {
            return "changed";
        }
        return "kept";
    }

    /** Stop → 화면용 AppliedStop */
    private AppliedStop toAppliedStop(Stop stop, String tag, String note) {
        AppliedStop appliedStop = new AppliedStop();
        appliedStop.setId(stop.getId());
        appliedStop.setTime(stop.getTime());
        appliedStop.setName(stop.getName());
        appliedStop.setCategory(stop.getCategory());
        appliedStop.setStay(stop.getStay());
        appliedStop.setTag(tag);
        appliedStop.setNote(note);
        return appliedStop;
    }
}
