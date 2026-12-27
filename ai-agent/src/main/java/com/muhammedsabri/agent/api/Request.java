// P-13.1 – Atılacak istek
package com.muhammedsabri.agent.api;

// body gönderilecek metnin aynısıdır: bozuk JSON da gönderilebilsin (NFR-API-09). null ise gövde yok.
public record Request(String user, String method, String path, String body) {

	// Gövdede şifre olabilir, loga düşmesin (NFR-SEC-02).
	@Override
	public String toString() {
		return user + " " + method + " " + path;
	}
}
