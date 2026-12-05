package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.StringPool;
import com.hzbank.ecm.client.bm.EcmBmClient;
import com.hzbank.ecm.client.bm.dto.BatchBeanDto;
import com.hzbank.ecm.client.bm.dto.BatchContentDto;
import com.hzbank.ecm.client.bm.dto.FileBeanDto;
import com.hzbank.ecm.client.bm.entity.BmDownloadBean;
import com.hzbank.ecm.client.bm.entity.BmEcmObject;
import com.hzbank.ecm.client.core.exception.EcmClientException;
import com.hzbank.micro.risk.auth.dto.SelectDTO;
import com.hzbank.risk.newsagent.client.dto.EncryptedModelDtlResponse;
import com.hzbank.risk.newsagent.constant.RiskAtfrDsSortConstant;
import com.hzbank.risk.newsagent.service.common.BsgRiskWarnCommonService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@SuppressWarnings("unused")
public class EcmForAntiFraudUtils {

    @Autowired
    private EcmBmClient ecmClient;

    @Autowired
    private BsgRiskWarnCommonService commonServiceInject;

    private static EcmBmClient ecmBmClient;

    private static BsgRiskWarnCommonService commonService;

    @PostConstruct
    public void init() {
        ecmBmClient = this.ecmClient;
        commonService = this.commonServiceInject;
    }


    /**
     * 批次查询
     *
     * @param batNo 批次号
     * @return 返回
     */
    public static BatchBeanDto query(String batNo) {
        BatchBeanDto batchBeanDto;
        try {
            batchBeanDto = ecmBmClient.query(batNo);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次查询失败！", e);
            return null;
        }
        return batchBeanDto;
    }

    /**
     * queryOpi批次查询
     *
     * @param batNo 批次号
     * @return 返回
     */
    public static BatchBeanDto queryOpi(String batNo) {
        BatchBeanDto batchBeanDto;
        try {
            batchBeanDto = ecmBmClient.query(batNo);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次查询失败！", e);
            return null;
        }
        return batchBeanDto;
    }

    /**
     * 单个文件下载
     *
     * @param batNo    批次号
     * @return 返回
     */
    public static BmEcmObject download(String batNo) {
        BatchBeanDto dto = query(batNo);
        if (Objects.isNull(dto)) {
            return null;
        }
        BmDownloadBean bmDownloadBean = new BmDownloadBean();
        bmDownloadBean.setBatNo(batNo);
        bmDownloadBean.setFileNo(dto.getContents().get(0).getFileBeans().get(0).getFileNo());
        BmEcmObject bmEcmObject;
        try {
            bmEcmObject = ecmBmClient.download(bmDownloadBean);
            if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                log.error("未从内容管理系统获取到文件数据！");
                return null;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return null;
        }
        return bmEcmObject;
    }

    public static BmEcmObject download(String modelCode, String batchCode, String fileNo) {

        BmDownloadBean bmDownloadBean = new BmDownloadBean();
        bmDownloadBean.setBmId(modelCode);
        bmDownloadBean.setBatNo(batchCode);
        bmDownloadBean.setFileNo(fileNo);
        BmEcmObject bmEcmObject;
        try {
            bmEcmObject = ecmBmClient.download(bmDownloadBean);
            if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                log.error("未从内容管理系统获取到文件数据！");
                return null;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return null;
        }
        return bmEcmObject;
    }

    public static BmEcmObject downloadOpi(String modelCode, String batchCode, String fileNo) {

        BmDownloadBean bmDownloadBean = new BmDownloadBean();
        bmDownloadBean.setBmId(modelCode);
        bmDownloadBean.setBatNo(batchCode);
        bmDownloadBean.setFileNo(fileNo);
        BmEcmObject bmEcmObject;
        try {
            bmEcmObject = ecmBmClient.download(bmDownloadBean);
            if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                log.error("未从内容管理系统获取到文件数据！");
                return null;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return null;
        }
        return bmEcmObject;
    }

