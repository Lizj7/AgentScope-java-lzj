package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.ecm.client.bm.EcmBmClient;
import com.hzbank.ecm.client.bm.dto.BatchBeanDto;
import com.hzbank.ecm.client.bm.dto.BatchContentDto;
import com.hzbank.ecm.client.bm.dto.FileBeanDto;
import com.hzbank.ecm.client.bm.dto.SimpleBatch;
import com.hzbank.ecm.client.bm.entity.*;
import com.hzbank.ecm.client.core.entity.EcmFile;
import com.hzbank.ecm.client.core.exception.EcmClientException;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.enums.common.ContentIdEnum;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class EcmUtils {

    private static EcmBmClient ecmBmClient;

    private EcmUtils() {
    }

    public static void setEcmBmClient(EcmBmClient ecmBmClient) {
        EcmUtils.ecmBmClient = ecmBmClient;
    }

    private final static String SYSTEM = "内容管理系统";

    /**
     * 批次上传
     *
     * @param bmId        业务模型码（由内容管理系统提供）
     * @param contentId   内容码（由内容管理系统的模型内容提供，与本系统文件上传业务场景映射）
     * @param inputStream 文件流
     * @param fileName    文件名
     * @param fileType    文件类型
     * @return 批次号
     */
    public static String upload(String bmId, String contentId, InputStream inputStream, String fileName, String fileType) {
        getContentId(contentId);
        BatchContent batchContent = BatchContent.builder().contentId(contentId).build().add(
                FileBean.builder().ecmFile(EcmFile.FileBuilder.buildStreamFile(inputStream, fileName, fileType)).build()
        );
        BatchBean batchBean = new BatchBean();
        batchBean.setBmId(bmId);
        batchBean.add(batchContent);
        try {
            BizModelVersionBean bizModelVersionBean = ecmBmClient.uploadModel(batchBean);
            if (Objects.nonNull(bizModelVersionBean) && StrUtil.isNotBlank(bizModelVersionBean.getBatNo())) {
                log.error("内容管理系统批次上传成功，批次号:{}", bizModelVersionBean.getBatNo());
                return bizModelVersionBean.getBatNo();
            } else {
                log.error("内容管理系统批次上传成功，批次号不存在！");
                return null;
            }
        } catch (EcmClientException e) {
            log.error("内容管理系统批次上传失败！", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM, e.getCode(), e.getMessage());
        }
    }

    /**
     * 批次查询
     *
     * @param batNo 批次号
     * @return 返回
     */
    public static BatchBeanDto query(String batNo) {
        try {
            return ecmBmClient.query(batNo);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次查询失败！", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM, e.getCode(), e.getMessage());
        }
    }

    /**
     * 批次删除
     *
     * @param batNo 批次号
     */
    public static void delete(String batNo) {
        try {
            String delete = ecmBmClient.delete(batNo);
            log.error("内容管理系统批次删除成功，返回值:{}", delete);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次查询失败！", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM, e.getCode(), e.getMessage());
        }
    }

    /**
     * 文件下载除了可以调用客户端提供的接口之外还可以采用直接访问url的方式，批次查询会返回批次中每个文件对应的访问url，
     * 该种方式比较适合前端直接展示，若需要浏览器预览，只需在接口返回的url添加路径参数“?OPEN=true”即可
     *
     * @param batNo     批次号
     * @param contentId （由内容管理系统的模型内容提供，与本系统文件上传业务场景映射）
     * @return 返回
     */
    public static String directAccess(String batNo, String contentId) {
        FileBeanDto fileBeanDto = getFileBean(batNo, contentId);
        return Objects.isNull(fileBeanDto) ? null : fileBeanDto.getUrl();
    }

    /**
     * 单个文件下载
     *
     * @param batNo     批次号
     * @param contentId （由内容管理系统的模型内容提供，与本系统文件上传业务场景映射）
     * @return 返回
     */
    public static BmEcmObject download(String batNo, String contentId) {
        FileBeanDto fileBeanDto = getFileBean(batNo, contentId);
        if (Objects.isNull(fileBeanDto)) {
            return null;
        }
        BmDownloadBean bmDownloadBean = new BmDownloadBean();
        bmDownloadBean.setBatNo(batNo);
        bmDownloadBean.setFileNo(fileBeanDto.getFileNo());
        try {
            BmEcmObject bmEcmObject = ecmBmClient.download(bmDownloadBean);
            if (Objects.isNull(bmEcmObject) || Objects.isNull(bmEcmObject.getInputStream())) {
                log.error("内容管理系统单个文件下载内容为空！");
                return null;
            }
            return bmEcmObject;
        } catch (EcmClientException e) {
            log.error("内容管理系统单个文件下载失败！", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM, e.getCode(), e.getMessage());
        }
    }

    /**
     * 获取FileBeanDto
     *
     * @param batNo     批次号
     * @param contentId （由内容管理系统的模型内容提供，与本系统文件上传业务场景映射）
     * @return 返回
     */
    private static FileBeanDto getFileBean(String batNo, String contentId) {
        getContentId(contentId);
        BatchBeanDto batchBeanDto = query(batNo);
        if (Objects.isNull(batchBeanDto) || CollUtil.isEmpty(batchBeanDto.getContents())) {
            return null;
        }
        BatchContentDto batchContentDto = batchBeanDto.getContents().stream()
                .filter(dto -> StrUtil.equals(dto.getContentId(), contentId)).findFirst().orElse(null);
        if (Objects.isNull(batchContentDto) || CollUtil.isEmpty(batchContentDto.getFileBeans())) {
            return null;
        }
        return batchContentDto.getFileBeans().stream().findFirst().orElse(null);
    }

    /**
     * 批次高级查询
     *
     * @param bmId     模型码
     * @param indexMap 自定义索引属性
     * @return 返回
     */
    public static List<SimpleBatch> heightQuery(String bmId, Map<String, Object> indexMap) {
        HeightQueryBean heightQueryBean = new HeightQueryBean();
        //设置模型码
        heightQueryBean.setBmId(bmId);
        //设置自定义索引属性，一般为流水号、合同号
        heightQueryBean.addIndex(indexMap);
        try {
            return ecmBmClient.heightQuery(heightQueryBean);
        } catch (EcmClientException e) {
            log.error("内容管理系统批次高级查询失败！", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM, e.getCode(), e.getMessage());
        }
    }

    private static void getContentId(String contentId) {
        if (Objects.isNull(ContentIdEnum.getByContentId(contentId))) {
            throw new CustomException(SystemErrorCodeEnum.FILE_CONTENT_ID_ERROR);
        }
    }

}
