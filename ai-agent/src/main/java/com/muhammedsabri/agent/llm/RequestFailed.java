// P-13.6 – Model sağlam ama bu isteği cevaplayamadı
package com.muhammedsabri.agent.llm;

// Model bırakılmaz: istek ona büyük geldi ya da cevabı bozuk JSON'du. Sadece o iş atlanır, sonraki iş aynı modelle sürer.
public class RequestFailed extends RuntimeException {

	public RequestFailed(String reason) {
		super(reason);
	}
}
