package com.muhammedsabri.handler;

import java.util.Date;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Exception<E> {

	private String hostName;

	private String path;

	private Date createTime;

	// MessageType kodu ("1001" gibi). Mesaj Türkçe metin olduğu için testler ve AI ajanı hatayı bununla ayırt eder.
	private String code;

	private  E  message;
}
