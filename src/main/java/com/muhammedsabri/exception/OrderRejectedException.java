// P-7.1 – İş kuralı nedeniyle reddedilen emir
package com.muhammedsabri.exception;

// BaseException gibi 422 döner. Ayrı sınıf olmasının tek nedeni: emir servisinin transaction'ı sadece bu hatada
// geri alınmaz, böylece REJECTED emir nedeniyle birlikte saklanır (FR-TRD-01). Diğer her hata geri alır.
public class OrderRejectedException extends BaseException {

	public OrderRejectedException(String reason) {

		super(new ErrorMessage(MessageType.BUSINESS_RULE, reason));
	}
}
