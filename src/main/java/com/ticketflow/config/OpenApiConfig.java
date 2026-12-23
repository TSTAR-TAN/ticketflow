package com.ticketflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ticketFlowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TicketFlow API")
                        .description("企业级工单流转与 SLA 监控平台接口文档")
                        .version("v0.1.0"));
    }
}
