// P-5.8 – Swagger (API belgesi) ayarları
package com.muhammedsabri.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;

// Belge controller'lardan kendiliğinden üretilir, burada sadece ortak bilgiler var.
//
// Sunucu adresi göreli ("/"): Render HTTPS'i kendisi karşılayıp uygulamaya HTTP ile iletir. Adres yazılmasaydı
// springdoc "http://..." üretir, tarayıcı da HTTPS sayfadan giden HTTP isteğini engellerdi.
//
// bearerAuth: "Authorize" butonuna yapıştırılan token bütün isteklere Authorization: Bearer olarak eklenir.
@Configuration
@OpenAPIDefinition(
		info = @Info(title = "BorsaLig API", version = "v1"),
		servers = @Server(url = "/"),
		security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
