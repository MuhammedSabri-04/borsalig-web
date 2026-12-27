// P-1.3 – Hata yapısı, P-5.9 – validasyon listesi ve pasif hesap, P-6.7 – servis alan hatası ve sorgu parametreleri, P-7.6 – eşzamanlı değişiklik, P-13.9 – adlarda gereksinim numarası
package com.muhammedsabri.unit.handler;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.handler.GlobalExceptionHandler;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Unit test: Spring context yok, Docker gerekmez. Sahte bir controller her hata türünü fırlatır.
// Beklenen HTTP kodları MessageType tanımından ve REST kurallarından gelir (404 bulunamadı, 409 çakışma, 422 iş kuralı ...).
// Gereksinim numaraları (FR-...) Faz 2'de yazılınca test adlarına eklenecek.
class GlobalExceptionHandlerTest {

	// 21 Ara 07:00 UTC = 10:00 İstanbul.
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T07:00:00.987Z"),
			ZoneId.of("Europe/Istanbul"));

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new FakeController())
				.setControllerAdvice(new GlobalExceptionHandler(CLOCK))
				.build();
	}

	@Test
	@DisplayName("NFR-API-02 kayıt bulunamadı 404 ve 1001 kodu döner")
	void kayitBulunamadiDoner404() throws java.lang.Exception {
		mockMvc.perform(get("/fake/not-found"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.exception.code").value("1001"))
				.andExpect(jsonPath("$.exception.message").value("Hisse bulunamadı"))
				.andExpect(jsonPath("$.exception.path").value("/fake/not-found"));
	}

	@Test
	@DisplayName("NFR-API-08 hatanın saati İstanbul saatiyle, saniyeye yuvarlı döner")
	void hataSaatiIstanbul() throws java.lang.Exception {
		mockMvc.perform(get("/fake/not-found"))
				.andExpect(jsonPath("$.exception.createTime").value("2026-12-21T10:00:00"));
	}

	@Test
	@DisplayName("NFR-API-02 kayıt çakışması 409 döner, açıklama yoksa genel mesaj kullanılır")
	void cakismaDoner409() throws java.lang.Exception {
		mockMvc.perform(get("/fake/conflict"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message").value("Kayıt çakışması"));
	}

	@Test
	@DisplayName("NFR-API-02 iş kuralı ihlali 422 döner")
	void isKuraliIhlaliDoner422() throws java.lang.Exception {
		mockMvc.perform(get("/fake/business-rule"))
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.status").value(422))
				.andExpect(jsonPath("$.exception.code").value("1004"));
	}

	@Test
	@DisplayName("NFR-API-05 @Valid hatası 400 döner, hatalı her alan için tek {field, message} satırı olur")
	void validasyonHatasiDoner400VeAlanListesi() throws java.lang.Exception {
		// name iki kuralı birden bozar (boş ve kısa) ama tek satırda birleşir; email ikinci satırdır.
		mockMvc.perform(post("/fake/validate").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"email\":\"gecersiz\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message.length()").value(2))
				.andExpect(jsonPath("$.exception.message[?(@.field=='name')].message",
						hasItem(allOf(containsString("ad boş"), containsString("ad kısa")))))
				.andExpect(jsonPath("$.exception.message[?(@.field=='email')].message", hasItem("e-posta geçersiz")));
	}

	@Test
	@DisplayName("NFR-API-09 bozuk JSON gövdesi 400 döner")
	void bozukJsonDoner400() throws java.lang.Exception {
		mockMvc.perform(post("/fake/validate").contentType(MediaType.APPLICATION_JSON).content("{bozuk"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"));
	}

	@Test
	@DisplayName("NFR-API-02 yetki reddi 500 değil 403 döner")
	void yetkiReddiDoner403() throws java.lang.Exception {
		mockMvc.perform(get("/fake/denied"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.exception.code").value("1006"));
	}

	@Test
	@DisplayName("NFR-API-02 kimlik doğrulama hatası 500 değil 401 döner")
	void kimlikDogrulamaHatasiDoner401() throws java.lang.Exception {
		mockMvc.perform(get("/fake/unauthenticated"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("FR-AUTH-11 pasif hesap 401 döner, kodu genel 401'den farklıdır")
	void pasifHesapDoner401Ve1007() throws java.lang.Exception {
		mockMvc.perform(get("/fake/disabled"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.exception.code").value("1007"))
				.andExpect(jsonPath("$.exception.message").value("Hesabınız pasif"));
	}

	@Test
	@DisplayName("NFR-SEC-07 beklenmeyen hata 500 döner ve iç mesajı sızdırmaz")
	void beklenmeyenHataDoner500VeMesajiGizler() throws java.lang.Exception {
		mockMvc.perform(get("/fake/boom"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.exception.code").value("9999"))
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("gizli-ic-detay"))));
	}

	@Test
	@DisplayName("NFR-API-09 desteklenmeyen HTTP metodu 500'e dönmez, 405 kalır")
	void desteklenmeyenMetotKalir405() throws java.lang.Exception {
		mockMvc.perform(post("/fake/not-found"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.status").value(405));
	}

	// Spring'in kendi hata metinleri İngilizcedir ("Method 'POST' is not supported."), cevaba girmemeli.
	@Test
	@DisplayName("NFR-API-08 Spring'in ürettiği 400, 405 ve 415 hatalarının mesajı Türkçedir")
	void springHatalarininMesajiTurkce() throws java.lang.Exception {
		mockMvc.perform(get("/fake/param"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message").value("Geçersiz istek"));
		mockMvc.perform(post("/fake/not-found"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.exception.message").value("Bu adres için HTTP metodu desteklenmiyor"));
		mockMvc.perform(post("/fake/validate").contentType(MediaType.TEXT_PLAIN).content("x"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.exception.message")
						.value("İstek gövdesi JSON olmalı (Content-Type: application/json)"));
	}

	@Test
	@DisplayName("NFR-API-02 / NFR-API-08 istemci JSON istemese de 406 cevabı Türkçe mesajlı ApiError'dır")
	void jsonIstemeyenIstemciYineApiErrorAlir() throws java.lang.Exception {
		mockMvc.perform(get("/fake/param").param("sayfa", "1").accept(MediaType.APPLICATION_PDF))
				.andExpect(status().isNotAcceptable())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.status").value(406))
				.andExpect(jsonPath("$.exception.message").value("İstenen cevap biçimi desteklenmiyor"));
	}

	@Test
	@DisplayName("NFR-API-05 sayı yerine metin gelen parametre 500 değil 400 döner, satır parametrenin adını taşır")
	void yanlisTiptekiParametreDoner400() throws java.lang.Exception {
		mockMvc.perform(get("/fake/item/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message.length()").value(1))
				.andExpect(jsonPath("$.exception.message[0].field").value("id"))
				.andExpect(jsonPath("$.exception.message[0].message").value("Geçersiz değer"));
	}

	@Test
	@DisplayName("NFR-API-05 serviste bulunan alan hatası da 400 ve tek satırlık {field, message} listesi döner")
	void servistekiAlanHatasiDoner400VeAlanListesi() throws java.lang.Exception {
		mockMvc.perform(get("/fake/field-rule"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message.length()").value(1))
				.andExpect(jsonPath("$.exception.message[0].field").value("closeTime"))
				.andExpect(jsonPath("$.exception.message[0].message")
						.value("Kapanış saati açılış saatinden önce olamaz"));
	}

	// Sorgu parametresi record ile alınınca tip hatası @Valid hatası gibi gelir ve Spring'in İngilizce metnini taşır.
	@Test
	@DisplayName("NFR-API-08 record ile alınan sorgu parametresinde yanlış tipin mesajı Türkçedir")
	void recorddakiYanlisTipinMesajiTurkce() throws java.lang.Exception {
		mockMvc.perform(get("/fake/page").param("page", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message.length()").value(1))
				.andExpect(jsonPath("$.exception.message[0].field").value("page"))
				.andExpect(jsonPath("$.exception.message[0].message").value("Geçersiz değer"));
	}

	@Test
	@DisplayName("NFR-API-04 / NFR-API-05 sayfa parametreleri verilmezse 0 ve 20'dir, sınır dışıysa her biri bir satırdır")
	void sayfaParametreleri() throws java.lang.Exception {
		mockMvc.perform(get("/fake/page"))
				.andExpect(status().isOk())
				.andExpect(content().string("0/20"));
		mockMvc.perform(get("/fake/page").param("page", "-1").param("size", "101"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message.length()").value(2))
				.andExpect(jsonPath("$.exception.message[?(@.field=='page')].message",
						hasItem("Sayfa numarası 0'dan küçük olamaz")))
				.andExpect(jsonPath("$.exception.message[?(@.field=='size')].message",
						hasItem("Sayfa boyutu en fazla 100 olabilir")));
	}

	// stale: @Version çakışması. deadlock: PostgreSQL'in çözmek için iptal ettiği işlem. İkisinde de tekrar denemek yeterlidir.
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "stale", "deadlock" })
	@DisplayName("FR-TRD-19 aynı anda değişen kayıt 500 değil 409 döner, mesaj tekrar denemeyi söyler")
	void esZamanliDegisiklikDoner409(String neden) throws java.lang.Exception {
		mockMvc.perform(get("/fake/concurrent/" + neden))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message")
						.value("Bu kayıt aynı anda başka bir işlemle değişti, lütfen tekrar deneyin"));
	}

	@RestController
	static class FakeController {

		record Body(@NotBlank(message = "ad boş") @Size(min = 2, message = "ad kısa") String name,
				@Email(message = "e-posta geçersiz") String email) {
		}

		@GetMapping("/fake/not-found")
		String notFound() {
			throw new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Hisse bulunamadı"));
		}

		@GetMapping("/fake/conflict")
		String conflict() {
			throw new BaseException(new ErrorMessage(MessageType.CONFLICT, null));
		}

		@GetMapping("/fake/business-rule")
		String businessRule() {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, null));
		}

		@PostMapping("/fake/validate")
		String validate(@Valid @RequestBody Body body) {
			return body.name();
		}

		@GetMapping("/fake/denied")
		String denied() {
			throw new AccessDeniedException("yetki yok");
		}

		@GetMapping("/fake/unauthenticated")
		String unauthenticated() {
			throw new BadCredentialsException("kimlik yok");
		}

		@GetMapping("/fake/disabled")
		String disabled() {
			throw new DisabledException("pasif");
		}

		@GetMapping("/fake/param")
		Body param(@RequestParam("sayfa") int sayfa) {
			return new Body("ad" + sayfa, null);
		}

		@GetMapping("/fake/item/{id}")
		String item(@PathVariable("id") Long id) {
			return "kayıt " + id;
		}

		@GetMapping("/fake/field-rule")
		String fieldRule() {
			throw new FieldValidationException("closeTime", "Kapanış saati açılış saatinden önce olamaz");
		}

		@GetMapping("/fake/page")
		String page(@Valid DtoPageIU page) {
			return page.page() + "/" + page.size();
		}

		@GetMapping("/fake/concurrent/{reason}")
		String concurrent(@PathVariable("reason") String reason) {
			throw reason.equals("stale") ? new ObjectOptimisticLockingFailureException("Portfolio", 1L)
					: new CannotAcquireLockException("deadlock detected");
		}

		@GetMapping("/fake/boom")
		String boom() {
			throw new IllegalStateException("gizli-ic-detay");
		}
	}
}
