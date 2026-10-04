package com.agentscope.platform.application;

import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.persistence.SkillBuilderCommandRepository;
import com.agentscope.platform.persistence.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.SkillCommandRepository;
import com.agentscope.platform.persistence.SkillQueryRepository;
import com.agentscope.platform.skillbuilder.SkillArchiveCodec;
import com.agentscope.platform.storage.SkillObjectStorage;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SkillPackageTransferService {

    private final SkillBuilderQueryRepository builders;
    private final SkillBuilderCommandRepository builderCommands;
    private final SkillQueryRepository skills;
    private final SkillCommandRepository skillCommands;
    private final SkillObjectStorage storage;

    public SkillPackageTransferService(SkillBuilderQueryRepository builders,
                                       SkillBuilderCommandRepository builderCommands,
                                       SkillQueryRepository skills, SkillCommandRepository skillCommands,
                                       SkillObjectStorage storage) {
        this.builders = builders;
        this.builderCommands = builderCommands;
        this.skills = skills;
        this.skillCommands = skillCommands;
        this.storage = storage;
    }

    public record Download(String filename, String mediaType, byte[] bytes) {
    }

    public Download builderPackage(String sessionId) {
        var builder = builders.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("SKILL draft not found"));
        return new Download("skill.zip", "application/zip",
                SkillArchiveCodec.write(builder.draftMarkdown(), resources(builderCommands.loadAssets(sessionId))));
    }

    public Download versionPackage(String skillId, String versionId) {
        var skill = skills.findById(skillId).orElseThrow(() -> new ResourceNotFoundException("SKILL not found"));
        var version = skill.versions().stream().filter(item -> item.id().equals(versionId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SKILL version not found"));
        return new Download(skill.name() + "-v" + version.versionNo() + ".zip", "application/zip",
                SkillArchiveCodec.write(version.markdown(), resources(skillCommands.loadVersionAssets(versionId))));
    }

    public Download builderAsset(String sessionId, String assetId) {
        var builder = builders.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("SKILL draft not found"));
        var asset = builder.assets().stream().filter(item -> item.id().equals(assetId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
        return download(builderCommands.loadAssets(sessionId), asset.relativePath());
    }

    public Download versionAsset(String skillId, String versionId, String assetId) {
        var skill = skills.findById(skillId).orElseThrow(() -> new ResourceNotFoundException("SKILL not found"));
        var version = skill.versions().stream().filter(item -> item.id().equals(versionId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SKILL version not found"));
        var asset = version.assets().stream().filter(item -> item.id().equals(assetId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
        return download(skillCommands.loadVersionAssets(versionId), asset.relativePath());
    }

    private Download download(List<SkillCommandRepository.SkillAssetSource> assets, String path) {
        var asset = assets.stream().filter(item -> item.relativePath().equals(path)).findFirst().orElseThrow();
        return new Download(path.substring(path.lastIndexOf('/') + 1), asset.mediaType(), read(asset));
    }

    private List<SkillArchiveCodec.Resource> resources(List<SkillCommandRepository.SkillAssetSource> assets) {
        return assets.stream().map(asset -> new SkillArchiveCodec.Resource(
                asset.relativePath(), read(asset), asset.mediaType())).toList();
    }

    private byte[] read(SkillCommandRepository.SkillAssetSource asset) {
        return storage.readBytes(asset.content(), asset.objectKey(), asset.checksum());
    }
}
