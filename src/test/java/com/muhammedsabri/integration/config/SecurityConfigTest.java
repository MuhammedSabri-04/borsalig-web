package com.muhammedsabri.integration.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Pipeline'ın Deploy aşaması health ve info'yu giriş yapmadan okur. Bu test o iki adresin açık, kalanın kapalı olduğunu korur.
// Gereksinim numaraları (FR-...) Faz 2'de yazılınca test adlarına eklenecek.
@Tag("integration")
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest(classes = BorsaligWebApplication.class, properties = "APP_COMMIT=abc123")
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	@DisplayName("Actuator: health girişsiz açıktır, UP döner ve ayrıntı göstermez")
	void healthGirissizAcik() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.components").doesNotExist());
	}

	@Test
	@DisplayName("Actuator: info girişsiz açıktır ve APP_COMMIT değerini gösterir")
	void infoGirissizAcikVeCommitiGosterir() throws Exception {
		mockMvc.perform(get("/actuator/info"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.commit").value("abc123"));
	}

	@Test
	@DisplayName("Güvenlik: diğer actuator adresleri girişsiz 401 döner")
	void digerActuatorAdresleriKapali() throws Exception {
		mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("Güvenlik: izin verilmeyen her adres girişsiz 401 döner")
	void izinVerilmeyenAdresKapali() throws Exception {
		mockMvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
	}

}
