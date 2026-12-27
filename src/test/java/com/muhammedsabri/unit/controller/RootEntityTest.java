// P-13.9 – adlarda gereksinim numarası
package com.muhammedsabri.unit.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;

// Unit test: Spring context yok. RootEntity'nin JSON şekli mobil ile sözleşmedir; bu test onu kilitler.
// Gereksinim numaraları (FR-...) Faz 2'de yazılınca test adlarına eklenecek.
class RootEntityTest {

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new FakeController()).build();
	}

	@Test
	@DisplayName("NFR-API-01 nesne result=true ve data içinde döner")
	void nesneResultTrueVeDataIcindeDoner() throws java.lang.Exception {
		mockMvc.perform(get("/fake/one"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.symbol").value("THYAO"))
				.andExpect(jsonPath("$.data.price").value(312.5));
	}

	@Test
	@DisplayName("NFR-API-01 liste data içinde dizi olarak döner")
	void listeDataIcindeDiziOlarakDoner() throws java.lang.Exception {
		mockMvc.perform(get("/fake/list"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.length()").value(2))
				.andExpect(jsonPath("$.data[1]").value("GARAN"));
	}

	@Test
	@DisplayName("NFR-API-01 sadece result ve data alanları vardır")
	void sadeceResultVeDataAlanlariVardir() throws java.lang.Exception {
		mockMvc.perform(get("/fake/one"))
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	@DisplayName("NFR-API-01 boş veride result true kalır, data boştur")
	void bosVerideDataBostur() throws java.lang.Exception {
		mockMvc.perform(get("/fake/empty"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data").doesNotExist());
	}

	@RestController
	static class FakeController extends RestBaseController {

		record Stock(String symbol, double price) {
		}

		@GetMapping("/fake/one")
		RootEntity<Stock> one() {
			return ok(new Stock("THYAO", 312.5));
		}

		@GetMapping("/fake/list")
		RootEntity<List<String>> list() {
			return ok(List.of("THYAO", "GARAN"));
		}

		@GetMapping("/fake/empty")
		RootEntity<String> empty() {
			return ok(null);
		}
	}
}
