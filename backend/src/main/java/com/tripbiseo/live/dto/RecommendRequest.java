package com.tripbiseo.live.dto;

import lombok.Data;

/** POST /live/recommend 요청 */
@Data
public class RecommendRequest {
    private Double lat;
    private Double lng;
    private Integer radius;   // 반경(m) 100~3000, 필수
    private String category;  // 장소 종류 (식당·맛집·밥 등이면 음식점 전체)
    private Double toLat;     // onRoute일 때 다음 고정 일정 좌표 (덜 돌아가는 순에 씀, 선택, 11/17)
    private Double toLng;
    private Boolean onRoute;  // similarTo와 같이 true면 [다음 고정 일정 가는 길]: 5곳까지, 평점 높은 순 (선택, 11/17)
    private String similarTo; // 놓친 장소 id. 있으면 업종(biz_type)이 겹치는 곳만, 같은 브랜드 다른 지점 먼저 (선택, 11/12)
}
