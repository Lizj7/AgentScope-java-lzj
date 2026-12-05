package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.ecif.eccu.microservice.param.MGCU0006.MGCU0006InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0007.MGCU0007InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0020.MGCU0020InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0021.MGCU0021InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0045.MGCU0045InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.CommonCustQuery;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.client.feign.common.fallback.CustFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSimpleDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

/**
 * @author yf014
 */
@FeignClient(contextId = "custFeignService", value = "micro-risk-auth-check", fallbackFactory = CustFeignServiceImpl.class)
public interface CustFeignService {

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
    @PostMapping("/dap/findCustInfoByCustDto")
    @ResponseBody
    ResultObject<HeagleOutput> findCustInfoByCustDto(@RequestBody CommonCustQuery commonCustQuery,
                                                     @RequestParam("custInterface") String custInterface);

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
    @GetMapping("/dap/findCustInfoByCustNo")
    @ResponseBody
    @Deprecated
    ResultObject<HeagleOutput> findCustInfoByCustNo(@RequestParam("custNo") String custNo,
                                                    @RequestParam("custInterface") String custInterface);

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
    @GetMapping("/dap/channel/findCustInfoByCustNo")
    @ResponseBody
    ResultObject<HeagleOutput> findCustInfoByCustNo(@RequestBody CustSimpleDTO custSimpleDto);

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
    @GetMapping("/dap/findCustInfoByCustNoAndType")
    @ResponseBody
    @Deprecated
    ResultObject<HeagleOutput> findCustInfoByCustNoAndType(@RequestParam("custNo") String custNo,
                                                           @RequestParam("custType") String custType,
                                                           @RequestParam("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 custType 作为查询对象入参接口适用
     * <p>
     * MGCU0016
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @GetMapping("/dap/channel/findCustInfoByCustNoAndType")
    @ResponseBody
    ResultObject<HeagleOutput> findCustInfoByCustNoAndCustType(@RequestBody CustSimpleDTO custSimpleDto);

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
    @GetMapping("/dap/findCustInfoByCustNoAndTransCd")
    @ResponseBody
    @Deprecated
    ResultObject<HeagleOutput> findCustInfoByCustNoAndTransCd(@RequestParam("custNo") String custNo,
                                                              @RequestParam("transCd") String transCd,
                                                              @RequestParam("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 transCd 作为查询对象入参接口适用
     * <p>
     * MGCU0038
     * MGCU0040
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @GetMapping("/dap/channel/findCustInfoByCustNoAndTransCd")
    @ResponseBody
    ResultObject<HeagleOutput> findCustInfoByCustNoAndTransCd(@RequestBody CustSimpleDTO custSimpleDto);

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
    @GetMapping("/dap/findCustInfoByCustNoAndRelaSubType")
    @ResponseBody
    @Deprecated
    ResultObject<HeagleOutput> findCustInfoByCustNoAndRelaSubType(@RequestParam("custNo") String custNo,
                                                                  @RequestParam("relaSubType") String relaSubType,
                                                                  @RequestParam("custInterface") String custInterface);

    /**
     * 客户信息查询，使用 custNo 和 relaSubType 作为查询对象入参接口适用
     * <p>
     * MGCU0055
     *
     * @param custSimpleDto 客户查询公共对象
     * @return 返回
     */
    @GetMapping("/dap/channel/findCustInfoByCustNoAndRelaSubType")
    @ResponseBody
    ResultObject<HeagleOutput> findCustInfoByCustNoAndRelaSubType(@RequestBody CustSimpleDTO custSimpleDto);

    /**
     * 查询客户标识信息
     * <p>
     * MGCU0006
     *
     * @param mgcu0006InputbodyBusi 查询客户标识信息请求体
     * @return 返回
     */
    @PostMapping("/dap/findCustFlagInfo")
    @ResponseBody
    ResultObject<HeagleOutput> findCustFlagInfo(@RequestBody MGCU0006InputbodyBusi mgcu0006InputbodyBusi);

    /**
     * 维护客户标识信息
     * <p>
     * MGCU0007
     *
     * @param mgcu0007InputbodyBusi 维护客户标识信息请求体
     * @return 返回
     */
    @PostMapping("/dap/cudCustFlagInfo")
    @ResponseBody
    ResultObject<HeagleOutput> cudCustFlagInfo(@RequestBody MGCU0007InputbodyBusi mgcu0007InputbodyBusi,
                                               @RequestParam("operNo") String operNo,
                                               @RequestParam("areaCode") String areaCode);

    /**
     * 客户黑名单校验
     * <p>
     * MGCU0020
     *
     * @param mgcu0020InputbodyBusi 客户黑名单校验请求体
     * @return 返回
     */
    @PostMapping("/dap/checkBlack")
    @ResponseBody
    ResultObject<HeagleOutput> checkBlack(@RequestBody MGCU0020InputbodyBusi mgcu0020InputbodyBusi);

    /**
     * 创建客户
     * <p>
     * MGCU0021
     *
     * @param mgcu0021InputbodyBusi 创建客户请求体
     * @return 返回
     */
    @PostMapping("/dap/createCustInfo")
    @ResponseBody
    ResultObject<HeagleOutput> createCustInfo(@RequestBody MGCU0021InputbodyBusi mgcu0021InputbodyBusi,
                                              @RequestParam("operNo") String operNo,
                                              @RequestParam("areaCode") String areaCode);

    /**
     * 更新对公授信表里的客户评级结果和违约概率
     * <p>
     * MGCU0045
     *
     * @param mgcu0045InputbodyBusi 更新对公授信表里的客户评级结果和违约概率请求体
     * @return 返回
     */
    @PostMapping("/dap/channel/updateConfer")
    @ResponseBody
    ResultObject<HeagleOutput> updateConfer(@RequestBody MGCU0045InputbodyBusi mgcu0045InputbodyBusi);

    /**
     * 根据客户号翻译客户名称
     *
     * @param custNo 客户号
     * @return 返回
     */
    @GetMapping("/dap/findCustNameByCustNo")
    @ResponseBody
    ResultObject<String> findCustNameByCustNo(@RequestParam("custNo") String custNo);

}
