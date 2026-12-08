package com.infosys.procurement_system.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger page title, plus an "Authorize" button where you paste the JWT you got from /api/v1/auth/login. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI procurementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Enterprise Procurement System API")
                        .version("v1")
                        .description("Procurement master data, requisition workflows, purchase orders, analytics, reports and audit."))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Call POST /api/v1/auth/login, copy the token from the answer and paste it here.")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
