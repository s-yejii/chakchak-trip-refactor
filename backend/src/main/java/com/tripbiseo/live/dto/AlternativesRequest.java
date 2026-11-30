package com.tripbiseo.live.dto;

import lombok.Data;

/** POST /live/alternatives 요청 */
@Data
public class AlternativesRequest {
    private Double lat;
    private Double lng;
}
