package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.constant.FileConstant;
import com.hzbank.risk.newsagent.dto.common.BsgSysFileMetaDTO;
import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.entity.common.BsgSysFileMeta;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.common.BsgSysFileMetaMapper;
import com.hzbank.risk.newsagent.service.common.persistent.BsgSysFileMetaService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.EcmUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.joda.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "bsgSysFileMetaService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class BsgSysFileMetaServiceImpl implements BsgSysFileMetaService {

    private final OperBaseInfo operBaseInfo;

    private final BsgSysFileMetaMapper bsgSysFileMetaMapper;

    @Value("${ecm.bmId}")
    private String bmId;

    @Override
    @Transactional(rollbackFor = CustomException.class)
    public BsgSysFileMetaDTO addUploadFile(MultipartFile multipartFile, UploadHandlerDTO uploadHandlerDto) {
        if (Objects.isNull(uploadHandlerDto.getContentIdEnum())) {
            throw new CustomException(SystemErrorCodeEnum.FILE_CONTENT_ID_ERROR);
        }
        if (Objects.isNull(multipartFile)) {
            return null;
        }
        // 文件类型
        String fileType = null;
        // 文件原名
        String originalFileName = multipartFile.getOriginalFilename();
        int index = Objects.requireNonNull(originalFileName).lastIndexOf(CommonConstant.POINT);
        if (index != -1) {
            fileType = originalFileName.substring(index + 1).toLowerCase();
            originalFileName = originalFileName.substring(0, index);
        }
        // 上传文件到内容管理系统，获取 batNo
        String batNo;
        try {
            batNo = EcmUtils.upload(bmId, uploadHandlerDto.getContentIdEnum().getContentId(),
                    multipartFile.getInputStream(), originalFileName, fileType);
            if (StrUtil.isBlank(batNo)) {
                return null;
            }
        } catch (IOException e) {
            log.error("上传文件失败！", e);
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
        BsgSysFileMetaDTO bsgSysFileMetaDto = BsgSysFileMetaDTO.builder().fileName(UUID.randomUUID().toString())
                .fileType(fileType).originalFileName(originalFileName).fileSize(multipartFile.getSize())
                .batNo(batNo).contentId(uploadHandlerDto.getContentIdEnum().getContentId()).build();
        // 保存上传文件信息
        insert(bsgSysFileMetaDto);
        return bsgSysFileMetaDto;
    }

    @Override
    @Transactional(rollbackFor = CustomException.class)
    public List<BsgSysFileMetaDTO> addUploadFile(List<MultipartFile> multipartFiles, UploadHandlerDTO uploadHandlerDto) {
        List<BsgSysFileMetaDTO> bsgSysFileMetaDtos = CollUtil.newArrayList();
        BsgSysFileMetaDTO bsgSysFileMetaDto;
        for (MultipartFile multipartFile : multipartFiles) {
            bsgSysFileMetaDto = addUploadFile(multipartFile, uploadHandlerDto);
            if (Objects.nonNull(bsgSysFileMetaDto)) {
                bsgSysFileMetaDtos.add(bsgSysFileMetaDto);
            }
        }
        return bsgSysFileMetaDtos;
    }

    /**
     * 增
     *
     * @param bsgSysFileMetaDto 新增对象
     */
    @Override
    public void insert(BsgSysFileMetaDTO bsgSysFileMetaDto) {
        bsgSysFileMetaDto.setUploadOper(Optional.ofNullable(bsgSysFileMetaDto.getUploadOper())
                .orElse(operBaseInfo.getOperNo()));
        bsgSysFileMetaDto.setUploadDate(LocalDateTime.now().toDate());
        bsgSysFileMetaDto.setFileStatus(FileConstant.FILE_INSERT);
        BsgSysFileMeta entity = BeanUtil.copyProperties(bsgSysFileMetaDto, BsgSysFileMeta.class);
        int count = bsgSysFileMetaMapper.insert(entity);
        if (0 == count) {
            throw new CustomException(SystemErrorCodeEnum.CREATE_ERROR, "文件上传");
        }
        bsgSysFileMetaDto.setFileSerialNo(entity.getFileSerialNo());
    }

    @Override
    public BsgSysFileMetaDTO selectById(Long fileSerialNo) {
        if (Objects.isNull(fileSerialNo)) {
            return null;
        }
        BsgSysFileMeta entity = bsgSysFileMetaMapper.selectOne(
                Wrappers.<BsgSysFileMeta>lambdaQuery().eq(BsgSysFileMeta::getFileSerialNo, fileSerialNo)
                        .isNull(BsgSysFileMeta::getDeleteOper).isNull(BsgSysFileMeta::getDeleteDate)
        );
        if (Objects.isNull(entity)) {
            throw new CustomException(SystemErrorCodeEnum.FILE_RETRIEVE_ERROR, "文件上传");
        }
        return BeanUtil.copyProperties(entity, BsgSysFileMetaDTO.class);
    }

    @Override
    public List<BsgSysFileMetaDTO> selectBatchIds(List<Long> fileSerialNos) {
        if (CollUtil.isEmpty(fileSerialNos)) {
            return null;
        }
        List<BsgSysFileMeta> entities = bsgSysFileMetaMapper.selectList(
                Wrappers.<BsgSysFileMeta>lambdaQuery().in(BsgSysFileMeta::getFileSerialNo, fileSerialNos)
                        .isNull(BsgSysFileMeta::getDeleteOper).isNull(BsgSysFileMeta::getDeleteDate)
        );
        if (CollUtil.isEmpty(entities) || fileSerialNos.size() != entities.size()) {
            throw new CustomException(SystemErrorCodeEnum.FILE_RETRIEVE_ERROR, "文件上传");
        }
        Map<Long, BsgSysFileMetaDTO> map = entities.stream().collect(Collectors.toMap(BsgSysFileMeta::getFileSerialNo,
                entity -> BeanUtil.copyProperties(entity, BsgSysFileMetaDTO.class)));
        return fileSerialNos.stream().map(map::get).collect(Collectors.toList());
    }

    @Override
    public void softDeleteById(Long fileSerialNo) {
        if (Objects.isNull(fileSerialNo)) {
            return;
        }
        BsgSysFileMeta entity = bsgSysFileMetaMapper.selectById(fileSerialNo);
        if (Objects.isNull(entity)) {
            return;
        }
        deleteByEntity(entity, FileConstant.FILE_SOFT_DELETE);
    }

    @Override
    public void softDeleteBatchIds(List<Long> fileSerialNos) {
        if (CollUtil.isEmpty(fileSerialNos)) {
            return;
        }
        List<BsgSysFileMeta> entities = bsgSysFileMetaMapper.selectBatchIds(fileSerialNos);
        if (CollUtil.isEmpty(entities)) {
            return;
        }
        entities.parallelStream().forEach(entity -> deleteByEntity(entity, FileConstant.FILE_SOFT_DELETE));
    }

    @Override
    public void deleteById(Long fileSerialNo) {
        if (Objects.isNull(fileSerialNo)) {
            return;
        }
        BsgSysFileMeta entity = bsgSysFileMetaMapper.selectById(fileSerialNo);
        if (Objects.isNull(entity)) {
            return;
        }
        deleteByEntity(entity, FileConstant.FILE_DELETE);
        EcmUtils.delete(entity.getBatNo());
    }

    @Override
    public void deleteBatchIds(List<Long> fileSerialNos) {
        if (CollUtil.isEmpty(fileSerialNos)) {
            return;
        }
        List<BsgSysFileMeta> entities = bsgSysFileMetaMapper.selectBatchIds(fileSerialNos);
        if (CollUtil.isEmpty(entities)) {
            return;
        }
        entities.parallelStream().forEach(entity -> deleteByEntity(entity, FileConstant.FILE_DELETE));
        entities.parallelStream().forEach(entity -> EcmUtils.delete(entity.getBatNo()));
    }

    /**
     * 查询上传文件信息
     *
     * @param batNo 批次号
     * @return 返回
     */
    @Override
    public List<BsgSysFileMetaDTO> selectByBatNo(String batNo) {
        if (StrUtil.isBlank(batNo)) {
            return null;
        }
        List<BsgSysFileMeta> entities = bsgSysFileMetaMapper.selectList(
                Wrappers.<BsgSysFileMeta>lambdaQuery().eq(BsgSysFileMeta::getBatNo, batNo)
                        .isNull(BsgSysFileMeta::getDeleteOper).isNull(BsgSysFileMeta::getDeleteDate));
        if (CollUtil.isEmpty(entities)) {
            throw new CustomException(SystemErrorCodeEnum.FILE_RETRIEVE_ERROR, "文件上传");
        }
        return BeanUtil.copyToList(entities, BsgSysFileMetaDTO.class);
    }

    private void deleteByEntity(BsgSysFileMeta entity, Integer fileStatus) {
        if (Objects.nonNull(entity.getDeleteOper()) || Objects.nonNull(entity.getDeleteDate())) {
            throw new CustomException(SystemErrorCodeEnum.DELETE_ERROR, "文件上传");
        }
        entity.setFileStatus(fileStatus);
        entity.setDeleteOper(operBaseInfo.getOperNo());
        entity.setDeleteDate(LocalDateTime.now().toDate());
        int count = bsgSysFileMetaMapper.updateById(entity);
        if (0 == count) {
            throw new CustomException(SystemErrorCodeEnum.DELETE_ERROR, "文件上传");
        }
    }

}
