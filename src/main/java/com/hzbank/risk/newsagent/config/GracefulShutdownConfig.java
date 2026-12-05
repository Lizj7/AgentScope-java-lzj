package com.hzbank.risk.newsagent.config;

// import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.alibaba.cloud.nacos.registry.NacosAutoServiceRegistration;
import com.hzbank.risk.newsagent.handler.pool.MdcThreadPoolTest;
import com.hzbank.risk.newsagent.handler.pool.ThreadPoolTest;
import com.hzbank.risk.newsagent.util.IpUtils;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
// import org.elasticsearch.client.RestClient;
// import org.elasticsearch.client.sniff.Sniffer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// import java.io.IOException;
import java.util.Objects;

/**
 * @author yf014
 * <p>
 * 优雅停机时，关闭自定义内容
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class GracefulShutdownConfig {

    @Value(value = "${app-name}")
    private String appName;

    private final NacosAutoServiceRegistration nacosAutoServiceRegistration;

    // ES 逻辑暂未使用，先注释掉相关 client 注入
    // private final RestClient restClient;
    //
    // private final Sniffer sniffer;
    //
    // private final RestClientTransport restClientTransport;

    @EventListener
    public void gracefulShutdown(AvailabilityChangeEvent<ReadinessState> availabilityChangeEvent) {
        if (Objects.isNull(availabilityChangeEvent) || Objects.isNull(availabilityChangeEvent.getState())) {
            return;
        }
        if (availabilityChangeEvent.getState() != ReadinessState.REFUSING_TRAFFIC) {
            return;
        }
        // nacos下线
        nacos();
        // 消息队列消费者下线，Rocket和Rabbit如果通过spring-boot-starter引入，底层都实现了SmartLifecycle，不需要介入
    }

    private void nacos() {
        nacosAutoServiceRegistration.stop();
        log.info("appName：{}，ip:{}，nacos下线完成，再等待35秒，目的是等其它节点刷新本地实例缓存", appName, IpUtils.getHostAddress());
        try {
            Thread.sleep(35000);
        } catch (InterruptedException ignored) {
        }
        log.info("appName：{}，ip:{}，nacos下线完成，等待35秒完成", appName, IpUtils.getHostAddress());
    }

    /**
     * 自定义内容等到销毁 bean 时关闭
     */
    @PreDestroy
    public void destroy() {
        log.info("优雅停机，关闭自定义内容开始！");
        // ES 逻辑暂未使用，先注释掉 Elasticsearch REST 客户端的关闭
        // try {
        //     restClient.close();
        //     sniffer.close();
        //     restClientTransport.close();
        // } catch (IOException e) {
        //     log.error("Elasticsearch Java 低级 REST 客户端关闭失败！", e);
        // }
        //rocketMqTemplate.destroy();
        ThreadPoolTest.shutdown();
        MdcThreadPoolTest.shutdown();
        log.info("优雅停机，关闭自定义内容结束！");
    }

}
