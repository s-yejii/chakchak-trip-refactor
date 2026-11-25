package com.tripbiseo.live.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tripbiseo.common.auth.LoginUser;
import com.tripbiseo.common.dto.OkResponse;
import com.tripbiseo.live.dto.Alternative;
import com.tripbiseo.live.dto.AlternativesRequest;
import com.tripbiseo.live.dto.AlternativesResponse;
import com.tripbiseo.live.dto.ApplyRequest;
import com.tripbiseo.live.dto.ApplyResponse;
import com.tripbiseo.live.dto.AssistRequest;
import com.tripbiseo.live.dto.AssistResponse;
import com.tripbiseo.live.dto.InsertRequest;
import com.tripbiseo.live.dto.InsertResponse;
import com.tripbiseo.live.dto.LinkFitRequest;
import com.tripbiseo.live.dto.LinkFitResponse;
import com.tripbiseo.live.dto.LocationRequest;
import com.tripbiseo.live.dto.PreviewRequest;
import com.tripbiseo.live.dto.RecommendRequest;
import com.tripbiseo.live.dto.RecommendResponse;
import com.tripbiseo.live.dto.SkipRequest;
import com.tripbiseo.live.dto.StatusResponse;
import com.tripbiseo.live.dto.SwapCandidate;
import com.tripbiseo.live.dto.TrackRequest;
import com.tripbiseo.live.service.AlternativeService;
import com.tripbiseo.live.service.LiveLinkService;
import com.tripbiseo.live.service.LiveService;
import com.tripbiseo.live.service.StatusService;
import com.tripbiseo.live.service.TrackService;

import lombok.RequiredArgsConstructor;

/** 여행 중 화면. 모든 요청 본문에 지금 위치(lat, lng)가 들어 있어요 */
@RestController
@RequestMapping("/api/trips/{id}/live")
@RequiredArgsConstructor
public class LiveController {

    private final LiveService liveService;
    private final StatusService statusService;
    private final AlternativeService alternativeService;
    private final LiveLinkService liveLinkService;
    private final TrackService trackService;
    private final LoginUser loginUser;

    /** GPS 한 점 저장 + 도착·출발 기록 */
    @PostMapping("/track")
    public OkResponse createTrack(@PathVariable long id, @RequestBody TrackRequest request) {
        trackService.createTrack(loginUser.id(), id, request);
        return new OkResponse();
    }

    /** 지금 상황 다시 계산 */
    @PostMapping("/status")
    public StatusResponse getStatus(@PathVariable long id, @RequestBody LocationRequest request) {
        return statusService.getStatus(loginUser.id(), id, request);
    }

    /** 여행 중 채팅인데 text-to-sql이랑 rag 여기로 요청 들어옴 */
    @PostMapping("/assist")
    public AssistResponse assist(@PathVariable long id, @RequestBody AssistRequest request) {
        return liveService.assist(loginUser.id(), id, request);
    }

    /** 내 반경 안 평점 상위 3곳 추천해줄때 요청 들어옴 */
    @PostMapping("/recommend")
    public RecommendResponse recommend(@PathVariable long id, @RequestBody RecommendRequest request) {
        return liveService.recommend(loginUser.id(), id, request);
    }

    /** 추천 장소를 다음 일정으로 넣기 (바로 다음 일정으로 고정적으로 넣음) */
    @PostMapping("/insert")
    public InsertResponse addRecommendedPlace(@PathVariable long id, @RequestBody InsertRequest request) {
        return liveService.addRecommendedPlace(loginUser.id(), id, request);
    }

    /** 못 가게 된 일정 빼고 다음 장소로 이동할 때 요청 들어옴 */
    @PostMapping("/skip")
    public InsertResponse skipStop(@PathVariable long id, @RequestBody SkipRequest request) {
        return liveService.skipStop(loginUser.id(), id, request);
    }

    /** 대안 A·B·C 만들기 */
    @PostMapping("/alternatives")
    public AlternativesResponse makeAlternatives(@PathVariable long id, @RequestBody AlternativesRequest request) {
        return alternativeService.makeAlternatives(loginUser.id(), id, request);
    }

    /** 고른 대안을 일정에 반영 */
    @PostMapping("/apply")
    public ApplyResponse applyAlternative(@PathVariable long id, @RequestBody ApplyRequest request) {
        return alternativeService.applyAlternative(loginUser.id(), id, request);
    }

    /** 사용자가 고친 남은 일정 계산 (계산만 하고 db엔 안씀, 확정은 /apply 몫) */
    @PostMapping("/preview")
    public Alternative previewAlternative(@PathVariable long id, @RequestBody PreviewRequest request) {
        return alternativeService.previewAlternative(loginUser.id(), id, request);
    }

    /** 링크로 찾은 장소를 남은 일정에 넣어 보기 (계산만 하고 db엔 안씀, 확정은 /apply 몫) */
    @PostMapping("/link-fit")
    public LinkFitResponse fitLinkPlace(@PathVariable long id, @RequestBody LinkFitRequest request) {
        return liveLinkService.fitPlace(loginUser.id(), id, request);
    }

    /** 남은 칸 하나를 바꿀 장소 후보 */
    @GetMapping("/swap-candidates")
    public List<SwapCandidate> getSwapCandidateList(@PathVariable long id, @RequestParam long stopId,
                                                    @RequestParam(required = false) Double lat,
                                                    @RequestParam(required = false) Double lng) {
        return alternativeService.getSwapCandidateList(loginUser.id(), id, stopId, lat, lng);
    }
}

/**post 저장용으로 사용(url창에 남지않음)
 * gep 
 */