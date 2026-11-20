package com.tripbiseo.live.controller;

import java.util.List;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tripbiseo.common.auth.LoginUser;
import com.tripbiseo.live.dto.EmbedResult;
import com.tripbiseo.live.dto.MoodCompareRequest;
import com.tripbiseo.live.dto.MoodCompareResponse;
import com.tripbiseo.live.dto.MoodMatch;
import com.tripbiseo.live.dto.MoodRankRequest;
import com.tripbiseo.live.service.ReviewRagService;

import lombok.RequiredArgsConstructor;

/**
 * 개발·평가용: 리뷰 RAG(Review RAG) 관련 요청을 받음
 * 셋 다 Gemini 한도를 쓰는 개발·평가용이라 관리 계정(ragadmin)을 만들어서 사용했음
 */
@RestController
@RequestMapping("/api/live/rag")
@RequiredArgsConstructor
public class ReviewRagController {

    private final ReviewRagService reviewRagService;
    private final LoginUser loginUser;

    /** 리뷰 임베딩 채우기 // 한 번에 limit개(기본 1000)까지, 안에서는 100개씩 나눠 보냄. remaining이 0이 될 때까지 여러 번 부름 */
    @PostMapping("/embed")
    public EmbedResult embedReviews(@RequestParam(defaultValue = "1000") int limit) {
        reviewRagService.checkAdmin(loginUser.id());
        return reviewRagService.embedReviews(limit);
    }

    /** 평가용: 같은 후보에서 A(글자)·B(벡터)·C(RAG) 결과를 나란히 (docs/rag-eval/run_eval.py가 부름) */
    @PostMapping("/compare")
    public MoodCompareResponse compareMood(@RequestBody MoodCompareRequest request) {
        reviewRagService.checkAdmin(loginUser.id());
        return reviewRagService.compareMood(request);
    }

    /** 후보 가게들을 분위기로 줄 세워 보기 (개발·평가용) */
    @PostMapping("/rank")
    public List<MoodMatch> rankByMood(@RequestBody MoodRankRequest request) {
        reviewRagService.checkAdmin(loginUser.id());
        return reviewRagService.rankByMood(request.getPlaceIds(), request.getMood());
    }
}
