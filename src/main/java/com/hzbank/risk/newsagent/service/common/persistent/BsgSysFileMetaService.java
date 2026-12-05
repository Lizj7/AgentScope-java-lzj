package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.BsgSysFileMetaDTO;
import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface BsgSysFileMetaService {

    /**
     * 处理文件上传： 存储文件 保存文件元数据信息
     *
     * @param multipartFile    文件数据
     * @param uploadHandlerDto 文件参数对象
     * @return 返回
     */
    BsgSysFileMetaDTO addUploadFile(MultipartFile multipartFile, UploadHandlerDTO uploadHandlerDto);

    /**
     * 处理文件上传： 存储文件 保存文件元数据信息
     *
     * @param multipartFiles   文件数据list集合
     * @param uploadHandlerDto 文件参数对象
     * @return 返回
     */
    List<BsgSysFileMetaDTO> addUploadFile(List<MultipartFile> multipartFiles, UploadHandlerDTO uploadHandlerDto);

    /**
     * 新增文件
     *
     * @param bsgSysFileMetaDto 文件对象
     */
    void insert(BsgSysFileMetaDTO bsgSysFileMetaDto);

    /**
     * 查询上传文件信息
     *
     * @param fileSerialNo 文件编号
     * @return 返回
     */
    BsgSysFileMetaDTO selectById(Long fileSerialNo);

    /**
     * 查询上传文件信息
     *
     * @param fileSerialNos 文件编号list集合
     * @return 返回
     */
    List<BsgSysFileMetaDTO> selectBatchIds(List<Long> fileSerialNos);

    /**
     * 软删除上传文件信息
     *
     * @param fileSerialNo 文件编号
     */
    void softDeleteById(Long fileSerialNo);

    /**
     * 批量软删除文件信息
     *
     * @param fileSerialNos 文件编号list集合
     */
    void softDeleteBatchIds(List<Long> fileSerialNos);

    /**
     * 删除上传文件信息
     *
     * @param fileSerialNo 文件编号
     */
    void deleteById(Long fileSerialNo);

    /**
     * 批量删除文件信息
     *
     * @param fileSerialNos 文件编号list集合
     */
    void deleteBatchIds(List<Long> fileSerialNos);

    /**
     * 查询上传文件信息
     *
     * @param batNo 批次号
     * @return 返回
     */
    List<BsgSysFileMetaDTO> selectByBatNo(String batNo);

}
