package com.hzbank.risk.newsagent.dto.tripartite.newspatrol;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 舆情排查名单 - 客户明细新增入参（精简版）
 * <p>
 * 调用方提供客户号及可选的传导信息；其余画像字段由服务端从
 * bsg_news_cust_profile_snapshot 宽表按 customerCode 补齐，
 * warningDate / sourceBatchNo / uid / sessionId 冗余自所属报表。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "NewsPatrolCustomerItem", description = "舆情排查名单-客户明细新增入参(精简)")
public class NewsPatrolCustomerItem {

    /**
     * 客户编号，对应 snapshot.cust_no（NOT NULL）
     */
    @Schema(description = "客户编号，对应 snapshot.cust_no", requiredMode = Schema.RequiredMode.REQUIRED)
    private String customerCode;

    /**
     * 传导类型
     */
    @Schema(description = "传导类型")
    private String conductionType;

    /** 关联关系，超出 255 个字符时截断。 */
    @Schema(description = "客户与涉险主体的关联关系")
    private String relationDesc;

    /** 传导路径，超出 1000 个字符时截断。 */
    @Schema(description = "该客户对应的完整风险传导链")
    private String conductionPath;

    /** 兼容仅提供客户号和传导类型的调用。 */
    public NewsPatrolCustomerItem(String customerCode, String conductionType) {
        this(customerCode, conductionType, null, null);
    }
}
