package com.leadflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger metadata configuration for LeadFlow REST APIs.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI leadFlowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LeadFlow API")
                        .version("0.1.0")
                        .description("Insurance Campaign, Lead and Customer Conversion Management Platform"));
    }
}
