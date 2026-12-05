package com.hzbank.risk.newsagent.dto.tripartite.common;

import lombok.Data;

import java.util.ArrayList;

/**
 * @author lishengnan
 */
@Data
public class JSONResponse<T> {

    private Boolean successed;

    private ArrayList<JSONError> errors;

    private T returnObject;

    private Long exceptionCode;

    private String exceptionMsg;

    private String[] exceptionMsgArgs;

    private String serialNo;

    private String processCode;

    private Long bgCostTime;

}
