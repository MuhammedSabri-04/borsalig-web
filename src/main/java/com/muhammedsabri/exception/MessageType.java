// P-1.3 – Hata türleri, P-5.1 – 1007 ve 1008
package com.muhammedsabri.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public enum MessageType {

	NO_RECORD_EXIST("1001","Kayıt bulunamadı",HttpStatus.NOT_FOUND),
	VALIDATION_ERROR("1002","Geçersiz istek",HttpStatus.BAD_REQUEST),
	CONFLICT("1003","Kayıt çakışması",HttpStatus.CONFLICT),
	BUSINESS_RULE("1004","İş kuralı ihlali",HttpStatus.UNPROCESSABLE_ENTITY),
	UNAUTHORIZED("1005","Kimlik doğrulaması gerekli",HttpStatus.UNAUTHORIZED),
	FORBIDDEN("1006","Bu işlem için yetkiniz yok",HttpStatus.FORBIDDEN),
	// İkisi de 401; istemci ve testler nedeni koddan ayırt eder (FR-AUTH-06, 07, 11).
	ACCOUNT_DISABLED("1007","Hesabınız pasif",HttpStatus.UNAUTHORIZED),
	INVALID_CREDENTIALS("1008","E-posta veya şifre hatalı",HttpStatus.UNAUTHORIZED),
	GENERAL_EXCEPTION("9999","Genel bir hata oluştu",HttpStatus.INTERNAL_SERVER_ERROR);

	private final String code;
	private final String message;
	private final HttpStatus status;

	private MessageType(String code,String message,HttpStatus status) {

		this.code=code;
		this.message=message;
		this.status=status;

	}
}
