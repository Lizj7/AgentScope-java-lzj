package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.*;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.ecif.eccu.microservice.param.MGCU0006.MGCU0006InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0007.MGCU0007InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0020.MGCU0020InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0021.MGCU0021InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0045.MGCU0045InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.CommonCustQuery;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSimpleDTO;

/**
 * @Author liumin
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface CustClient {

    /**
     * 客户信息查询，使用 CommonCustQuery 作为查询对象入参接口适用
     * <p>
     * MGCU0001
     * MGCU0002
     * MGCU0004
     * MGCU0006（推荐使用 CustFeignService.findCustFlagInfo(MGCU0006InputbodyBusi mgcu0006InputbodyBusi) 方法）
     * MGCU0008
     * MGCU0010
     * MGCU0011
     * MGCU0017
     * MGCU0018
     * MGCU0022
     * MGCU0034
     * MGCU0035
     * MGCU0041
     * MGCU0042
     * MGCU0043
     *
     * @param commonCustQuery 客户信息查询对象
     * @param custInterface   接口标识
     * @return 返回
     */
    @Post(url = "/dap/findCustInfoByCustDto", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustDto(@Body CommonCustQuery commonCustQuery,
                                                                     @Query("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 作为查询对象入参接口适用
     * <p>
     * MGCU0044
     * MGCU0047
     * MGCU0048
     * MGCU0051
     *
     * @param custNo        客户号
     * @param custInterface 接口标识
     * @return 返回
     */
    @Get(url = "/dap/findCustInfoByCustNo", dataType = "json")
    @Deprecated
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNo(@Query("custNo") String custNo,
                                                                    @Query("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 作为查询对象入参接口适用
     * <p>
     * MGCU0044
     * MGCU0047
     * MGCU0048
     * MGCU0051
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @Post(url = "/dap/channel/findCustInfoByCustNo", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNo(@Body CustSimpleDTO custSimpleDto);

    /**
     * 客户信息查询，使用 custNo 和 custType 作为查询对象入参接口适用
     * <p>
     * MGCU0016
     *
     * @param custNo        客户号
     * @param custType      客户类型
     * @param custInterface 接口标识
     * @return 返回
     */
    @Get(url = "/dap/findCustInfoByCustNoAndType", dataType = "json")
    @Deprecated
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndType(@Query("custNo") String custNo,
                                                                           @Query("custType") String custType,
                                                                           @Query("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 custType 作为查询对象入参接口适用
     * <p>
     * MGCU0016
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @Post(url = "/dap/channel/findCustInfoByCustNoAndType", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndCustType(@Body CustSimpleDTO custSimpleDto);

    /**
     * 客户信息查询，使用 custNo 和 transCd 作为查询对象入参接口适用
     * <p>
     * MGCU0038
     * MGCU0040
     *
     * @param custNo        客户号
     * @param transCd       交易编码
     * @param custInterface 接口标识
     * @return 返回
     */
    @Get(url = "/dap/findCustInfoByCustNoAndTransCd", dataType = "json")
    @Deprecated
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndTransCd(@Query("custNo") String custNo,
                                                                              @Query("transCd") String transCd,
                                                                              @Query("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 transCd 作为查询对象入参接口适用
     * <p>
     * MGCU0038
     * MGCU0040
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @Post(url = "/dap/channel/findCustInfoByCustNoAndTransCd", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndTransCd(@Body CustSimpleDTO custSimpleDto);

    /**
     * 客户信息查询，使用 custNo 和 relaSubType 作为查询对象入参接口适用
     * <p>
     * MGCU0055
     *
     * @param custNo        客户号
     * @param relaSubType   关联子类型
     * @param custInterface 接口标识
     * @return 返回
     */
    @Get(url = "/dap/findCustInfoByCustNoAndRelaSubType", dataType = "json")
    @Deprecated
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndRelaSubType(@Query("custNo") String custNo,
                                                                                  @Query("relaSubType") String relaSubType,
                                                                                  @Query("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 relaSubType 作为查询对象入参接口适用
     * <p>
     * MGCU0055
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @Post(url = "/dap/channel/findCustInfoByCustNoAndRelaSubType", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustInfoByCustNoAndRelaSubType(@Body CustSimpleDTO custSimpleDto);

    /**
     * 查询客户标识信息
     * <p>
     * MGCU0006
     *
     * @param mgcu0006InputbodyBusi 查询客户标识信息请求体
     * @return 返回
     */
    @Post(url = "/dap/findCustFlagInfo", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> findCustFlagInfo(@Body MGCU0006InputbodyBusi mgcu0006InputbodyBusi);

    /**
     * 维护客户标识信息
     * <p>
     * MGCU0007
     *
     * @param mgcu0007InputbodyBusi 维护客户标识信息请求体
     * @return 返回
     */
    @Post(url = "/dap/cudCustFlagInfo", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> cudCustFlagInfo(@Body MGCU0007InputbodyBusi mgcu0007InputbodyBusi,
                                                               @Query("operNo") String operNo,
                                                               @Query("areaCode") String areaCode);

    /**
     * 客户黑名单校验
     * <p>
     * MGCU0020
     *
     * @param mgcu0020InputbodyBusi 客户黑名单校验请求体
     * @return 返回
     */
    @Post(url = "/dap/checkBlack", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> checkBlack(@Body MGCU0020InputbodyBusi mgcu0020InputbodyBusi);

    /**
     * 创建客户
     * <p>
     * MGCU0021
     *
     * @param mgcu0021InputbodyBusi 创建客户请求体
     * @return 返回
     */
    @Post(url = "/dap/createCustInfo", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> createCustInfo(@Body MGCU0021InputbodyBusi mgcu0021InputbodyBusi,
                                                              @Query("operNo") String operNo,
                                                              @Query("areaCode") String areaCode);

    /**
     * 更新对公授信表里的客户评级结果和违约概率
     * <p>
     * MGCU0045
     *
     * @param mgcu0045InputbodyBusi 更新对公授信表里的客户评级结果和违约概率请求体
     * @return 返回
     */
    @Post(url = "/dap/channel/updateConfer", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> updateConfer(@Body MGCU0045InputbodyBusi mgcu0045InputbodyBusi);

    /**
     * 根据客户号翻译客户名称
     *
     * @param custNo 客户号
     * @return 返回
     */
    @Get(url = "/dap/findCustNameByCustNo", dataType = "json")
    ForestResponse<ResultObject<String>> findCustNameByCustNo(@Query("custNo") String custNo);

}
