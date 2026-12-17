package com.campushub.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档元信息配置。
 * springdoc 默认生成的标题为 "OpenAPI definition"，此处统一为项目正式信息。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI campusHubOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusHub 校园服务中心 API 文档")
                        .version("1.0.0")
                        .description("CampusHub 后端 REST 接口规范，覆盖用户、社团、活动、竞赛、"
                                + "二手交易、失物招领、通知、看板等模块，统一返回 Result 结构。")
                        .contact(new Contact().name("杜锦超")));
    }
}
