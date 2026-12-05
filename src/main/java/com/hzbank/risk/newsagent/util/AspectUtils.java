package com.hzbank.risk.newsagent.util;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.util.Objects;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class AspectUtils {

    /**
     * 根据spel获取参数中的属性值
     *
     * @param key            spel表达式
     * @param parameterNames 参数名称
     * @param args           参数值
     * @return 返回
     */
    public static String spel(String key, String[] parameterNames, Object[] args) {
        if (StrUtil.isBlank(key) || ArrayUtil.isEmpty(parameterNames) || ArrayUtil.isEmpty(args)) {
            return key;
        }
        EvaluationContext evaluationContext = new StandardEvaluationContext();
        for (int i = 0; i < parameterNames.length; i++) {
            evaluationContext.setVariable(parameterNames[i], args[i]);
        }
        Object object = new SpelExpressionParser().parseExpression(key).getValue(evaluationContext);
        if (Objects.isNull(object)) {
            return key;
        }
        return object.toString();
    }

}
