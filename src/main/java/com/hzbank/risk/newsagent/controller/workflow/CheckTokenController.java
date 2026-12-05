package com.hzbank.risk.newsagent.controller.workflow;

import com.hzbank.risk.newsagent.dto.workflow.TestDTO;
import com.hzbank.risk.newsagent.handler.pool.MdcThreadPoolTest;
import com.hzbank.risk.newsagent.handler.pool.ThreadPoolTest;
import com.hzbank.risk.newsagent.util.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

/**
 * @author yf071
 */
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
@Tag(name = "测试", description = "CheckTokenController")
public class CheckTokenController {

    //private final RocketTestProducer rocketTestProducer;

    /**
     * 测试
     *
     * @return 返回
     */
    @GetMapping("/sso/helloWord")
    public ResultObject<String> helloWord() throws InterruptedException {
        log.info("父线程号：{}", Thread.currentThread().getId());
        log.info("父mdc.traceId:{}", MdcUtils.getTraceId());
        log.info("父mdc.spanId:{}", MdcUtils.getSpanId());
        CompletableFuture.runAsync(
                () -> {
                    log.info("Runnable 子线程号：{}", Thread.currentThread().getId());
                    log.info("Runnable 子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("Runnable 子mdc.spanId:{}", MdcUtils.getSpanId());
                }
        );
        Thread.sleep(1000);
        CompletableFuture.runAsync(
                MdcRunnable.builder().runnable(
                        () -> {
                            log.info("Runnable MDC子线程号：{}", Thread.currentThread().getId());
                            log.info("Runnable MDC子mdc.traceId:{}", MdcUtils.getTraceId());
                            log.info("Runnable MDC子mdc.spanId:{}", MdcUtils.getSpanId());
                        }
                ).build()
        );
        Thread.sleep(1000);
        CompletableFuture<String> completableFuture1 = CompletableFuture.supplyAsync(
                () -> {
                    log.info("Supplier 子线程号：{}", Thread.currentThread().getId());
                    log.info("Supplier 子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("Supplier 子mdc.spanId:{}", MdcUtils.getSpanId());
                    return "Supplier completableFuture1 hello word!";
                }
        );
        Thread.sleep(1000);
        CompletableFuture<String> completableFuture2 = CompletableFuture.supplyAsync(
                MdcSupplier.<String>builder().supplier(
                        () -> {
                            log.info("Supplier MDC子线程号：{}", Thread.currentThread().getId());
                            log.info("Supplier MDC子mdc.traceId:{}", MdcUtils.getTraceId());
                            log.info("Supplier MDC子mdc.spanId:{}", MdcUtils.getSpanId());
                            return "Supplier completableFuture2 hello word!";
                        }
                ).build()
        );
        Thread.sleep(1000);
        try {
            log.info("completableFuture1.get():{}", completableFuture1.get());
            log.info("completableFuture2.get():{}", completableFuture2.get());
        } catch (InterruptedException | ExecutionException ignored) {
        }
        ThreadPoolTest.execute(
                () -> {
                    log.info("ThreadPoolTest Runnable 子线程号：{}", Thread.currentThread().getId());
                    log.info("ThreadPoolTest Runnable 子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("ThreadPoolTest Runnable 子mdc.spanId:{}", MdcUtils.getSpanId());
                }
        );
        Thread.sleep(1000);
        MdcThreadPoolTest.execute(
                () -> {
                    log.info("MdcThreadPoolTest Runnable MDC子线程号：{}", Thread.currentThread().getId());
                    log.info("MdcThreadPoolTest Runnable MDC子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("MdcThreadPoolTest Runnable MDC子mdc.spanId:{}", MdcUtils.getSpanId());
                }
        );
        Thread.sleep(1000);
        Future<String> future1 = ThreadPoolTest.submit(
                () -> {
                    log.info("ThreadPoolTest Callable 子线程号：{}", Thread.currentThread().getId());
                    log.info("ThreadPoolTest Callable 子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("ThreadPoolTest Callable 子mdc.spanId:{}", MdcUtils.getSpanId());
                    return "Callable ThreadPoolTest hello word!";
                }
        );
        Thread.sleep(1000);
        Future<String> future2 = MdcThreadPoolTest.submit(
                () -> {
                    log.info("MdcThreadPoolTest Callable MDC子线程号：{}", Thread.currentThread().getId());
                    log.info("MdcThreadPoolTest Callable MDC子mdc.traceId:{}", MdcUtils.getTraceId());
                    log.info("MdcThreadPoolTest Callable MDC子mdc.spanId:{}", MdcUtils.getSpanId());
                    return "Callable MdcThreadPoolTest hello word!";
                }
        );
        Thread.sleep(1000);
        try {
            log.info("future1.get():{}", future1.get());
            log.info("future2.get():{}", future2.get());
        } catch (InterruptedException | ExecutionException ignored) {
        }
        return ResultObject.success("hello word!");
    }

    /**
     * 测试
     *
     * @return 返回
     */
    @GetMapping("/sso/text")
    public ResultObject<String> text(String text) {
        return ResultObject.success(text);
    }

    /**
     * 测试
     *
     * @return 返回
     */
    @GetMapping("/sso/fieldTranslate")
    public ResultObject<TestDTO> fieldTranslate() {
        TestDTO testDto = TestDTO.builder().test("205210").build();
        FieldTranslateUtils.translate(testDto);
        return ResultObject.success(testDto);
    }

}
