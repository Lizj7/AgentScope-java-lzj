package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** BsgNewsPatrolCustomers 表的 Mapper；单条插入依赖 BaseMapper，大批量落库走 batchInsert 多 VALUES。 */
@Mapper
public interface BsgNewsPatrolCustomersMapper extends BaseMapper<BsgNewsPatrolCustomersEntity> {

    /**
     * 批量插入客户明细：单条 SQL 多 VALUES，id 自增由数据库生成。
     * <p>
     * 调用方需控制单次 list 规模（建议 ≤5000），避免超出 max_allowed_packet。
     */
    int batchInsert(@Param("list") List<BsgNewsPatrolCustomersEntity> list);

    /**
     * 按 uid 查询客户明细中冗余存储的智能体会话ID（bsg_news_patrol_customers.session_id）。
     * <p>
     * 同一 uid 整批共用同一 session_id，取任意一条即可；无数据或全部为 NULL 时返回 null。
     */
    String findSessionIdByUid(@Param("uid") String uid);

    /**
     * 按 uid 查询所属智能体任务会话标题（jng_agent_session.title）。
     * <p>
     * 关联路径：bsg_news_patrol_customers.uid → c.session_id = jng_agent_session.id → s.title。
     * ORDER BY c.created_time ASC, s.created_at ASC LIMIT 1，与 listPatrolCustomerUids 排序语义一致，
     * 命中最早落库客户行对应的最早创建会话 title。无数据时返回 null。
     */
    String findAgentSessionTitleByUid(@Param("uid") String uid);
}
