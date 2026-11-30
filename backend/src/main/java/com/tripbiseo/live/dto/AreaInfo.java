package com.tripbiseo.live.dto;

import lombok.Data;

/** '지금 갈 수 있는 구역' 기준 */
@Data
public class AreaInfo {
    private int slackMin;     // 기준 일정까지 여유(분)
}
