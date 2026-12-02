package com.unifile.core.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("UniFile AI — Core Backend API")
                .description("""
                    Unified File Management & Intelligent Search Platform.
                    
                    **Providers supported:** Local Filesystem, Google Drive (W2+)
                    
                    **Internal IDs** (`file_id`, `connection_id`, etc.) are `Long` integers.
                    **Provider IDs** (`source_file_id`) are strings assigned by the storage provider.
                    """)
                .version("0.1.0-SNAPSHOT")
                .contact(new Contact()
                    .name("UniFile AI Team")
                    .email("dotienloc2005@gmail.com"))
                .license(new License().name("MIT")))
            .servers(List.of(
                new Server().url("http://localhost:8080").description("Local Docker"),
                new Server().url("http://core-backend:8080").description("Docker Compose internal")
            ));
    }
}
