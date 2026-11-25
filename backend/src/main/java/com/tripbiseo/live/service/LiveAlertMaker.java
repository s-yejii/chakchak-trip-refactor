package com.tripbiseo.live.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.LeaveInfo;
import com.tripbiseo.live.dto.LiveAlert;
import com.tripbiseo.live.dto.StatusContext;
import com.tripbiseo.live.dto.WeatherInfo;
import com.tripbiseo.trip.dto.OpenInfo;
import com.tripbiseo.trip.dto.Stop;

/**
 * 
 * StatusServiceImpl 안에서만 쓰는 도우미라 인터페이스 없이 @Component로 둠 (RouteClient와 같은 방식).
 * 숫자 계산은 StatusServiceImpl이 해서 StatusContext로 넘겨 주고, 여기서는 "뭐라고 알릴지"만 정해요.
 */
@Component // Spring이 객체를 하나 만들어 두고, 필요한 곳(StatusServiceImpl)에 생성자 주입으로 넣어 줌
public class LiveAlertMaker {

    private static final int LEAVE_WINDOW_MIN = 10;  // 출발 시각 앞뒤 10분 안이면 출발 알림
    private static final int TIGHT_SLACK_MIN = 10;   // 고정 일정 여유가 이 이하면 "여유가 얼마 없어요"
    private static final int LEAVE_NOW_SLACK_MIN = 5; // 고정 일정 여유가 이 이하면 "지금 나가지 않으면 늦어요" (출발 알림 대신)

    /**
     * 출발 알림: 출발 시각 앞뒤 10분 안일 때만 (아니면 null)
     *  - 지금 어떤 칸에 있으면: 그 칸에서 떠날 시각 (도착 + 머무는 시간)
     *  - 이동 중이면: 다음 칸에 계획 시각대로 닿으려면 떠나야 하는 시각 (계획 시각 − 이동 시간)
     */
    public LeaveInfo makeLeave(StatusContext context) {
        Stop current = context.getCurrent();
        Stop nextStop = context.getNextStop();
        int now = context.getNow();
        if (nextStop == null || !isFixed(nextStop)) {
            return null; // 11/08 주형: 시간을 꼭 지킬 곳은 예약(고정) 일정뿐. 식당·카페·공원은 늦어도 뒤 일정이 밀릴 뿐이라 출발 알림을 안 냄
        }
        if (current != null) {
            return toLeave(current, context.getLeaveAt(), context.getLeaveAt() - now, nextStop.getName(), true);
        }
        if (context.getMissedStops().contains(nextStop)) {
            return null;
        }
        if (hasLeftAStop(context.getTodayStops())) {
            return null; // 11/17: 이미 앞 칸을 떠나 다음 칸으로 가는 중이면 "N분 뒤 출발해야 해요"는 안 냄 (가는 중인데 출발하라고 뜨던 문제)
        }
        // 이동 중이면 eta = 지금 + 이동 시간이라, 이동 시간 = eta − 지금
        int moveMinutes = context.getEtaMap().get(nextStop.getId()) - now;
        int leaveAt = Geo.toMinutes(nextStop.getTime()) - moveMinutes;
        return toLeave(nextStop, leaveAt, leaveAt - now, nextStop.getName(), false);
    }

