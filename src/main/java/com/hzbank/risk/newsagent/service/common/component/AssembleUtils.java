package com.hzbank.risk.newsagent.service.common.component;

// import co.elastic.clients.elasticsearch.ElasticsearchAsyncClient;
// import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.hzbank.ecm.client.bm.EcmBmClient;
import com.hzbank.risk.newsagent.config.TranslationProperties;
import com.hzbank.risk.newsagent.service.common.persistent.*;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.service.common.utils.*;
import com.hzbank.risk.newsagent.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 初始化工具类
 *
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class AssembleUtils implements InitializingBean {

    private final ApplicationContext applicationContext;

    private final TranslationProperties translationProperties;

    private final EcmBmClient ecmBmClient;

    // ES 逻辑暂未使用，先注释掉相关 client 注入
    // private final ElasticsearchClient elasticsearchClient;
    //
    // private final ElasticsearchAsyncClient elasticsearchAsyncClient;

    private final CoreService coreService;

    private final CustManageService custManageService;

    private final CustService custService;

    private final EmployeeService employeeService;

    private final FlyWolfService flyWolfService;

    private final MessageService messageService;

    private final MpssService mpssService;

    private final NodeAreaRelaService nodeAreaRelaService;

    private final NodeAreaService nodeAreaService;

    private final NodeService nodeService;

    private final OperService operService;

    private final PostService postService;

    private final RoleService roleService;

    private final SortService sortService;

    private final CipherService cipherService;

    @Override
    public void afterPropertiesSet() {
        PropertiesUtils.setApplicationContext(applicationContext);
        log.info("组装PropertiesUtils完成");
        SpringContextUtils.setApplicationContext(applicationContext);
        log.info("组装SpringContextUtils完成");
        FieldTranslateUtils.setTranslationProperties(translationProperties);
        log.info("组装FieldTranslateUtils完成");
        EcmUtils.setEcmBmClient(ecmBmClient);
        log.info("组装EcmUtils完成");
        // ES 逻辑暂未使用，先注释掉 ElasticUtils 的装配
        // ElasticUtils.setElasticsearchClient(elasticsearchClient);
        // ElasticUtils.setElasticsearchAsyncClient(elasticsearchAsyncClient);
        // log.info("组装ElasticUtils完成");
        CoreUtils.setCoreService(coreService);
        log.info("组装CoreUtils完成");
        CustManageUtils.setCustManageService(custManageService);
        log.info("组装CustManageUtils完成");
        CustUtils.setCustService(custService);
        log.info("组装CustUtils完成");
        EmployeeUtils.setEmployeeService(employeeService);
        log.info("组装EmployeeUtils完成");
        FlyWolfUtils.setFlyWolfService(flyWolfService);
        log.info("组装FlyWolfUtils完成");
        MessageUtils.setMessageService(messageService);
        log.info("组装MessageUtils完成");
        MpssUtils.setMpssService(mpssService);
        log.info("组装MpssUtils完成");
        NodeAreaRelaUtils.setNodeAreaRelaService(nodeAreaRelaService);
        log.info("组装NodeAreaRelaUtils完成");
        NodeAreaUtils.setNodeAreaService(nodeAreaService);
        log.info("组装NodeAreaUtils完成");
        NodeUtils.setNodeService(nodeService);
        log.info("组装NodeUtils完成");
        OperUtils.setOperService(operService);
        log.info("组装OperUtils完成");
        PostUtils.setPostService(postService);
        log.info("组装PostUtils完成");
        RoleUtils.setRoleService(roleService);
        log.info("组装RoleUtils完成");
        SortUtils.setSortService(sortService);
        log.info("组装SortUtils完成");
        CipherUtils.setCipherService(cipherService);
        log.info("组装 CipherUtils 完成");
    }

}
