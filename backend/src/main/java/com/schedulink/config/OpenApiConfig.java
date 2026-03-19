package com.schedulink.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.*;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${server.port:8080}")
    private String serverPort;

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI schedulinkOpenAPI() {
        return new OpenAPI()
                .info(apiInfo())
                .servers(List.of(
                        new Server().url("http://localhost:" + serverPort).description("Local development"),
                        new Server().url("https://your-production-domain.com").description("Production")
                ))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, bearerSecurityScheme())
                )
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .tags(List.of(
                        new Tag().name("Authentication").description("Register, login, OTP verification, password reset"),
                        new Tag().name("Providers").description("Browse and search service providers (public)"),
                        new Tag().name("Provider Dashboard").description("Provider self-management (PROVIDER role required)"),
                        new Tag().name("Bookings").description("Create, view, cancel and reschedule appointments"),
                        new Tag().name("Admin").description("Platform administration (ADMIN role required)")
                ));
    }

    private Info apiInfo() {
        return new Info()
                .title("Schedulink API")
                .description("""
                        ## Schedulink — Multi-Domain Appointment Booking Platform
                        
                        A unified API for booking appointments across **Hospitals**, **Salons**, and **Consultants**.
                        
                        ### Authentication
                        1. Register via `POST /api/v1/auth/register/customer` or `/register/provider`
                        2. Verify your email via `POST /api/v1/auth/otp/verify`
                        3. Login via `POST /api/v1/auth/login` — copy the `accessToken` from the response
                        4. Click **Authorize** (lock icon) above and enter: `Bearer <your_access_token>`
                        
                        ### Roles
                        | Role | Access |
                        |------|--------|
                        | `CUSTOMER` | Browse providers, book/cancel/reschedule appointments |
                        | `PROVIDER` | Manage own profile, staff, slots (requires admin approval first) |
                        | `ADMIN` | Approve/reject providers, view platform stats |
                        
                        ### Default Admin Credentials
                        - Email: `admin@schedulink.app`
                        - Password: `Admin@123`
                        """)
                .version("1.0.0")
                .contact(new Contact()
                        .name("GTE 2026 Team 1")
                        .email("admin@schedulink.app"))
                .license(new License()
                        .name("MIT License")
                        .url("https://opensource.org/licenses/MIT"));
    }

    private SecurityScheme bearerSecurityScheme() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Paste your JWT access token here (without the 'Bearer ' prefix — Swagger adds it automatically)");
    }
}
