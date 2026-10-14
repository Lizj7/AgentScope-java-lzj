package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngSkillBuilderAssetEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngSkillBuilderAsset 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngSkillBuilderAssetMapper extends BaseMapper<JngSkillBuilderAssetEntity> {

    /** 执行 insertBinaryAsset，参数通过预编译绑定。 */
    int insertBinaryAsset(Map<String, ?> parameters);

    /** 执行 deleteAllAssets，参数通过预编译绑定。 */
    int deleteAllAssets(Map<String, ?> parameters);

    /** 执行 deleteAsset，参数通过预编译绑定。 */
    int deleteAsset(Map<String, ?> parameters);

    /** 执行 loadPublishAssets，参数通过预编译绑定。 */
    List<JngSkillBuilderAssetEntity> loadPublishAssets(Map<String, ?> parameters);

    /** 执行 loadContextAssets，参数通过预编译绑定。 */
    List<JngSkillBuilderAssetEntity> loadContextAssets(Map<String, ?> parameters);

    /** 执行 loadAssets，参数通过预编译绑定。 */
    List<JngSkillBuilderAssetEntity> loadAssets(Map<String, ?> parameters);
}
