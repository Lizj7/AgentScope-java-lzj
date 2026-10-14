package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgSkillAssetEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgSkillAsset 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgSkillAssetMapper extends BaseMapper<PmgSkillAssetEntity> {

    /** 执行 loadPinnedAssets，参数通过预编译绑定。 */
    List<PmgSkillAssetEntity> loadPinnedAssets(Map<String, ?> parameters);

    /** 执行 loadVersionAssets，参数通过预编译绑定。 */
    List<PmgSkillAssetEntity> loadVersionAssets(Map<String, ?> parameters);

    /** 执行 loadLatestAssets，参数通过预编译绑定。 */
    List<PmgSkillAssetEntity> loadLatestAssets(Map<String, ?> parameters);

    /** 执行 insertAsset，参数通过预编译绑定。 */
    int insertAsset(Map<String, ?> parameters);

    /** 执行 loadAssets，参数通过预编译绑定。 */
    List<PmgSkillAssetEntity> loadAssets(Map<String, ?> parameters);
}
