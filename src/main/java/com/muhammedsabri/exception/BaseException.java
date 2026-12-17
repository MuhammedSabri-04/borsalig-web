package com.muhammedsabri.exception;

import lombok.Getter;

@Getter
public class BaseException extends RuntimeException{

	// Handler HTTP durum kodunu ve hata kodunu buradan okur.
	private final MessageType messageType;

	public BaseException() {

		this.messageType=MessageType.GENERAL_EXCEPTION;
	}

	public BaseException(ErrorMessage errorMessage) {

		super(errorMessage.prepareErrorMessage());
		this.messageType=errorMessage.getMessageType();
	}

}
