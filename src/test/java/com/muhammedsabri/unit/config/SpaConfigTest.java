// P-11.4 – Hangi adreste dosya, hangisinde React'in sayfası, hangisinde 404, P-13.9 – adlarda gereksinim numarası
package com.muhammedsabri.unit.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import com.muhammedsabri.config.SpaConfig;

// Unit test: Spring context yok. Derlenmiş React'in yerini geçici klasördeki iki örnek dosya tutar.
class SpaConfigTest {

	@TempDir
	private Path folder;

	private final SpaConfig.PageResolver resolver = new SpaConfig.PageResolver();

	@BeforeEach
	void ornekDosyalar() throws IOException {
		Files.writeString(folder.resolve("index.html"), "sayfa");
		Files.createDirectory(folder.resolve("assets"));
		Files.writeString(folder.resolve("assets/index-abc.js"), "kod");
	}

	@Test
	@DisplayName("AC-11.4 / NFR-WEB-01 var olan dosya olduğu gibi döner")
	void dosya() {
		assertThat(donenDosya("assets/index-abc.js")).isEqualTo("index-abc.js");
	}

	@ParameterizedTest(name = "/{0}")
	@ValueSource(strings = { "kayit", "ligler/1", "ligler/1/", "apiler" })
	@DisplayName("AC-11.4 / NFR-WEB-01 sayfa adresi yenilenince index.html döner")
	void sayfaAdresi(String adres) {
		assertThat(donenDosya(adres)).isEqualTo("index.html");
	}

	@ParameterizedTest(name = "/{0}")
	@ValueSource(strings = { "api", "api/v1/olmayan-adres", "actuator/olmayan", "swagger-ui/olmayan", "v3/olmayan" })
	@DisplayName("AC-11.5 / NFR-API-02 backend'in olmayan adresi index.html dönmez")
	void backendAdresi(String adres) {
		assertThat(donenDosya(adres)).isNull();
	}

	@ParameterizedTest(name = "/{0}")
	@ValueSource(strings = { "assets/eski.js", "olmayan.png", ".env" })
	@DisplayName("AC-11.4 / NFR-WEB-01 eksik dosyanın yerine index.html dönmez")
	void eksikDosya(String adres) {
		assertThat(donenDosya(adres)).isNull();
	}

	@Test
	@DisplayName("AC-11.4 / NFR-WEB-01 React derlenmemişse sayfa adresi bulunamaz, hata vermez")
	void reactDerlenmemis() throws IOException {
		Files.delete(folder.resolve("index.html"));

		assertThat(donenDosya("kayit")).isNull();
	}

	// null: Spring dosya bulamadı, kullanıcı 404 alır.
	private String donenDosya(String adres) {
		Resource location = new FileSystemResource(folder + "/");
		Resource resource = resolver.resolveResource(null, adres, List.of(location), null);
		return resource == null ? null : resource.getFilename();
	}

}
