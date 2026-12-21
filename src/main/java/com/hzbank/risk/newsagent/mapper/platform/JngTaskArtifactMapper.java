package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 任务归档索引，跨表校验所属任务及运行状态的查询维护在同名 XML。 */
@Mapper
public interface JngTaskArtifactMapper extends BaseMapper<JngTaskArtifactEntity> {

    /** 按创建时间列出对话可用的任务产物和主控文档。 */
    List<JngTaskArtifactEntity> listVisibleByConversation(@Param("conversationId") String conversationId);

    /** 按创建时间列出指定任务可用的产物。 */
    List<JngTaskArtifactEntity> listVisibleByTask(@Param("taskSessionId") String taskSessionId);

    /** 通过产物 ID 读取时同样校验可见性。 */
    JngTaskArtifactEntity findVisibleById(@Param("id") String id);
}