    /**
     * 多个文件下载
     *
     * @param batNo    批次号
     * @return 返回
     */
    public static List<BmEcmObject> mutilDownload(String batNo) {
        List<BmEcmObject> bmEcmObjectList = new ArrayList<>();
        BatchBeanDto dto = query(batNo);
        if (Objects.isNull(dto)) {
            return bmEcmObjectList;
        }
        try {
            for (BatchContentDto content: dto.getContents()) {
                for (FileBeanDto fileBean : content.getFileBeans()) {
                    BmDownloadBean bmDownloadBean = new BmDownloadBean();
                    bmDownloadBean.setBatNo(batNo);
                    bmDownloadBean.setFileNo(fileBean.getFileNo());
                    BmEcmObject bmEcmObject = ecmBmClient.download(bmDownloadBean);
                    if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                        log.error("未从内容管理系统获取到文件数据！{}", fileBean.getFileNo());
                        continue;
                    }
                    bmEcmObjectList.add(bmEcmObject);
                    if (bmEcmObjectList.size() > 10) {
                        return bmEcmObjectList;
                    }
                }
            }
            if (CollUtil.isEmpty(bmEcmObjectList)) {
                log.error("未从内容管理系统获取到任何文件数据！{}", batNo);
                return bmEcmObjectList;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return bmEcmObjectList;
        }
        return bmEcmObjectList;
    }

    /**
     * 公共集群单文件下载
     *
     * @param modelCode 批次号
     * @param batchCode 批次号
     * @param fileNo 批次号
     * @return 返回
     */
    public static BmEcmObject publicDownload(String modelCode, String batchCode, String fileNo) {

        BmDownloadBean bmDownloadBean = new BmDownloadBean();
        bmDownloadBean.setBmId(modelCode);
        bmDownloadBean.setBatNo(batchCode);
        bmDownloadBean.setFileNo(fileNo);
        BmEcmObject bmEcmObject;
        try {
            bmEcmObject = ecmBmClient.download(bmDownloadBean);
            if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                log.error("未从内容管理系统获取到文件数据！");
                return null;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return null;
        }
        return bmEcmObject;
    }

    /**
     * 公共集群批次查询
     *
     * @param batNo 批次号
     * @return 返回
     */
    public static BatchBeanDto publicQuery(String batNo) {
        BatchBeanDto batchBeanDto;
        try {
            batchBeanDto = ecmBmClient.query(batNo);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次查询失败！", e);
            return null;
        }
        return batchBeanDto;
    }


    /**
     * 公共集群多个文件下载
     *
     * @param batNo    批次号
     * @return 返回
     */
    public static List<BmEcmObject> publicMutilDownload(String batNo) {
        List<BmEcmObject> bmEcmObjectList = new ArrayList<>();
        BatchBeanDto dto = publicQuery(batNo);
        if (Objects.isNull(dto)) {
            return bmEcmObjectList;
        }
        try {
            for (BatchContentDto content: dto.getContents()) {
                for (FileBeanDto fileBean : content.getFileBeans()) {
                    BmDownloadBean bmDownloadBean = new BmDownloadBean();
                    bmDownloadBean.setBatNo(batNo);
                    bmDownloadBean.setFileNo(fileBean.getFileNo());
                    BmEcmObject bmEcmObject = ecmBmClient.download(bmDownloadBean);
                    if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                        log.error("未从内容管理系统获取到文件数据！{}", fileBean.getFileNo());
                        continue;
                    }
                    bmEcmObjectList.add(bmEcmObject);
                    if (bmEcmObjectList.size() > 10) {
                        return bmEcmObjectList;
                    }
                }
            }
            if (CollUtil.isEmpty(bmEcmObjectList)) {
                log.error("未从内容管理系统获取到任何文件数据！{}", batNo);
                return bmEcmObjectList;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            return bmEcmObjectList;
        }
        return bmEcmObjectList;
    }

