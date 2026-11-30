package com.tripbiseo.live.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/** POST /live/alternatives 응답 */
@Data
public class AlternativesResponse {
    private List<Alternative> alternatives = new ArrayList<>(); // 1~3개
}
