package com.hzbank.risk.newsagent.config;

import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * @author yf014
 */
@Data
@Component
@ConfigurationProperties(prefix = "file")
public class FileUploadHandlerProperties {

    private List<UploadHandlerDTO> uploadHandler = new ArrayList<>();

}
