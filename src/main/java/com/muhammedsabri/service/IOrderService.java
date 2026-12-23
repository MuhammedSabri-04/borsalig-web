// P-7.3 – Emir servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;

public interface IOrderService {

	// Piyasa açıksa emir hemen gerçekleşir (FILLED), kapalıysa bekler (PENDING). İş kuralı tutmuyorsa emir REJECTED
	// olarak saklanır ve OrderRejectedException fırlatılır (422).
	DtoOrder createOrder(Long userId, DtoOrderIU request);
}
