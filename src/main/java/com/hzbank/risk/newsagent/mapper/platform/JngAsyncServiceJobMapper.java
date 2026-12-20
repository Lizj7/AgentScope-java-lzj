package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 使用数据库时钟和每次认领的唯一令牌隔离旧执行器。 */
@Mapper
public interface JngAsyncServiceJobMapper extends BaseMapper<JngAsyncServiceJobEntity> {
    /** 在限制行数前排除已无挂起会话的排队作业。 */
    String findNextClaimableId();

    /** 认领仍挂起的作业。 */
    int claim(@Param("id") String id, @Param("owner") String owner, @Param("seconds") int seconds);

    /** 仅续约当前未过期的执行。 */
    int renew(@Param("id") String id, @Param("owner") String owner, @Param("seconds") int seconds);

    /** 跨副本实时查询本次执行是否仍有效。 */
    boolean active(@Param("id") String id, @Param("owner") String owner);

    /** 在持有会话锁后做当前读，并锁住作业直至结果事务提交。 */
    String lockOwned(@Param("id") String id, @Param("owner") String owner, @Param("expired") boolean expired);

    /** 限量扫描到期候选，更新前再次校验租约。 */
    List<JngAsyncServiceJobEntity> expired();

    /** 查找失败作业或其最近恢复轮失败的已完成作业。 */
    JngAsyncServiceJobEntity retryable(@Param("sessionId") String sessionId);
}
