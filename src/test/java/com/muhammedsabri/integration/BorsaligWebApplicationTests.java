// P-13.9 – adlarda gereksinim numarası
package com.muhammedsabri.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

@Tag("integration")
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(classes = BorsaligWebApplication.class)
class BorsaligWebApplicationTests {

	@Test
	@DisplayName("NFR-WEB-01 uygulama açılır")
	void contextLoads() {
	}

}
