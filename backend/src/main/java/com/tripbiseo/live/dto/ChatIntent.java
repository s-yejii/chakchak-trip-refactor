package com.tripbiseo.live.dto;

import lombok.Data;

/** 여행 중 채팅 말 분류 결과 (규칙 또는 Gemini JSON이 이 모양) */
@Data
public class ChatIntent {
    private String kind;                         // recommend / change / question
    private String category;                     // recommend일 때 장소 종류: 카페 / 디저트 / 식당 / 술집
}
