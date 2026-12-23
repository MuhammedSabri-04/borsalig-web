// P-7.5 – Bekleyen emir kuyruğu sözleşmesi
package com.muhammedsabri.service;

public interface IOrderQueueService {

	// Açık piyasaların bekleyen emirlerini verilme sırasıyla işler.
	void processPending();
}