    /**
     * 公共集群+专用影像集群（批次查询）
     *
     * @param batNo 批次号
     * @return 返回
     */
    public static List<FileBeanDto> unionQuery(String batNo, String modelCode) {
        log.info("[unionQuery]接口入参:{},{}", batNo, modelCode);
        List<FileBeanDto> fileBeans = new ArrayList<>();
        // 判断是否为加密模型
        boolean isEncryptedFile = false;
        List<SelectDTO> dictList = commonService.getRiskSort(RiskAtfrDsSortConstant.ATFR_ENC_MODEL);
        if (CollUtil.isNotEmpty(dictList)) {
            isEncryptedFile = dictList.stream().map(SelectDTO::getSortNo).filter(Objects::nonNull).anyMatch(modelCode::equals);
        }

        if (isEncryptedFile) {
            // 加密模型获取
            log.info("[unionQuery]模型[{}]属于加密模型", modelCode);
            EncryptedModelDtlResponse encryptedModelFile = commonService.getEncryptedModelFile(batNo);
            if (encryptedModelFile != null) {
                FileBeanDto fileBeanDto = new FileBeanDto();
                fileBeanDto.setFileNo(encryptedModelFile.getFileNo());
                fileBeanDto.setContentId(encryptedModelFile.getContentId());
                fileBeans.add(fileBeanDto);
            }
        } else {
            log.info("[unionQuery]模型[{}]属于非加密模型", modelCode);
            BatchBeanDto batchBeanDto = null;
            String publicModelCodeStr = commonService.getRiskSortName(RiskAtfrDsSortConstant.ANTI_FRAUD_GROUP_MODEL_CODE, "public");
            List<String> publicModelCodeList = StrUtil.split(publicModelCodeStr, StringPool.COMMA);
            String specialModelCodeStr = commonService.getRiskSortName(RiskAtfrDsSortConstant.ANTI_FRAUD_GROUP_MODEL_CODE, "special");
            List<String> specialModelCodeList = StrUtil.split(specialModelCodeStr, StringPool.COMMA);

            if (publicModelCodeList.contains(modelCode)) {
                // 公共集群批次查询
                try {
                    batchBeanDto = ecmBmClient.query(batNo, modelCode);
                } catch (EcmClientException e) {
                    log.warn("内容管理系统公共集群批次查询失败！", e);
                }
            } else if (specialModelCodeList.contains(modelCode)) {
                // 专用影像集群批次查询
                try {
                    batchBeanDto = ecmBmClient.query(batNo, modelCode);
                } catch (EcmClientException e) {
                    log.warn("内容管理系统专用影像集群批次查询失败！", e);
                }
            } else {
                // 公共集群批次查询
                try {
                    batchBeanDto = ecmBmClient.query(batNo, modelCode);
                } catch (EcmClientException e) {
                    log.warn("内容管理系统公共集群批次查询失败！", e);
                }
                if (batchBeanDto == null) {
                    // 专用影像集群批次查询
                    try {
                        batchBeanDto = ecmBmClient.query(batNo, modelCode);
                    } catch (EcmClientException e) {
                        log.warn("内容管理系统专用影像集群批次查询失败！", e);
                    }
                }
            }

            if (batchBeanDto == null) {
                return fileBeans;
            }
            List<BatchContentDto> contents = batchBeanDto.getContents();
            for (BatchContentDto content : contents) {
                fileBeans.addAll(content.getFileBeans());
            }
        }

        return fileBeans;
    }

    /**
     * 公共集群+专用影像集群（文件查询）
     *
     * @param fileNo 批次号
     * @return 返回
     */
    public static FileBeanDto unionQueryfile(String modelCode, String batNo, String fileNo) {
        BatchBeanDto batchBeanDto = null;
        // 模型码查询
        String publicModelCodeStr = commonService.getRiskSortName(RiskAtfrDsSortConstant.ANTI_FRAUD_GROUP_MODEL_CODE, "public");
        List<String> publicModelCodeList = StrUtil.split(StringPool.COMMA, publicModelCodeStr);
        String specialModelCodeStr = commonService.getRiskSortName(RiskAtfrDsSortConstant.ANTI_FRAUD_GROUP_MODEL_CODE, "special");
        List<String> specialModelCodeList = StrUtil.split(StringPool.COMMA, specialModelCodeStr);

        if (publicModelCodeList.contains(modelCode)) {
            // 公共集群批次查询
            try {
                batchBeanDto = ecmBmClient.query(batNo, modelCode);
            } catch (EcmClientException e) {
                log.warn("内容管理系统公共集群批次查询失败！", e);
            }
        } else if (specialModelCodeList.contains(modelCode)) {
            // 专用影像集群批次查询
            try {
                batchBeanDto = ecmBmClient.query(batNo, modelCode);
            } catch (EcmClientException e) {
                log.warn("内容管理系统专用影像集群批次查询失败！", e);
            }
        } else {
            // 公共集群批次查询
            try {
                batchBeanDto = ecmBmClient.query(batNo, modelCode);
            } catch (EcmClientException e) {
                log.warn("内容管理系统公共集群批次查询失败！", e);
            }
            if (batchBeanDto == null) {
                // 专用影像集群批次查询
                try {
                    batchBeanDto = ecmBmClient.query(batNo, modelCode);
                } catch (EcmClientException e) {
                    log.warn("内容管理系统专用影像集群批次查询失败！", e);
                }
            }
        }
        if (batchBeanDto == null) {
            return null;
        }
        List<BatchContentDto> contents = batchBeanDto.getContents();
        for (BatchContentDto content : contents) {
            for (FileBeanDto file : content.getFileBeans()) {
                if (StrUtil.equals(fileNo, file.getFileNo())) {
                    return file;
                }
            }
        }
        return null;
    }

}
