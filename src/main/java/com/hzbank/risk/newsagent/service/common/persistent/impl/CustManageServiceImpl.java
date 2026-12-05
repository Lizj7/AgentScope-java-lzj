package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.CustManageFeignService;
import com.hzbank.risk.newsagent.enums.cust.CustTypeEnum;
import com.hzbank.risk.newsagent.enums.cust.UpdateTypeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.CustManageService;
import com.hzbank.risk.newsagent.service.common.persistent.CustService;
import com.hzbank.risk.newsagent.service.common.persistent.NodeService;
import com.hzbank.risk.newsagent.service.common.persistent.OperService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Service("custManageService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustManageServiceImpl implements CustManageService {

    private final OperService operService;

    private final NodeService nodeService;

    private final CustService custService;

    private final CustManageFeignService custManageFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    private List<CustomerQueryDetail> getCustomerQueryDetails(List<String> custNos) {
        return custNos.stream().distinct().map(custNo -> {
            CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
            customerQueryDetail.setCustomerNo(custNo);
            customerQueryDetail.setCustomerType(custService.findCoarseGrainedCustType(custNo));
            return customerQueryDetail;
        }).collect(Collectors.toList());
    }

    private List<CustomerQueryDetail> getCustomerQueryDetails(List<String> custNos, String coarseGrainedCustType) {
        return custNos.stream().distinct().map(custNo -> {
            CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
            customerQueryDetail.setCustomerNo(custNo);
            customerQueryDetail.setCustomerType(coarseGrainedCustType);
            return customerQueryDetail;
        }).collect(Collectors.toList());
    }

    private CustRelaDetail getCustRelaDetail(CustRelaQueryOutputDetailDTO custRelaQueryOutputDetailDto) {
        if (Objects.isNull(custRelaQueryOutputDetailDto)) {
            return null;
        }
        List<CustRelaDetail> custRelaDetailList = custRelaQueryOutputDetailDto.getCustRelaList();
        if (CollUtil.isEmpty(custRelaDetailList) || custRelaDetailList.size() != 1) {
            return null;
        }
        return dealNode(custRelaDetailList.get(0));
    }

    private List<CustRelaDetail> getCustRelaDetails(CustRelaQueryOutputDetailDTO custRelaQueryOutputDetailDto) {
        if (Objects.isNull(custRelaQueryOutputDetailDto)) {
            return CollUtil.newArrayList();
        }
        List<CustRelaDetail> custRelaDetailList = custRelaQueryOutputDetailDto.getCustRelaList();
        if (CollUtil.isEmpty(custRelaDetailList)) {
            return CollUtil.newArrayList();
        }
        return CollUtil.isEmpty(custRelaDetailList) ? CollUtil.newArrayList() : custRelaDetailList.stream()
                .map(this::dealNode).collect(Collectors.toList());
    }

    private CustRelaDetail dealNode(CustRelaDetail custRelaDetail) {
        try {
            OperBaseInfoDTO operBaseInfoDto = operService.findOperByOperNo(custRelaDetail.getOperNo());
            if (Objects.nonNull(operBaseInfoDto) && StrUtil.isNotBlank(operBaseInfoDto.getNodeNo())) {
                String nodeNo = operBaseInfoDto.getNodeNo();
                custRelaDetail.setNodeNo(nodeNo);
                custRelaDetail.setNodeName(nodeService.findNodeNameByNodeNo(nodeNo));
                NodeBaseInfoDTO nodeBaseInfoDto = nodeService.findFatherNode(nodeNo);
                if (Objects.nonNull(nodeBaseInfoDto)) {
                    String nodeNo2 = nodeBaseInfoDto.getNodeCode();
                    custRelaDetail.setNodeNo2(nodeNo2);
                    custRelaDetail.setNodeName2(nodeBaseInfoDto.getNodeNameX());
                    nodeBaseInfoDto = nodeService.findFatherNode(nodeNo2);
                    if (Objects.nonNull(nodeBaseInfoDto)) {
                        String nodeNo3 = nodeBaseInfoDto.getNodeCode();
                        custRelaDetail.setNodeNo3(nodeNo3);
                        custRelaDetail.setNodeName3(nodeBaseInfoDto.getNodeNameX());
                        nodeBaseInfoDto = nodeService.findFatherNode(nodeNo3);
                        if (Objects.nonNull(nodeBaseInfoDto)) {
                            custRelaDetail.setNodeNo4(nodeBaseInfoDto.getNodeCode());
                            custRelaDetail.setNodeName4(nodeBaseInfoDto.getNodeNameX());
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return custRelaDetail;
    }

    @Override
    public CustRelaDetail custRelaQuery(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(custService.findCoarseGrainedCustType(custNo));
        return custRelaQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custRelaQueryByCustType(String custNo, String custType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(custType)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(CustTypeEnum.getByCustType(custType).getCoarseGrainedCustType());
        return custRelaQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custRelaQueryByCoarseGrained(String custNo, String coarseGrainedCustType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(coarseGrainedCustType)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(coarseGrainedCustType);
        return custRelaQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custRelaQueryByObject(CustomerQueryDetail customerQueryDetail) {
        if (Objects.isNull(customerQueryDetail)) {
            return null;
        }
        return getCustRelaDetail(getCustRelaQueryOutputDetail(CollUtil.newArrayList(customerQueryDetail)));
    }

    @Override
    public List<CustRelaDetail> custRelaQuery(List<String> custNos) {
        if (CollUtil.isEmpty(custNos)) {
            return CollUtil.newArrayList();
        }
        return custRelaQueryByObject(getCustomerQueryDetails(custNos));
    }

    @Override
    public List<CustRelaDetail> custRelaQueryByCustType(List<String> custNos, String custType) {
        if (StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        return custRelaQueryByCoarseGrained(custNos, CustTypeEnum.getByCustType(custType).getCoarseGrainedCustType());
    }

    @Override
    public List<CustRelaDetail> custRelaQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType) {
        if (CollUtil.isEmpty(custNos) || StrUtil.isBlank(coarseGrainedCustType)) {
            return CollUtil.newArrayList();
        }
        return custRelaQueryByObject(getCustomerQueryDetails(custNos, coarseGrainedCustType));
    }

    @Override
    public List<CustRelaDetail> custRelaQueryByObject(List<CustomerQueryDetail> customerQueryDetailList) {
        if (CollUtil.isEmpty(customerQueryDetailList)) {
            return CollUtil.newArrayList();
        }
        return getCustRelaDetails(getCustRelaQueryOutputDetail(customerQueryDetailList));
    }

    private CustRelaQueryOutputDetailDTO getCustRelaQueryOutputDetail(List<CustomerQueryDetail> customerQueryDetailList) {
        if (CollUtil.isEmpty(customerQueryDetailList)) {
            return null;
        }
        return getResult(custManageFeignService.custRelaQuery(customerQueryDetailList));
    }

    @Override
    public CustRelaDetail custSaleQuery(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(custService.findCoarseGrainedCustType(custNo));
        return custSaleQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custSaleQueryByCustType(String custNo, String custType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(custType)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(CustTypeEnum.getByCustType(custType).getCoarseGrainedCustType());
        return custSaleQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custSaleQueryByCoarseGrained(String custNo, String coarseGrainedCustType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(coarseGrainedCustType)) {
            return null;
        }
        CustomerQueryDetail customerQueryDetail = new CustomerQueryDetail();
        customerQueryDetail.setCustomerNo(custNo);
        customerQueryDetail.setCustomerType(coarseGrainedCustType);
        return custSaleQueryByObject(customerQueryDetail);
    }

    @Override
    public CustRelaDetail custSaleQueryByObject(CustomerQueryDetail customerQueryDetail) {
        if (Objects.isNull(customerQueryDetail)) {
            return null;
        }
        return getCustRelaDetail(getCustSaleQueryOutputDetail(CollUtil.newArrayList(customerQueryDetail)));
    }

    @Override
    public List<CustRelaDetail> custSaleQuery(List<String> custNos) {
        if (CollUtil.isEmpty(custNos)) {
            return CollUtil.newArrayList();
        }
        return custSaleQueryByObject(getCustomerQueryDetails(custNos));
    }

    @Override
    public List<CustRelaDetail> custSaleQueryByCustType(List<String> custNos, String custType) {
        if (StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        return custSaleQueryByCoarseGrained(custNos, CustTypeEnum.getByCustType(custType).getCoarseGrainedCustType());
    }

    @Override
    public List<CustRelaDetail> custSaleQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType) {
        if (CollUtil.isEmpty(custNos) || StrUtil.isBlank(coarseGrainedCustType)) {
            return CollUtil.newArrayList();
        }
        return custSaleQueryByObject(getCustomerQueryDetails(custNos, coarseGrainedCustType));
    }

    @Override
    public List<CustRelaDetail> custSaleQueryByObject(List<CustomerQueryDetail> customerQueryDetailList) {
        if (CollUtil.isEmpty(customerQueryDetailList)) {
            return CollUtil.newArrayList();
        }
        return getCustRelaDetails(getCustSaleQueryOutputDetail(customerQueryDetailList));
    }

    private CustRelaQueryOutputDetailDTO getCustSaleQueryOutputDetail(List<CustomerQueryDetail> customerQueryDetailList) {
        if (CollUtil.isEmpty(customerQueryDetailList)) {
            return null;
        }
        return getResult(custManageFeignService.custSaleQuery(customerQueryDetailList));
    }

    @Override
    public boolean custSaleAjust(UpdateDto updateDto, UpdateTypeEnum updateTypeEnum) {
        Boolean flag = getResult(
                custManageFeignService.custSaleAjust(
                        CollUtil.newArrayList(updateDto), updateTypeEnum.getUpdateType()
                )
        );
        if (Objects.isNull(flag)) {
            return false;
        } else {
            return flag;
        }
    }

    @Override
    public boolean custSaleAjust(List<UpdateDto> updateDtoList, UpdateTypeEnum updateTypeEnum) {
        Boolean flag = getResult(
                custManageFeignService.custSaleAjust(updateDtoList, updateTypeEnum.getUpdateType())
        );
        if (Objects.isNull(flag)) {
            return false;
        } else {
            return flag;
        }
    }

}
