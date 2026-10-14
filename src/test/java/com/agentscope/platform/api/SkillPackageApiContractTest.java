package com.agentscope.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.service.SkillBuilderCommandService;
import com.agentscope.platform.service.SkillPackageTransferService;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SkillPackageController.class)
@Import(ApiExceptionHandler.class)
class SkillPackageApiContractTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private SkillBuilderCommandService commands;

    @MockitoBean private SkillPackageTransferService transfers;

    @Test
    void shouldAcceptRawBinaryMultipartAndImportZip() throws Exception {
        byte[] bytes = {0, (byte) 255, (byte) 128};
        mvc.perform(
                        multipart("/api/v1/skill-builder/sessions/draft/assets")
                                .file(new MockMultipartFile("file", "logo.png", "image/png", bytes))
                                .param("resource_type", "asset")
                                .param("relative_path", "assets/logo.png"))
                .andExpect(status().isCreated());
        verify(commands)
                .addBinaryAsset(
                        eq("draft"),
                        eq("asset"),
                        eq("assets/logo.png"),
                        eq(bytes),
                        eq("image/png"));
        mvc.perform(
                        multipart("/api/v1/skill-builder/sessions/import")
                                .file(
                                        new MockMultipartFile(
                                                "file", "skill.zip", "application/zip", bytes)))
                .andExpect(status().isCreated());
        verify(commands).importPackage(eq(bytes));
        mvc.perform(
                        multipart("/api/v1/skills/skill/versions/import")
                                .file(
                                        new MockMultipartFile(
                                                "file", "skill.zip", "application/zip", bytes)))
                .andExpect(status().isCreated());
        verify(commands).importVersion(eq("skill"), eq(bytes));
    }

    @Test
    void shouldDownloadAttachmentBytesAndVersionArchiveWithAttachmentHeaders() throws Exception {
        byte[] bytes = {0, (byte) 255, (byte) 128};
        when(transfers.versionAsset("skill", "version", "asset"))
                .thenReturn(
                        new SkillPackageTransferService.Download(
                                "参考.pdf", "application/pdf", bytes));
        var response =
                mvc.perform(get("/api/v1/skills/skill/versions/version/assets/asset/download"))
                        .andExpect(status().isOk())
                        .andExpect(content().bytes(bytes))
                        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                        .andExpect(content().contentType("application/octet-stream"))
                        .andReturn()
                        .getResponse();
        assertThat(response.getHeader("Content-Disposition")).contains("attachment", "UTF-8");
        when(transfers.versionPackage("skill", "version"))
                .thenReturn(
                        new SkillPackageTransferService.Download(
                                "skill-v2.zip", "application/zip", bytes));
        mvc.perform(get("/api/v1/skills/skill/versions/version/package.zip"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes))
                .andExpect(content().contentType("application/zip"));
    }

    @Test
    void shouldRejectOversizedAttachmentBeforeReadingItsBytes() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file", "large.bin", "application/octet-stream", new byte[0]) {
                    @Override
                    public long getSize() {
                        return SkillResourceSupport.MAX_FILE_BYTES + 1L;
                    }
                };
        mvc.perform(
                        multipart("/api/v1/skill-builder/sessions/draft/assets")
                                .file(file)
                                .param("resource_type", "asset")
                                .param("relative_path", "assets/large.bin"))
                .andExpect(status().isPayloadTooLarge());
        org.mockito.Mockito.verify(commands, org.mockito.Mockito.never())
                .addBinaryAsset(any(), any(), any(), any(), any());
    }
}
