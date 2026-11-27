package com.tripbiseo.live.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Data;

/**
 * POST /live/assist 응답. kind에 따라 같이 오는 칸이 달라서 null인 칸은 응답에서 뺌
 *   places → found / ask-radius → category / alternatives → data / text → text
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AssistResponse {
    private String kind;                 // places / ask-radius / alternatives / text
    private PlaceAskResult found;        // places일 때: AI에게 묻기(Text-to-SQL)로 찾은 결과 (11/08)
    private String category;             // ask-radius일 때 (기본 "카페")
    private AlternativesResponse data;   // alternatives일 때 (reason "request")
    private String text;                 // text일 때
}
