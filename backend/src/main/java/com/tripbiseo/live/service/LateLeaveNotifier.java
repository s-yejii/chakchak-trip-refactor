package com.tripbiseo.live.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.LiveAlert;
import com.tripbiseo.member.dto.Notification;
import com.tripbiseo.member.service.NotificationService;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.dto.Trip;
import com.tripbiseo.trip.service.TripService;

import lombok.RequiredArgsConstructor;

/**
 * 늦게 떠남 안내: 장소에서 계획보다 10분 이상 늦게 떠나면 "○○ 도착이 N분 늦어져요"라고 알려요.
 * 일정은 바꾸지 않아요 (예전 AutoAdjuster는 머무는 시간을 몰래 줄여 저장했는데 뺌).
 * 예약에 빠듯하거나 늦게 되면 여행 중 화면의 tight-·late- 알림과 대안 화면이 맡아요.
 * 안내는 알림함에 한 줄 남기고, 여행 중 화면 위쪽에도 잠깐 보여 주도록 최근 안내를 기억해 둠(상황 응답 adjust).
 */
@Component
@RequiredArgsConstructor
public class LateLeaveNotifier {

    private static final int LATE_LEAVE_MIN = 10; // 이만큼 이상 늦게 떠났을 때만 안내
    private static final int STEP_MIN = 5;        // 늦은 분은 5분 단위로 (걸어서 나온 1~2분은 빼고)
    private static final int SHOW_MIN = 30;       // 여행 중 화면에 안내를 보여 주는 시간(분)

    private final TripService tripService;       // 오늘 칸 읽기 (②)
    private final LiveStopFinder liveStopFinder; // 떠날 시각·숙소인지 (④ 도우미)
    private final NotificationService notificationService; // 알림함에 남기기 (①)
    private final Map<Long, LiveAlert> recentMap = new ConcurrentHashMap<>(); // 여행 id → 최근 안내 (key에 만든 분)

    /** 칸에서 떠난 직후: 늦게 떠났으면 다음 칸 도착이 늦어진다고 안내 */
    public void noticeAfterLeave(long memberId, long tripId, Stop left) {
        int lateMin = roundDown(Geo.nowMinutes() - liveStopFinder.getLeaveMinutes(left));
        if (lateMin < LATE_LEAVE_MIN || liveStopFinder.isStay(left)) {
            return;
        }
        Trip trip = tripService.getTrip(memberId, tripId);
        List<Stop> ahead = getAheadStops(liveStopFinder.getTodayStops(trip), left);
        if (ahead.isEmpty()) {
            return;
        }
        notice(memberId, tripId, ahead.get(0).getName() + " 도착이 " + Geo.toDuration(lateMin) + " 늦어져요",
                left.getName() + "에서 " + Geo.toDuration(lateMin) + " 더 머물렀어요. 뒤 일정은 그만큼 밀려요");
    }

    /** 여행 중 화면 위쪽에 보여 줄 최근 안내 (없거나 오래됐으면 null) */
    public LiveAlert getRecent(long tripId) {
        LiveAlert alert = recentMap.get(tripId);
        if (alert == null) {
            return null;
        }
        int madeAt = Integer.parseInt(alert.getKey().substring(alert.getKey().lastIndexOf('-') + 1));
        int passed = Geo.nowMinutes() - madeAt;
        return passed >= 0 && passed <= SHOW_MIN ? alert : null;
    }

    // ---------------------------------------------------------------- 도우미

    /** 떠난 칸 뒤의 아직 안 간 칸 (순서대로) */
    private List<Stop> getAheadStops(List<Stop> todayStops, Stop left) {
        List<Stop> ahead = new ArrayList<>();
        boolean isAfter = false;
        for (Stop stop : todayStops) {
            if (stop.getId().equals(left.getId())) {
                isAfter = true;
            } else if (isAfter && stop.getArrivedAt() == null && !"skipped".equals(stop.getState())) {
                ahead.add(stop);
            }
        }
        return ahead;
    }

    /** 알림함에 한 줄 + 여행 중 화면 위쪽에 잠깐 */
    private void notice(long memberId, long tripId, String title, String text) {
        Notification notification = new Notification();
        notification.setMemberId(memberId);
        notification.setKind("trip");
        notification.setLevel("info");
        notification.setTitle(title);
        notification.setText(text);
        notification.setLink("/live");
        notificationService.send(notification);

        LiveAlert alert = new LiveAlert();
        alert.setKey("adjust-" + tripId + "-" + Geo.nowMinutes());
        alert.setLevel("info");
        alert.setTitle(title);
        alert.setText(text);
        recentMap.put(tripId, alert);
    }

    private int roundDown(int minutes) {
        return minutes / STEP_MIN * STEP_MIN;
    }
}
