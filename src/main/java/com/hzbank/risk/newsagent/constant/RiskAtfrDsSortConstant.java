package com.hzbank.risk.newsagent.constant;

/**
 * 预警字典常量
 * 数据在管理pmg_spma_risk_sort表
 *
 * @author yf014
 */
public class RiskAtfrDsSortConstant {
    /**
     * 关联关系
     */
    public static final String RISK_ATRF_DS_RELA_TYPE = "RISK_ATRF_DS_RELA_TYPE";
    /**
     * 关联关系反向描述（例：关联人是主体客户的XXXX），暂时保留该字典，未来考虑使用LLM遍历所有情况进行维护映射关系。
     */
    public static final String RISK_ATRF_DS_RELA_TYPE_REVERSE = "RISK_ATRF_DS_RELA_TYPE_REVERSE";
    /**
     * 全部管理岗（首页与我的消息权限控制）
     */
    public static final String ALL_MANAGE_POST = "ALL_MANAGE_POST";
    /**
     * 获取一级分行辖区机构，排除的机构（德清辖区，桐乡辖区，信用小微事业部下的一级分部）
     */
    public static final String WARN_TOP_NODE_EXPECT_NODE = "WARN_TOP_NODE_EXPECT_NODE";

    public static final String ANTI_FRAUD_GROUP_MODEL_CODE = "ANTI_FRAUD_GROUP_MODEL_CODE";


    /**
     * 模型版本相关字典
     */
    public static final String ATFR_MODEL_VERSION_SORT = "ATFR_MODEL_VERSION";
    public static final String ATFR_MODEL_VERSION_4_FACE_OUT = "FACE_TAG_OUT";
    public static final String ATFR_MODEL_VERSION_4_FACE_SELF = "FACE_TAG_SELF";
    public static final String ATFR_MODEL_VERSION_4_SIMBAG = "SIMBAG";
    public static final String ATFR_MODEL_VERSION_4_CARD = "ID_CARD";
    public static final String ATFR_MODEL_VERSION_4_INCOME= "INCOME";

    /**
     * 特征值相关字典
     */
    public static final String ATFR_DD_CNCT = "ATFR_DD_CNCT";

    /**
     * 加密模型下载相关字典
     */
    public static final String ATFR_ENC_MODEL = "ATFR_ENC_MODEL";
    public static final String ATFR_ENC_MODEL_DOWN = "ATFR_ENC_MODEL_DOWN";
    public static final String ATFR_ENC_MODEL_DOWN_URL = "URL";
    public static final String ATFR_ENC_MODEL_DOWN_APP_CODE = "APP_CODE";
    public static final String ATFR_ENC_MODEL_DOWN_TYPE = "TYPE";

    /**
     * 进件是否跑过模型标识更新相关字典
     */
    public static final String ATFR_DEAL_COMPUTE = "ATFR_DEAL_COMPUTE";
    public static final String ATFR_DEAL_COMPUTE_WAY = "ATFR_DEAL_COMPUTE_WAY";
    public static final String ATFR_DEAL_COMPUTE_SIZE = "ATFR_DEAL_COMPUTE_SIZE";

    /**
     * 主页查询数据源选择
     */
    public static final String ATFR_HOME_DATA_SOURCE = "ATFR_HOME_DATA_SOURCE";
    public static final String DATA_SOURCE = "DATA_SOURCE";

    /**
     * 详情查询模型结果数据源选择
     */
    public static final String ATFR_DETAIL_DATA_SOURCE = "ATFR_DETAIL_DATA_SOURCE";


}
