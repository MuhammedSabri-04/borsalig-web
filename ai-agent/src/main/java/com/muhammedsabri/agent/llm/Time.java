// P-13.4 – Saat ve bekleme, testte sahtesi verilir
package com.muhammedsabri.agent.llm;

import com.muhammedsabri.agent.AgentException;

interface Time {

	Time SYSTEM = new Time() {

		// nanoTime: bilgisayarın saati ayarlansa da geçen süre doğru kalır.
		@Override
		public long millis() {
			return System.nanoTime() / 1_000_000;
		}

		@Override
		public void sleep(long millis) {
			try {
				Thread.sleep(millis);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new AgentException("Ajan durduruldu", e);
			}
		}
	};

	long millis();

	void sleep(long millis);
}
