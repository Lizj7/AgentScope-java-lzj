package com.hzbank.risk.newsagent.config;

import co.elastic.clients.elasticsearch.ElasticsearchAsyncClient;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import co.elastic.clients.util.ContentType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.Header;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpHost;
import org.apache.http.HttpResponseInterceptor;
import org.apache.http.impl.nio.conn.PoolingNHttpClientConnectionManager;
import org.apache.http.impl.nio.reactor.DefaultConnectingIOReactor;
import org.apache.http.impl.nio.reactor.IOReactorConfig;
import org.apache.http.message.BasicHeader;
import org.apache.http.nio.reactor.IOReactorException;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.elasticsearch.client.sniff.SniffOnFailureListener;
import org.elasticsearch.client.sniff.Sniffer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author yf014
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(ElasticProperties.class)
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ElasticConfig {

    private final ElasticProperties elasticProperties;

//     /**
//      * 创建失败监听器
//      *
//      * @return 失败监听器
//      */
//     @Bean
//     public SniffOnFailureListener sniffOnFailureListener() {
//         return new SniffOnFailureListener();
//     }

//     /**
//      * 创建 RestClient
//      *
//      * @param sniffOnFailureListener 失败监听器
//      * @return RestClient
//      */
//     @Bean
//     public RestClient restClient(SniffOnFailureListener sniffOnFailureListener) {
//         // 创建 RestClient
//         RestClientBuilder restClientBuilder = RestClient.builder(
//                 new HttpHost(elasticProperties.getHost(), elasticProperties.getPort(), elasticProperties.getScheme())
//         );
//         // 设置线程数，默认值：Runtime.getRuntime().availableProcessors()
//         restClientBuilder.setHttpClientConfigCallback(httpClientConfigCallback -> {
//             IOReactorConfig ioReactorConfig = IOReactorConfig.custom().setConnectTimeout(20000).setSoTimeout(1800000)
//                     .setRcvBufSize(4096).setSndBufSize(8192).setSoKeepAlive(true)
//                     .setIoThreadCount(Runtime.getRuntime().availableProcessors()).build();
//             httpClientConfigCallback.disableAuthCaching().setDefaultIOReactorConfig(ioReactorConfig);
//             try {
//                 PoolingNHttpClientConnectionManager connectionManager =
//                         new PoolingNHttpClientConnectionManager(new DefaultConnectingIOReactor(ioReactorConfig));
//                 connectionManager.setMaxTotal(100);
//                 connectionManager.setDefaultMaxPerRoute(20);
//                 httpClientConfigCallback.setConnectionManager(connectionManager);
//             } catch (IOReactorException e) {
//                 log.error("restClientTransport设置PoolingNHttpClientConnectionManager失败！");
//             }
//             // 解决 [es/indices.exists] Missing [X-Elastic-Product] header. 问题
//             httpClientConfigCallback.addInterceptorLast((HttpResponseInterceptor) (httpResponse, httpContext) ->
//                     httpResponse.addHeader("X-Elastic-Product", "Elasticsearch"));
//             return httpClientConfigCallback;
//         });
//         // 设置超时时间，默认值：setConnectTimeout(1000) setSocketTimeout(30000);
//         restClientBuilder.setRequestConfigCallback(requestConfigCallback -> {
//             requestConfigCallback.setConnectTimeout(10000).setSocketTimeout(90000).setConnectionRequestTimeout(5000);
//             return requestConfigCallback;
//         });
//         // 设置请求头
//         restClientBuilder.setDefaultHeaders(
//                 new Header[]{new BasicHeader(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_JSON)}
//         );
//         // 设置失败监听器
//         restClientBuilder.setFailureListener(sniffOnFailureListener);
//         return restClientBuilder.build();
//     }

//     /**
//      * 创建嗅探器
//      *
//      * @param sniffOnFailureListener 失败监听器
//      * @param restClient             restClient
//      * @return 嗅探器
//      */
//     @Bean
//     public Sniffer sniffer(SniffOnFailureListener sniffOnFailureListener, RestClient restClient) {
//         // 创建嗅探器，设置每次节点发生故障时收到通知的侦听器，内部嗅探到故障时被启动
//         Sniffer sniffer = Sniffer.builder(restClient).setSniffIntervalMillis(300000)
//                 .setSniffAfterFailureDelayMillis(60000).build();
//         // 启用嗅探器
//         sniffOnFailureListener.setSniffer(sniffer);
//         return sniffer;
//     }

//     /**
//      * 创建 Java 低级 REST 客户端
//      *
//      * @param restClient restClient
//      * @return Java 低级 REST 客户端
//      */
//     @Bean
//     public RestClientTransport restClientTransport(RestClient restClient) {
//         // 创建 Java 低级 REST 客户端
//         return new RestClientTransport(restClient, new JacksonJsonpMapper());
//     }

//     /**
//      * 创建 同步 Java API Client
//      *
//      * @param restClientTransport Java 低级 REST 客户端
//      * @return 同步 Java API Client
//      */
//     @Bean
//     public ElasticsearchClient elasticsearchClient(RestClientTransport restClientTransport) {
//         // 创建 同步 Java API Client
//         return new ElasticsearchClient(restClientTransport);
//     }

//     /**
//      * 创建 异步 Java API Client
//      *
//      * @param restClientTransport Java 低级 REST 客户端
//      * @return 异步 Java API Client
//      */
//     @Bean
//     public ElasticsearchAsyncClient elasticsearchAsyncClient(RestClientTransport restClientTransport) {
//         // 创建 异步 Java API Client
//         return new ElasticsearchAsyncClient(restClientTransport);
//     }

}