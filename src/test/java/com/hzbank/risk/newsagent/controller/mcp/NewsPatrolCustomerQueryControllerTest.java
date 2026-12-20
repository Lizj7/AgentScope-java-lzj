package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.platform.PatrolPusherResolver;
import com.hzbank.risk.newsagent.service.platform.PatrolReportPdfService;
import com.hzbank.risk.newsagent.service.platform.TitleGenerateService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NewsPatrolCustomerQueryControllerTest {

    @Test
    void usesReportSessionForLiveExportWhenCustomerListIsEmpty() throws Exception {
        var patrol = mock(NewsPatrolService.class);
        var resolver = mock(PatrolPusherResolver.class);
        var report = new BsgNewsPatrolReportEntity();
        report.setSessionId("report-session");
        when(patrol.listReportsByUid("report-1")).thenReturn(List.of(report));
        when(patrol.pageCustomers(any())).thenReturn(new PageDTO<>());
        when(resolver.resolveBySessionId("report-session")).thenReturn("周宁");
        var controller = new NewsPatrolCustomerQueryController(
                patrol, mock(TitleGenerateService.class), new PatrolReportPdfService(),
                mock(JngFileAssetMapper.class), resolver);

        var response = new MockHttpServletResponse();
        controller.exportCustomers(Map.of("uid", "report-1"), response);
        try (var pdf = PDDocument.load(response.getContentAsByteArray())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("推送人：周宁"));
            assertTrue(text.contains("本次排查未命中行内有效用信客户"));
        }
    }
}
