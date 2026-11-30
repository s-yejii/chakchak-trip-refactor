package com.tripbiseo.live.service;

import static com.tripbiseo.common.exception.ApiException.fail;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tripbiseo.common.util.Geo;
import com.tripbiseo.live.dto.Alternative;
import com.tripbiseo.live.dto.AlternativesRequest;
import com.tripbiseo.live.dto.ApplyRequest;
import com.tripbiseo.live.dto.AssistRequest;
import com.tripbiseo.live.dto.AssistResponse;
import com.tripbiseo.live.dto.ChatIntent;
import com.tripbiseo.live.dto.InsertRequest;
import com.tripbiseo.live.dto.InsertResponse;
import com.tripbiseo.live.dto.LocationRequest;
import com.tripbiseo.live.dto.PlaceAskResult;
import com.tripbiseo.live.dto.RecommendRequest;
import com.tripbiseo.live.dto.RecommendResponse;
import com.tripbiseo.live.dto.SkipRequest;
import com.tripbiseo.trip.dto.Place;
import com.tripbiseo.trip.dto.Stop;
import com.tripbiseo.trip.dto.Trip;
import com.tripbiseo.trip.service.PlaceService;
import com.tripbiseo.trip.service.TripService;

import lombok.RequiredArgsConstructor;

/**
 * ④ 여행 중 AI 채팅 → 근처 추천 → 일정에 넣기. 추천 계산은 PlaceRecommender, 대안은 AlternativeServiceImpl, 지금 상황은 StatusServiceImpl.
 * AI 원칙: 규칙 먼저, 애매할 때만 Gemini(분류·답 문장만). 추천·시각 계산은 코드로. 좌표는 프롬프트에 넣지 않음.
 */
@Service
@RequiredArgsConstructor
public class LiveServiceImpl implements LiveService {

    private static final int MAX_MESSAGE_LENGTH = 300;

    private final TripService tripService;
    private final PlaceService placeService;
    private final StatusService statusService;             // 질문 답할 때 오늘 상황 (RAG의 근거)
    private final AlternativeService alternativeService;   // "일정 바꿔줘" → 대안, 일정에 넣기 → 대안 적용 재사용
    private final LiveTripReader liveTripReader;           // 공통 오류 검사 + 진행 중인 여행
    private final LiveStopFinder liveStopFinder;
    private final AlternativeCalculator alternativeCalculator;
    private final LiveChatClassifier liveChatClassifier;   // 말 분류 (규칙 → Gemini)
    private final LiveChatAnswerer liveChatAnswerer;       // 질문 답 (템플릿 → Gemini RAG)
    private final PlaceAskService placeAskService;         // 추천 질문 → SQL로 바꿔 찾기 (Text-to-SQL, 11/08)
    private final PlaceRecommender placeRecommender;       // 근처 가게 추천 (④ 도우미)

    /** 여행 중 채팅: 말 분류 → 추천이면 질문으로 바로 찾기(못 찾으면 반경 묻기), 바꾸기면 대안, 질문이면 오늘 상황으로 답 */
    @Override
    public AssistResponse assist(long memberId, long tripId, AssistRequest request) {
        String message = request.getMessage() == null ? "" : request.getMessage().trim();
        if (message.isEmpty() || message.length() > MAX_MESSAGE_LENGTH) {
            throw fail(400, "메시지를 1~300자로 입력해 주세요.");
        }
        liveTripReader.getOngoingTrip(memberId, tripId, request.getLat(), request.getLng());
        AssistResponse response = new AssistResponse();
        // 이어지는 질문("이 중에 …", 11/13): 앞 결과 안에서 다시 찾음. 아니면 앞 결과는 안 씀
        if (liveChatClassifier.isFollowUp(message, request.getPrevPlaceIds())) {
            ChatIntent intent = liveChatClassifier.classifyFollowUp(message, request.getPrevMessage());
            answerRecommend(response, memberId, tripId, request, message, intent, true);
            return response;
        }
        ChatIntent intent = liveChatClassifier.classify(message);
        if ("recommend".equals(intent.getKind())) {
            answerRecommend(response, memberId, tripId, request, message, intent, false);
        } else if ("change".equals(intent.getKind())) {
            response.setKind("alternatives");
            response.setData(alternativeService.makeAlternatives(memberId, tripId, toAlternativesRequest(request, message)));
        } else {
            response.setKind("text");
            response.setText(liveChatAnswerer.answer(message, statusService.getStatus(memberId, tripId, toLocation(request))));
        }
        return response;
    }

    /** 반경 안 추천 3곳 (계산은 PlaceRecommender가 함) */
    @Override
    public RecommendResponse recommend(long memberId, long tripId, RecommendRequest request) {
        return placeRecommender.recommend(memberId, tripId, request);
    }

