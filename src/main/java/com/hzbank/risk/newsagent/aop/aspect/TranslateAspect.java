package com.hzbank.risk.newsagent.aop.aspect;

import com.hzbank.risk.newsagent.aop.annotation.TranslateReturnValue;
import com.hzbank.risk.newsagent.dto.common.TranslateReturnValueDTO;
import com.hzbank.risk.newsagent.util.FieldTranslateUtils;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * @author yf014
 */
@Aspect
@Component
public class TranslateAspect {

    @AfterReturning(value = "@annotation(translateReturnValue)", returning = "result")
    public void afterReturning(Object result, TranslateReturnValue translateReturnValue) {
        TranslateReturnValueDTO translateReturnValuedto = TranslateReturnValueDTO.builder()
                .includeFields(translateReturnValue.includeFields())
                .excludeFields(translateReturnValue.excludeFields())
                .policy(translateReturnValue.policy())
                .failedStrategy(translateReturnValue.failedStrategy())
                .build();
        FieldTranslateUtils.translate(result, translateReturnValuedto);
    }

}