    /**
     * 화면 맨 위 알림 하나. 여러 개면 위에서부터 먼저 맞는 것 하나만:
     * 알람 중복 방지: notice_key가 같으면 같은 알림으로 간주하고, notice_key가 바뀌면 다시 울림
     * → 놓침 > 늦음 > 곧 늦음 > … 순서로 위에서부터 보고, 처음 맞는 것 하나만 돌려줌
     */
    public LiveAlert makeAlert(StatusContext context, LeaveInfo leave) {
        Stop current = context.getCurrent();
        Stop fixedStop = context.getFixedStop();
        Integer slack = context.getSlack();
        // 놓침
        if (isLost(context)) {
            return newAlert("lost-" + fixedStop.getId(), "danger", fixedStop.getName(), makeLostText(context, fixedStop));
        }
        // 늦음·곧 늦음
        if (isLate(slack)) {
            // key 끝의 숫자는 10분 더 늦어질 때마다 바뀜 → 그때마다 다시 알려 줌
            return newAlert("late-" + fixedStop.getId() + "-" + (-slack) / 10, "danger",
                    "지금대로면 " + fixedStop.getName() + " 도착 목표(" + fixedStop.getTime() + ")보다 " + Geo.toDuration(-slack) + " 늦어요",
                    "누르면 늦지 않는 대안을 볼 수 있어요");
        }
        if (isAtStopBeforeFixed(context) && slack != null && slack <= LEAVE_NOW_SLACK_MIN) {      
            return newAlert("late-soon-" + fixedStop.getId(), "danger",
                    "지금 나가지 않으면 " + fixedStop.getName() + " 도착 목표(" + fixedStop.getTime() + ")에 늦어요 · 여유 " + Geo.toDuration(slack),
                    "누르면 더 빨리 가는 대안을 볼 수 있어요");
        }
        if (isOverdue(context)) {
            // 체류시간 오버시 한번
            Stop nextStop = context.getNextStop();
            return newAlert("overdue-" + current.getId(), "warn",
                    current.getName() + "에서 나갈 시간이에요", nextStop == null ? "계획한 출발 시각이 지났어요" : "다음은 " + nextStop.getName() + "이에요");
        }
        LiveAlert closedAlert = makeClosedAlert(context);
        if (closedAlert != null) {
            return closedAlert;
        }
        if (leave != null) {
            return makeLeaveAlert(leave);
        }
        Stop missed = findMissedFixed(context);
        if (missed != null) {
            return newAlert("missed-" + missed.getId(), "warn",
                    missed.getName() + " 계획 시간이 지났어요", "아직 안 갔다면 '대안 보기'에서 빼거나 바꿀 수 있어요");
        }
        // 11/17: 예약 바로 앞 칸이 예약에 맞춰 넣은 카페(CafeStay, 예약 5분 전 도착)면 여유가 적어도 계획대로라 경고 안 함
        if (slack != null && slack <= TIGHT_SLACK_MIN && !CafeStay.isFittedBefore(context.getTodayStops(), fixedStop, slack)) {
            return newAlert("tight-" + fixedStop.getId(), "warn",
                    fixedStop.getName() + "까지 여유가 " + Geo.toDuration(slack) + "뿐이에요", "다음 장소는 짧게 들르는 게 좋아요");
        }
        return makeRainAlert(context); // 11/12: 다음 장소 지각(next-)은 알림 안 함 (위 설명)
    }

    /** 다음 경로 비 알림 (가장 낮은 순위). key에 비 시작 시각을 넣어 예보가 바뀌면 다시 울림 */
    private LiveAlert makeRainAlert(StatusContext context) {
        WeatherInfo weather = context.getWeather();
        if (weather == null || weather.getOutdoor().isEmpty()) {
            return null; // 비 소식이 없거나, 비 올 때 야외에 있을 곳이 없으면 알리지 않음
        }
        String what = weather.isSnow() ? "눈" : "비";
        String movable = findMovableOutdoor(context);
        if (movable != null) {
            // 돌발 ② (11/06 → 11/08 주형·강사님 피드백): 날씨는 수시로 바뀌니 "여행 중 돌발"이 아니라 나가기 전 아침에 일정 바꾸기를 권함
            return newAlert("rain-move-" + weather.getTime().replace(":", ""), "warn",
                    "오늘 날씨가 바뀌었어요 · " + weather.getTime() + "부터 " + what + " (강수확률 " + weather.getPop() + "%)",
                    "나가기 전에 일정을 바꿀까요? " + movable + "을(를) " + what + " 오기 전에 먼저 가는 일정이 '대안 보기'에 있어요");
        }
        return newAlert("rain-" + weather.getTime().replace(":", ""), "warn",
                weather.getTime() + "부터 " + what + " 소식이 있어요 (강수확률 " + weather.getPop() + "%)",
                String.join(", ", weather.getOutdoor()) + "에 있을 때예요. 우산을 챙기세요");
    }

    /** 비 맞을 야외 칸 중 아직 안 간 첫 곳 이름 (지금 있는 곳은 옮길 수 없어서 뺌). 없으면 null */
    private String findMovableOutdoor(StatusContext context) {
        WeatherInfo weather = context.getWeather();
        if (weather == null) {
            return null;
        }
        String currentName = context.getCurrent() == null ? null : context.getCurrent().getName();
        for (String name : weather.getOutdoor()) {
            if (!name.equals(currentName)) {
                return name;
            }
        }
        return null;
    }

