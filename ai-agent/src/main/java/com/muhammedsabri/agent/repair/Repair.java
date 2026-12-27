// P-13.11 – Bir dosyanın onarım sonucu
package com.muhammedsabri.agent.repair;

import java.util.List;

// code: onarılmış dosya, onarılamadıysa null. note: sınavın kanıtı ya da neden onarılamadığı.
// isCodeSuspect: onarılan test çalıştı ama beklentisi tutmadı, hata büyük olasılıkla koddadır.
public record Repair(BrokenFile file, List<Edit> edits, String explanation, String code, String note, boolean isCodeSuspect) {

	public boolean isDone() {
		return code != null;
	}

	public static Repair failed(BrokenFile file, String reason) {
		return new Repair(file, List.of(), "", null, reason, false);
	}
}
