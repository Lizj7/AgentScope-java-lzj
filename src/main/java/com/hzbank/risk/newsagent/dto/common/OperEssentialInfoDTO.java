package com.hzbank.risk.newsagent.dto.common;

import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author yf014
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OperEssentialInfoDTO extends OperBaseInfoDTO {

    private String fatherNodeNo;

    private String fatherNodeName;

}
