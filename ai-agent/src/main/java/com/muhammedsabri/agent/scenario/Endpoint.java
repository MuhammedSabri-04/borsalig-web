// P-13.3 – Bir endpoint: istediği yetki ve örnek isteği
package com.muhammedsabri.agent.scenario;

// path Swagger'daki yazımıyladır ("/api/v1/leagues/{id}"). access: yetki kodu, OPEN veya SIGNED_IN.
// query: zorunlu sorgu parametresi, yoksa null. body: kuralları geçen örnek gövde, gövde almıyorsa null.
record Endpoint(String method, String path, String query, String access, String body) {

	// Giriş gerekmez.
	static final String OPEN = "OPEN";
	// Giriş yapmış herkes, yetki kodu gerekmez.
	static final String SIGNED_IN = "SIGNED_IN";

	static final long MISSING_ID = 999_999_999L;

	boolean isOpen() {
		return access.equals(OPEN);
	}

	boolean needsCode() {
		return !isOpen() && !access.equals(SIGNED_IN);
	}

	// Var olmayan id'lerle istek adresi. Başkasının gerçek id'si kullanılsaydı sahiplik kontrolü de 403 döner, bozuk
	// yetki kontrolü görünmezdi.
	String address() {
		return path.replaceAll("\\{\\w+}", String.valueOf(MISSING_ID)) + (query == null ? "" : "?" + query);
	}

	@Override
	public String toString() {
		return method + " " + path;
	}
}