    /**
     * 일정을 다시 짜는 게 좋은지 (화면에 지연 배너·'대안 보기'를 띄울지)
     * 더 머묾 · 영업 끝·휴무·머묾 부족 · 고정 일정 지각 · 지난 일정 · 비 오기 전 옮길 야외 중 하나라도 맞으면 true.
     * makeAlert는 하나만 고르므로 결과를 쓰지 않고 조건을 하나씩 다시 검사해요. (출발 알림·여유 10분 이하는 다시 짤 일이 아님)
     */
    public boolean isReplanNeeded(StatusContext context) {
        if (isOverdue(context)) {
            return true;
        }
        if (makeClosedAlert(context) != null) {
            return true;
        }
        if (isLate(context.getSlack())) {
            return true;
        }
        if (findMissedFixed(context) != null) {
            return true;
        }
        return findMovableOutdoor(context) != null; // 비 오기 전에 야외를 먼저 (11/06)
    }

    // makeAlert에서

    /** 지금 칸에서 계획한 출발 시각이 지났는지 (더 머묾) */
    private boolean isOverdue(StatusContext context) {
        Stop nextStop = context.getNextStop();
        boolean isBeforeFixed = nextStop != null && isFixed(nextStop); // 11/08: 다음이 예약일 때만 "나갈 시간"을 따짐 (느슨한 곳은 뒤 일정이 밀릴 뿐)
        return context.getCurrent() != null && isBeforeFixed && context.getNow() >= context.getLeaveAt();
    }

    /** 지금 어떤 칸에 있고, 다음 칸이 예약(고정)인지 */
    private boolean isAtStopBeforeFixed(StatusContext context) {
        Stop nextStop = context.getNextStop();
        return context.getCurrent() != null && nextStop != null && isFixed(nextStop);
    }

    /** 고정 일정에 가장 빠른 방법으로 지금 가도 늦는지 (11/12) */
    private boolean isLost(StatusContext context) {
        return context.getFastestSlack() != null && context.getFastestSlack() < 0;
    }

