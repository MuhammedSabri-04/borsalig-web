// P-13.11 – Kırılan bir test
package com.muhammedsabri.agent.repair;

import com.muhammedsabri.agent.analysis.TestCase;

// test: hata bir test metodunda değilse metodunun adı boştur. failure: testin ya da derleyicinin hatası.
// log: o sırada uygulamanın yazdığı hatalar, yoksa boş. hasPassed: tekrarların birinde geçti.
public record BrokenTest(TestCase test, Kind kind, String failure, String log, boolean hasPassed) {

	public enum Kind {
		MAIN_NOT_COMPILED, TEST_NOT_COMPILED, FAILED
	}

	// "OrderServiceImplTest#alim" ya da dosyanın adı.
	public String name() {
		return test.method().isEmpty() ? test.className() : test.className() + "#" + test.method();
	}
}
