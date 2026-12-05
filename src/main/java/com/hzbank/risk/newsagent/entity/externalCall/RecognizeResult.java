package com.hzbank.risk.newsagent.entity.externalCall;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RecognizeResult {

    private String result;

    private Long logId;

}