    /**
     * 추천 장소를 바로 다음 일정으로. 새 칸을 맨 앞에 둔 "대안"을 계산해서 대안 적용(applyAlternative)으로 저장해요.
     * 고정 일정에 늦으면 저장 뒤 여행 중 화면의 늦음 알림·대안이 맡아요
     * replaceStopId가 있으면 맨 앞 대신 그 칸 자리에 넣고, 그 칸은 skipped (놓친 예약 바꾸기, 11/12)
     * afterStopId가 있으면 그 칸 다음에 넣음 (사용자가 넣을 자리를 고름, 11/13)
     */
    @Override
    @Transactional
    public InsertResponse addRecommendedPlace(long memberId, long tripId, InsertRequest request) {
        Trip trip = liveTripReader.getOngoingTrip(memberId, tripId, request.getLat(), request.getLng());
        Place place = placeService.getPlace(request.getPlaceId()); // 없으면 404 "장소를 찾을 수 없어요."
        List<Stop> todayStops = liveStopFinder.getTodayStops(trip);
        Stop current = liveStopFinder.findCurrentStop(todayStops, request.getLat(), request.getLng());
        if (isPlanned(todayStops, current, place.getId())) {
            throw fail(400, "이미 일정에 있는 곳이에요."); // 같은 곳을 두 번 넣지 않게 (11/13)
        }

        if (request.getReplaceStopId() != null) {
            findRemainingStop(todayStops, current, request.getReplaceStopId(), "바꿀 일정을 찾을 수 없어요."); // 남은 칸이 아니면 400
        }
        Stop after = null;
        if (request.getAfterStopId() != null) {
            after = findRemainingStop(todayStops, current, request.getAfterStopId(), "넣을 자리를 찾을 수 없어요."); // 남은 칸이 아니면 400
        }
        Stop newStop = toNewStop(place, liveStopFinder.getToday(trip));
        List<Stop> plan = makeInsertPlan(todayStops, current, newStop, request.getReplaceStopId(), request.getAfterStopId());
        plan = alternativeCalculator.copyStops(plan); // 원본을 고치지 않게 복사본으로 계산
        Alternative result = alternativeCalculator.calculate(trip, current, plan, request.getLat(), request.getLng());
        alternativeService.applyAlternative(memberId, tripId, toApplyRequest(result, request.getLat(), request.getLng(), "insert"));

        InsertResponse response = new InsertResponse();
        response.setTrip(tripService.getTrip(memberId, tripId));
        response.setMessage(getInsertMessage(place, after, plan, result));
        return response;
    }

    /** 못 가게 된 일정 하나를 빼고, 남은 일정을 앞으로 당겨 다시 계산 (11/12 놓친 예약) */
    @Override
    @Transactional // 칸 빼기(skipped) + 남은 칸 시각 다시 저장. 하나라도 실패하면 전부 되돌림
    public InsertResponse skipStop(long memberId, long tripId, SkipRequest request) {
        Trip trip = liveTripReader.getOngoingTrip(memberId, tripId, request.getLat(), request.getLng());
        List<Stop> todayStops = liveStopFinder.getTodayStops(trip);
        Stop current = liveStopFinder.findCurrentStop(todayStops, request.getLat(), request.getLng());
        Stop skipped = findRemainingStop(todayStops, current, request.getStopId(), "바꿀 일정을 찾을 수 없어요."); // 없으면 400

        List<Stop> plan = new ArrayList<>();
        for (Stop stop : todayStops) {
            if (liveStopFinder.isRemaining(stop, current) && stop != skipped) {
                plan.add(stop);
            }
        }
        if (plan.isEmpty()) {
            tripService.skipStops(memberId, tripId, List.of(skipped.getId())); // 뒤에 남은 칸이 없으면 빼기만
        } else {
            // plan에 없는 칸(뺀 칸)은 applyAlternative가 skipped로 바꿈
            plan = alternativeCalculator.copyStops(plan);
            Alternative result = alternativeCalculator.calculate(trip, current, plan, request.getLat(), request.getLng());
            alternativeService.applyAlternative(memberId, tripId, toApplyRequest(result, request.getLat(), request.getLng(), "skip"));
        }
        InsertResponse response = new InsertResponse();
        response.setTrip(tripService.getTrip(memberId, tripId));
        response.setMessage(skipped.getName() + "을(를) 빼고 남은 일정을 다시 계산했어요.");
        return response;
    }

    // ---------------------------------------------------------------- 채팅 도우미

