package com.agentscope.platform.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;

import org.apache.ibatis.logging.slf4j.Slf4jImpl;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.util.Map;
import java.util.WeakHashMap;

import javax.sql.DataSource;

/** 为数据库测试创建真实 XML Mapper，并与 Spring 测试事务共享连接。 */
public final class MybatisTestSupport {

    private static final Map<DataSource, SqlSessionTemplate> SESSIONS = new WeakHashMap<>();

    private MybatisTestSupport() {}

    public static synchronized <T> T mapper(Class<T> mapperType, DataSource dataSource) {
        try {
            SqlSessionTemplate session = SESSIONS.get(dataSource);
            if (session == null) {
                MybatisConfiguration configuration = new MybatisConfiguration();
                configuration.setMapUnderscoreToCamelCase(false);
                configuration.setLogImpl(Slf4jImpl.class);
                MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
                factory.setDataSource(dataSource);
                factory.setConfiguration(configuration);
                factory.setMapperLocations(
                        new PathMatchingResourcePatternResolver()
                                .getResources("classpath*:/mapper/**/*.xml"));
                session = new SqlSessionTemplate(factory.getObject());
                SESSIONS.put(dataSource, session);
            }
            return session.getMapper(mapperType);
        } catch (Exception exception) {
            throw new IllegalStateException("无法创建测试 Mapper", exception);
        }
    }
}
