package com.hzbank.risk.newsagent.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author yf014
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI().info(info()).components(components()).addSecurityItem(securityRequirement());
    }

    private Info info() {
        return new Info()
                .title("开发七部脚手架API文档")
                .description("开发七部脚手架API文档，不直接对小组外提供服务")
                .termsOfService("https://www.hzbank.com")
                .contact(new Contact().name("王杨杰").email("wangyangjie@test.com"))
                .license(new License().name("Apache 2.0").url("https://www.hzbank.com"))
                .version("1.0.0");
    }

    private Components components() {
        return new Components().addSecuritySchemes("请输入TOKEN", new SecurityScheme().name("token")
                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("token").in(SecurityScheme.In.COOKIE));
    }

    @Bean
    public GroupedOpenApi basicOpenApi() {
        return GroupedOpenApi.builder().group("脚手架基础接口")
                .packagesToScan("com.hzbank.risk.newsagent.controller.common").build();
    }

    @Bean
    public SecurityRequirement securityRequirement() {
        return new SecurityRequirement().addList("请输入TOKEN");
    }

}
