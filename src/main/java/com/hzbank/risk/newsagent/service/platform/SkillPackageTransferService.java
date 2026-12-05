package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.repository.platform.SkillBuilderCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillBuilderQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillQueryRepository;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillArchiveCodec;
import com.hzbank.risk.newsagent.storage.SkillObjectStorage;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** SkillPackageTransferService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional(readOnly = true)
@lombok.RequiredArgsConstructor
public class SkillPackageTransferService {

    private final SkillBuilderQueryRepository builders;

    private final SkillBuilderCommandRepository builderCommands;

    private final SkillQueryRepository skills;

    private final SkillCommandRepository skillCommands;

    private final SkillObjectStorage storage;

    /** Download 类型，封装当前模块的数据与行为。 */
    public record Download(String filename, String mediaType, byte[] bytes) {}

    /** 处理 builderPackage 对应的业务逻辑。 */
    public Download builderPackage(String sessionId) {
        var builder =
                builders.findById(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_DRAFT_NOT_FOUND));
        return new Download(
                "skill.zip",
                "application/zip",
                SkillArchiveCodec.write(
                        builder.draftMarkdown(), resources(builderCommands.loadAssets(sessionId))));
    }

    /** 处理 versionPackage 对应的业务逻辑。 */
    public Download versionPackage(String skillId, String versionId) {
        var skill =
                skills.findById(skillId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_NOT_FOUND_161));
        var version =
                skill.versions().stream()
                        .filter(item -> item.id().equals(versionId))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_VERSION_NOT_FOUND));
        return new Download(
                skill.name() + "-v" + version.versionNo() + ".zip",
                "application/zip",
                SkillArchiveCodec.write(
                        version.markdown(), resources(skillCommands.loadVersionAssets(versionId))));
    }

    /** 处理 builderAsset 对应的业务逻辑。 */
    public Download builderAsset(String sessionId, String assetId) {
        var builder =
                builders.findById(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_DRAFT_NOT_FOUND));
        var asset =
                builder.assets().stream()
                        .filter(item -> item.id().equals(assetId))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.ATTACHMENT_NOT_FOUND));
        return resolveAsset(builderCommands.loadAssets(sessionId), asset.relativePath());
    }

    /** 处理 versionAsset 对应的业务逻辑。 */
    public Download versionAsset(String skillId, String versionId, String assetId) {
        var skill =
                skills.findById(skillId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_NOT_FOUND_164));
        var version =
                skill.versions().stream()
                        .filter(item -> item.id().equals(versionId))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.SKILL_VERSION_NOT_FOUND));
        var asset =
                version.assets().stream()
                        .filter(item -> item.id().equals(assetId))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.ATTACHMENT_NOT_FOUND));
        return resolveAsset(skillCommands.loadVersionAssets(versionId), asset.relativePath());
    }

    /** 根据相对路径从资源列表中解析单个资源并封装为 Download。 */
    private Download resolveAsset(List<SkillCommandRepository.SkillAssetSource> assets, String path) {
        var asset =
                assets.stream()
                        .filter(item -> item.relativePath().equals(path))
                        .findFirst()
                        .orElseThrow();
        return new Download(
                path.substring(path.lastIndexOf('/') + 1), asset.mediaType(), read(asset));
    }

    /** 处理 resources 对应的业务逻辑。 */
    private List<SkillArchiveCodec.Resource> resources(
            List<SkillCommandRepository.SkillAssetSource> assets) {
        return assets.stream()
                .map(
                        asset ->
                                new SkillArchiveCodec.Resource(
                                        asset.relativePath(), read(asset), asset.mediaType()))
                .toList();
    }

    /** 读取并校验目标资源内容。 */
    private byte[] read(SkillCommandRepository.SkillAssetSource asset) {
        return storage.readBytes(asset.content(), asset.objectKey(), asset.checksum());
    }
}