    /** 놓침 문구의 시각 이름: 식당·카페·술집이면 "예약 시각", 그 밖(광장 등)은 "약속 시각" (11/12) */
    /** 오늘 이미 떠난 칸이 있는지 (있으면 지금은 다음 칸으로 이동 중) */
    static boolean hasLeftAStop(List<Stop> todayStops) {
        for (Stop stop : todayStops) {
            if (stop.getDepartedAt() != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * 놓침 카드 둘째 줄 (11/17 주형: 쉽게). 택시 길을 받았으면 "택시로 가도 12:45 도착 (15분 늦음 · 약 20,000원)" — 시각·분·요금은 TMAP 실제 값.
     * 요금을 모르면 요금만 빼고, 택시 길을 못 받았으면 예전 문구 ("가장 빠른 방법으로 가도 …보다 N분 늦어요")
     */
    String makeLostText(StatusContext context, Stop fixedStop) {
        Integer taxiArrive = context.getTaxiArrive();
        if (taxiArrive == null) {
            return "가장 빠른 방법으로 가도 " + toTimeWord(context) + "(" + fixedStop.getTime() + ")보다 " + Geo.toDuration(-context.getFastestSlack()) + " 늦어요";
        }
        int late = taxiArrive - Geo.toMinutes(fixedStop.getTime());
        String lateText = late > 0 ? Geo.toDuration(late) + " 늦음" : "제시간";
        String fare = context.getTaxiFare() == null || context.getTaxiFare() <= 0 ? "" : " · 약 " + String.format("%,d", context.getTaxiFare()) + "원";
        return "택시로 가도 " + Geo.toHhmm(taxiArrive) + " 도착 (" + lateText + fare + ")";
    }

    private String toTimeWord(StatusContext context) {
        return context.isFixedMeal() ? "예약 시각" : "약속 시각";
    }

    /** 예약(고정) 일정인지 */
    private boolean isFixed(Stop stop) {
        return Boolean.TRUE.equals(stop.getFixed());
    }

    /** 계획 시각이 지났는데 안 간 예약(고정) 일정 첫 칸 (없으면 null). 느슨한 곳은 시간이 밀릴 뿐이라 안 봄 (11/08) */
    private Stop findMissedFixed(StatusContext context) {
        for (Stop stop : context.getMissedStops()) {
            if (isFixed(stop)) {
                return stop;
            }
        }
        return null;
    }

    /** 고정 일정에 늦는지 (여유가 음수) */
    private boolean isLate(Integer slack) {
        return slack != null && slack < 0;
    }

    /** 남은 분이 −10~10 안이면 LeaveInfo, 아니면 null */
    private LeaveInfo toLeave(Stop stop, int leaveAt, int minutesLeft, String to, boolean isAtStop) {
        if (Math.abs(minutesLeft) > LEAVE_WINDOW_MIN) {
            return null;
        }
        LeaveInfo leave = new LeaveInfo();
        leave.setStopId(stop.getId());
        leave.setName(stop.getName());
        leave.setLeaveAt(Geo.toHhmm(leaveAt));
        leave.setMinutesLeft(minutesLeft);
        leave.setTo(to);
        leave.setAtStop(isAtStop);
        return leave;
    }

    /**
     * 영업 알림 (남은 칸 중 첫 번째 하나, 없으면 null)
     *  - 도착할 때 닫힘·휴무: danger / 열려 있지만 머무는 시간을 다 못 채움: warn
     */
    private LiveAlert makeClosedAlert(StatusContext context) {
        for (Stop stop : context.getTodayStops()) {
            OpenInfo open = context.getOpenMap().get(stop.getId());
            if (open == null) {
                continue; // 남은 칸이 아니거나 영업 정보를 모름
            }
            if (Boolean.FALSE.equals(open.getOpen())) {
                String reason = open.getClosedReason() == null ? "도착할 때 문을 닫아요" : open.getClosedReason();
                return newAlert("closed-" + stop.getId(), "danger", stop.getName() + ": " + reason,
                        "도착 예상 " + Geo.toHhmm(context.getEtaMap().get(stop.getId())) + " — '대안 보기'로 다른 곳을 찾아보세요");
            }
            if (isTooShort(open, stop)) {
                return newAlert("closed-" + stop.getId() + "-short", "warn", stop.getName() + ": " + open.getCloseAt() + "에 닫아요",
                        "도착 후 " + Geo.toDuration(open.getMinutesLeft()) + "밖에 못 있어요. '대안 보기'로 다른 곳을 찾아보세요");
            }
        }
        return null;
    }

    /** 열려 있지만 닫을 때까지 남은 시간이 머무는 시간보다 짧은가 */
    private boolean isTooShort(OpenInfo open, Stop stop) {
        int stay = stop.getStay() == null ? 0 : stop.getStay();
        return Boolean.TRUE.equals(open.getOpen()) && open.getMinutesLeft() != null && open.getMinutesLeft() < stay;
    }

    /** 출발 알림: 남은 분을 key에 넣어 1분마다 새로 울리게 함 (repeat = true) */
    private LiveAlert makeLeaveAlert(LeaveInfo leave) {
        int left = leave.getMinutesLeft();
        String title = Geo.toDuration(left) + " 뒤 출발해야 해요";
        if (left == 0) {
            title = "지금 출발해야 해요";
        } else if (left < 0) {
            title = "출발 시각이 " + Geo.toDuration(-left) + " 지났어요";
        }
        String text = leave.getName() + "에 계획대로 닿으려면 " + leave.getLeaveAt() + "에 출발";
        if (leave.isAtStop()) {
            text = leave.getName() + " 출발 " + leave.getLeaveAt() + (leave.getTo() == null ? "" : " → " + leave.getTo());
        }
        LiveAlert alert = newAlert("leave-" + leave.getStopId() + "-" + left, left > 0 ? "warn" : "danger", title, text);
        alert.setRepeat(true);
        return alert;
    }

    /** 알림 하나 만들기 */
    private LiveAlert newAlert(String key, String level, String title, String text) {
        LiveAlert alert = new LiveAlert();
        alert.setKey(key);
        alert.setLevel(level);
        alert.setTitle(title);
        alert.setText(text);
        return alert;
    }
}
