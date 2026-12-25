// P-7.3 – Emir servisi sözleşmesi, P-7.4 – liste ve iptal, P-7.5 – bekleyen emrin işlenmesi, P-8.1 – toplu iptal, P-11.7 – listede durum süzgeci
package com.muhammedsabri.service;

import java.util.Collection;

import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.dto.DtoOrderQueryIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;

public interface IOrderService {

	// Piyasa açıksa emir hemen gerçekleşir (FILLED), kapalıysa bekler (PENDING). İş kuralı tutmuyorsa emir REJECTED
	// olarak saklanır ve OrderRejectedException fırlatılır (422).
	DtoOrder createOrder(Long userId, DtoOrderIU request);

	// Portföyün emirleri, yeniden eskiye. Durum seçilmemişse dört durumdaki emirler de gelir.
	DtoPage<DtoOrder> list(Long userId, DtoOrderQueryIU query, DtoPageIU page);

	// Sadece PENDING emir iptal edilir, blokajı çözülür.
	DtoOrder cancel(Long userId, Long orderId);

	// Kuyruk çağırır: bekleyen emri o andaki fiyatla gerçekleştirir, kural tutmuyorsa hata vermeden REJECTED yapar.
	void processPendingOrder(Long orderId);

	// Lig bitince veya üye ligden ayrılınca: bu portföylerin bekleyen emirleri iptal edilir, blokajları çözülür
	// (FR-TRD-24, FR-LGE-23). Çağıran lig satırını önceden kilitlemiş olmalıdır.
	void cancelPendingOrders(Collection<Long> portfolioIds);
}