    /** 추천 질문: Text-to-SQL로 바로 찾기 (places). AI로 못 찾으면 예전처럼 반경 묻기 (ask-radius). isFollowUp이면 앞 결과 안에서 */
    private void answerRecommend(AssistResponse response, long memberId, long tripId, AssistRequest request,
                                 String message, ChatIntent intent, boolean isFollowUp) {
        String prevMessage = isFollowUp ? request.getPrevMessage() : null;
        List<String> prevPlaceIds = isFollowUp ? request.getPrevPlaceIds() : null;
        PlaceAskResult found = placeAskService.findPlaces(memberId, tripId, message, prevMessage, prevPlaceIds,
                request.getLat(), request.getLng());
        if (found.isFallback()) {
            response.setKind("ask-radius");
            response.setCategory(intent.getCategory());
            return;
        }
        response.setKind("places");
        response.setFound(found);
    }

    private AlternativesRequest toAlternativesRequest(AssistRequest request, String message) {
        AlternativesRequest alternativesRequest = new AlternativesRequest();
        alternativesRequest.setLat(request.getLat());
        alternativesRequest.setLng(request.getLng());
        alternativesRequest.setReason("request");
        alternativesRequest.setRequest(message);
        return alternativesRequest;
    }

    private LocationRequest toLocation(AssistRequest request) {
        LocationRequest location = new LocationRequest();
        location.setLat(request.getLat());
        location.setLng(request.getLng());
        return location;
    }

    // ---------------------------------------------------------------- 일정에 넣기 도우미

    /** 추천 장소로 만든 새 칸 (id 없음 → 대안 적용이 createStop으로 저장) */
    private Stop toNewStop(Place place, int today) {
        Stop stop = new Stop();
        stop.setDay(today);
        stop.setPlaceId(place.getId());
        stop.setName(place.getName());
        stop.setCategory(place.getCategory());
        stop.setAddress(place.getAddress());
        stop.setLat(place.getLat());
        stop.setLng(place.getLng());
        stop.setStay(placeRecommender.getStay(place.getCategory()));
        stop.setFixed(false);
        stop.setState("todo");
        return stop;
    }

    private ApplyRequest toApplyRequest(Alternative result, Double lat, Double lng, String key) {
        ApplyRequest apply = new ApplyRequest();
        apply.setKey(key);
        apply.setStops(result.getStops());
        apply.setLat(lat);
        apply.setLng(lng);
        return apply;
    }

    // ---------------------------------------------------------------- 놓친 예약 도우미 (11/12)

    /**
     * 넣을 일정: replaceStopId가 있으면 그 칸 자리에 (그 칸은 빠져서 skipped가 됨),
     * afterStopId가 있으면 그 칸 바로 뒤에, 둘 다 없으면 맨 앞에
     */
    private List<Stop> makeInsertPlan(List<Stop> todayStops, Stop current, Stop newStop, Long replaceStopId, Long afterStopId) {
        List<Stop> plan = new ArrayList<>();
        if (replaceStopId == null && afterStopId == null) {
            plan.add(newStop);
        }
        for (Stop stop : todayStops) {
            if (!liveStopFinder.isRemaining(stop, current)) {
                continue;
            }
            plan.add(stop.getId().equals(replaceStopId) ? newStop : stop);
            if (stop.getId().equals(afterStopId)) {
                plan.add(newStop);
            }
        }
        return plan;
    }

    /** 이 장소가 지금 있는 칸이거나 남은 칸에 이미 있는지 (다녀온 곳은 다시 넣어도 됨) */
    private boolean isPlanned(List<Stop> todayStops, Stop current, String placeId) {
        for (Stop stop : todayStops) {
            boolean isAhead = stop == current || liveStopFinder.isRemaining(stop, current);
            if (isAhead && placeId.equals(stop.getPlaceId())) {
                return true;
            }
        }
        return false;
    }

    /** 남은 칸 중 id가 같은 칸. 없으면 400 (message) */
    private Stop findRemainingStop(List<Stop> todayStops, Stop current, Long stopId, String message) {
        for (Stop stop : todayStops) {
            if (liveStopFinder.isRemaining(stop, current) && stop.getId().equals(stopId)) {
                return stop;
            }
        }
        throw fail(400, message);
    }

    /** "카페OO을(를) 다음 일정으로 넣었어요. 세종문화회관에는 12분 여유가 있어요." */
    private String getInsertMessage(Place place, Stop after, List<Stop> plan, Alternative result) {
        String where = after == null ? "다음 일정으로" : after.getName() + " 다음에";
        String message = place.getName() + "을(를) " + where + " 넣었어요. ";
        Stop fixedStop = liveStopFinder.findFixedStop(plan, null);
        if (fixedStop == null) {
            return message + "이후 일정 시각을 다시 계산했어요.";
        }
        if (result.getSlackMin() >= 0) {
            return message + fixedStop.getName() + "에는 " + Geo.toDuration(result.getSlackMin()) + " 여유가 있어요.";
        }
        return message + "그래도 " + fixedStop.getName() + "에 " + Geo.toDuration(-result.getSlackMin()) + " 늦어요. '대안 보기'를 확인하세요.";
    }
}
