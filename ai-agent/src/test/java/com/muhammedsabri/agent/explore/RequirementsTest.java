// P-13.5 – requirements.md okumasının testleri
package com.muhammedsabri.agent.explore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;

class RequirementsTest {

	static final Path FILE = Path.of("../docs/requirements.md");

	@Test
	@DisplayName("NFR-TST-07 numara, yetki ve kabul kriteri tablodan, INV tanımı kendi bölümünden okunur")
	void readsRealFile() {
		Requirements requirements = Requirements.read(FILE);
		Requirement order = requirements.find("FR-TRD-01");
		assertEquals("Yetersiz bakiyeyle alım reddedilir", order.title());
		assertEquals("`ORDER_CREATE` + sahiplik", order.access());
		assertTrue(order.criterion().contains("1.002"), order.criterion());
		assertEquals("TRD", order.area());
		assertEquals("Nakit hiçbir zaman negatif olmaz", requirements.find("INV-01").title());
		assertTrue(requirements.find("INV-08").criterion().length() > 20);
		assertEquals(8, requirements.all().stream().filter(each -> each.area().equals("INV")).count());
		assertNull(requirements.find("FR-TRD-99"));
		assertNull(requirements.find(null));
	}

	@Test
	@DisplayName("NFR-TST-03 ajan sadece yatırımcının ya da misafirin deneyebildiği kuralları hedef seçer")
	void selectsExplorable() {
		Requirements requirements = Requirements.read(FILE);
		assertTrue(requirements.find("FR-TRD-01").isExplorable());
		assertTrue(requirements.find("FR-AUTH-01").isExplorable(), "girişsiz");
		assertTrue(requirements.find("INV-02").isExplorable());
		assertFalse(requirements.find("FR-ROLE-01").isExplorable(), "ROLE_MANAGE");
		assertFalse(requirements.find("FR-MKT-06").isExplorable(), "MARKET_MANAGE");
		assertFalse(requirements.find("NFR-API-09").isExplorable());
		assertTrue(requirements.find("INV-07").isExplorable());
		assertTrue(requirements.find("FR-SIM-01").isExplorable(), "piyasa saatleri");
		assertTrue(requirements.find("FR-ALR-02").isExplorable());
	}

	@Test
	@DisplayName("INV-08 / FR-SIM-07 sabit senaryonun denediği yetki kuralları ve API'den denenemeyenler hedef olmaz")
	void skipsWhatIsCheckedElsewhere() {
		Requirements requirements = Requirements.read(FILE);
		for (String no : List.of("INV-08", "FR-TRD-17", "FR-LGE-20", "FR-RPT-04", "FR-SIM-04", "FR-SIM-05", "FR-SIM-07",
				"FR-TRD-28")) {
			assertFalse(requirements.find(no).isExplorable(), no);
		}
	}

	@Test
	@DisplayName("NFR-CI-06 dosya yoksa ya da içinde gereksinim tablosu yoksa ajan hedefsiz kalmaz, durur")
	void failsWithoutRequirements(@TempDir Path dir) throws Exception {
		assertThrows(AgentException.class, () -> Requirements.read(dir.resolve("yok.md")));
		Path empty = Files.writeString(dir.resolve("bos.md"), "# Gereksinimler\n\n- FR-TRD-01 tablo değil\n");
		assertThrows(AgentException.class, () -> Requirements.read(empty));
	}
}
