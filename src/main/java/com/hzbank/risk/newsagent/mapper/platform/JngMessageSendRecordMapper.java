package com.hzbank.risk.newsagent.mapper.platform;

import com.hzbank.risk.newsagent.entity.platform.JngMessageSendRecordEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * JngMessageSendRecord 表的 Mapper。
 * <p>
 * SQL 统一维护在同名 XML 中，不使用 BaseMapper 内置方法。
 */
@Mapper
public interface JngMessageSendRecordMapper {

    /** 执行 insertRecord，实体属性通过 MyBatis 命名参数绑定（#{conversationId} 等）。 */
    int insertRecord(JngMessageSendRecordEntity entity);
}
