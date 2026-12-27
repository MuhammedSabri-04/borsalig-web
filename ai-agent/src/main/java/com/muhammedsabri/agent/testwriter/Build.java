// P-13.9 – Projeyi derleyen ve testlerini çalıştıran araç
package com.muhammedsabri.agent.testwriter;

import java.time.Duration;

// Arayüz olduğu için sınavın kuralları Maven açılmadan da denenebilir.
public interface Build {

	// output: ekrana yazılanların tamamı. isFinished: süre dolmadan bitti.
	record Result(int exitCode, String output, boolean isFinished) {
	}

	Result run(Duration limit, String... args);
}
