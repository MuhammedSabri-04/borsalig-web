// P-11.4 – React'in sayfa adresleri: dosya olmayan adreste index.html döner
package com.muhammedsabri.config;

import java.io.IOException;
import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

// Derlenen React tek bir index.html'dir (SPA: single page application). /kayit diye bir dosya yoktur, o adreste
// hangi sayfanın çizileceğine tarayıcıda React karar verir (frontend/src/router.jsx). Kullanıcı sayfayı
// yenileyince tarayıcı /kayit'i backend'den ister, bu sınıf olmasaydı cevap 404 olurdu.
@Configuration
public class SpaConfig implements WebMvcConfigurer {

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		// Controller'ı olan adresler buraya hiç gelmez, Spring önce controller'lara bakar.
		registry.addResourceHandler("/**")
				.addResourceLocations("classpath:/static/")
				.resourceChain(false)
				.addResolver(new PageResolver());
	}

	public static class PageResolver extends PathResourceResolver {

		// Backend'in adresleri. Yanlış yazılan API adresi sayfa değil 404 almalı (NFR-API-02).
		private static final List<String> BACKEND = List.of("api/", "actuator/", "swagger-ui/", "v3/");

		@Override
		protected Resource getResource(String path, Resource location) throws IOException {
			Resource file = super.getResource(path, location);
			if (file != null || !isPage(path)) {
				return file; // dosyanın kendisi ya da null: null 404 demektir
			}
			return super.getResource("index.html", location);
		}

		private static boolean isPage(String path) {
			boolean backend = BACKEND.stream().anyMatch(prefix -> (path + "/").startsWith(prefix));
			// Son parçada nokta varsa dosya istenmiştir. Eksik bir .js yerine HTML dönseydi tarayıcı
			// asıl sebebi göstermeyen bir hata verirdi.
			boolean file = path.substring(path.lastIndexOf('/') + 1).contains(".");
			return !backend && !file;
		}
	}

}
