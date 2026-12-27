// P-13.1 – Atılan bir isteğin kaydı, P-13.5 – aynı anda atılanların grubu, P-13.6 – atıldığı zaman
package com.muhammedsabri.agent.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;

// Rapora giren alanlarda (body, response, json) şifre ve token maskelidir. request ise isteğin aslıdır, yeniden
// çalıştırmak için bellekte durur ve hiçbir yere yazılmaz. together: aynı anda atılan isteklerin ortak numarası, tek
// başına atılanda null. at: isteğin atıldığı gerçek zaman (UTC). Uygulamanın saati değiştirilse de logu gerçek saatle
// yazılır, adımın log satırları bununla bulunur.
public record Step(int no, String user, String method, String path, String body, int status, String response,
		String at, long millis, Integer together, @JsonIgnore JsonNode json, @JsonIgnore Request request) {

	// RootEntity'nin data alanı (NFR-API-01). Hata cevabında boş düğümdür, null değil.
	public JsonNode data() {
		return json.path("data");
	}

	// ApiError'daki MessageType kodu, "1004" gibi (NFR-API-02). Yoksa boş metin.
	public String errorCode() {
		return json.path("exception").path("code").asText("");
	}

	@Override
	public String toString() {
		return no + ". " + request + " → " + status;
	}
}
