package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.util.MdcRunnable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Schedulers;

/** 覆盖 SDK 内部 boundedElastic、parallel 调度及定时发射。 */
@Configuration
public class ReactorMdcPropagationConfiguration implements InitializingBean, DisposableBean {
    private static final String HOOK = "risk-agent-mdc";

    /** Reactor 调度异步任务时捕获提交线程快照。 */
    @Override
    public void afterPropertiesSet() {
        Schedulers.onScheduleHook(HOOK, task -> MdcRunnable.builder().runnable(task).build());
    }

    /** 仅移除本应用注册的钩子。 */
    @Override
    public void destroy() {
        Schedulers.resetOnScheduleHook(HOOK);
    }
}
