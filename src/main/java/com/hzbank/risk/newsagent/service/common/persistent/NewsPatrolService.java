package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerUidView;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;

import java.util.List;

/**
 * 舆情排查 - 分析报表与排查名单落标（新增）服务
 * <p>
 * 数据源：bsg_news_patrol_report / bsg_news_patrol_customers。
 *
 * @author cbow
 */
public interface NewsPatrolService {

    /**
     * 保存数据：落库一条分析报表，并随其携带的客户名单一并落排查名单表。
     * <p>
     * 事务内先插入报表取回自增主键 id，再以其为 report_id 逐条插入客户行；
     * uid（UUID）由服务端生成，整批共用。
     * <p>
     * 过滤规则：客户号在 bsg_news_cust_profile_snapshot 宽表中无对应快照时，
     * 该客户<b>不向 bsg_news_patrol_customers 落任何数据</b>（仅打 warn 日志便于审计），
     * 画像字段不再降级留 NULL；报表行不受影响正常落库。
     * customerCode 为空仍按原语义抛 PARAMS_VALIAD_ERROR 回滚整批。
     *
     * @param request 报表新增入参（含 customers 列表，可空）
     * @return 新插入报表及客户名单共用的记录唯一标识 uid（UUID）
     */
    String saveData(NewsPatrolReportCreateRequest request);

    /**
     * 按 uid 分页查询排查名单客户明细。
     * <p>
     * uid 取自 pageSearchDto.params["uid"]（必填）；支持按 conduction_type / guar_mode / used_amt 排序
     * （column 传 camelCase：conductionType/guarMode/usedAmt，兼容下划线写法）。
     * 未指定 column 或非法时走默认排序：conduction_type 升序、used_amt 降序、id 升序兜底。
     *
     * @param pageSearchDto 分页入参：current/size/column/order + params["uid"]
     * @return 分页结果，records 为实体列表（camelCase 输出，含 conductionType），无数据时 records 为空
     */
    PageDTO<BsgNewsPatrolCustomersEntity> pageCustomers(PageSearchDTO pageSearchDto);

    /**
     * 按 uid 查询舆情排查分析报表。
     *
     * @param uid 记录唯一标识
     * @return 匹配的报表列表，无数据时返回空列表
     */
    List<BsgNewsPatrolReportEntity> listReportsByUid(String uid);

    /**
     * 按会话ID查询该会话下所有成功智能体任务产出的排查名单（uid + title + fileType 一一对应，按 uid 去重）。
     * <p>
     * 返回条目中的 fileType 统一按默认值 xlsx 由 {@link NewsPatrolCustomerUidView} 填充，
     * 后续按业务扩展（csv/pdf 等）时再按任务维度解析。
     *
     * @param conversationId 会话ID（jng_chat_message.conversation_id）
     * @return uid-title-fileType 列表，每个 uid 仅出现一次，无数据时为空列表
     */
    List<NewsPatrolCustomerUidView> listPatrolCustomerUidsByConversation(String conversationId);

    /**
     * 按 uid 查询所属智能体任务会话标题（jng_agent_session.title），用于导出 Excel 文件名。
     * <p>
     * 关联路径：bsg_news_patrol_customers.uid → c.session_id = jng_agent_session.id → s.title。
     * 取最早落库客户行对应的最早创建会话 title；无数据时返回 null，调用方需自行降级。
     *
     * @param uid 记录唯一标识
     * @return 会话标题，无数据时返回 null
     */
    String findAgentSessionTitleByUid(String uid);

    /**
     * 按 uid 查询客户明细中冗余存储的智能体会话ID（bsg_news_patrol_customers.session_id），
     * 用于移动端 AIGC 上传的 senderJournalNo。
     * <p>
     * 同一 uid 整批共用同一 session_id，取任意一条即可；无数据或全部为 NULL 时返回 null，
     * 调用方需自行回退为随机 UUID。
     *
     * @param uid 记录唯一标识
     * @return 会话ID，无数据时返回 null
     */
    String findCustomerSessionIdByUid(String uid);
}
