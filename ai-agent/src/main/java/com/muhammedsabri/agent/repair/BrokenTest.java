// P-13.11 – Kırılan bir test, P-13.12 – adı değişen kimlikleri
package com.muhammedsabri.agent.repair;

import java.util.Set;

import com.muhammedsabri.agent.analysis.TestCase;

// test: hata bir test metodunda değilse metodunun adı boştur. failure: testin ya da derleyicinin hatası.
// log: o sırada uygulamanın yazdığı hatalar, E2E'de tarayıcının adresi ve konsolu, yoksa boş. hasPassed: tekrarların birinde geçti.
// oldIds: testin aradığı, arayüzde adı değişmiş data-testid'ler.
public record BrokenTest(TestCase test, Kind kind, String failure, String log, boolean hasPassed, Set<String> oldIds) {

	public enum Kind {
		MAIN_NOT_COMPILED, TEST_NOT_COMPILED, FAILED
	}

	// "OrderServiceImplTest#alim" ya da dosyanın adı.
	public String name() {
		return test.method().isEmpty() ? test.className() : test.className() + "#" + test.method();
	}
}
