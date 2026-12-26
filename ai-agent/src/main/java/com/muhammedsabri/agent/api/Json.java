// P-13.1 – Ortak JSON ayarı
package com.muhammedsabri.agent.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.MissingNode;

public final class Json {

	// Para double'a çevrilmez (NFR-API-07): 0.1 + 0.2 = 0.30000000000000004 olur ve hakem yanlış alarm verirdi.
	public static final ObjectMapper MAPPER = JsonMapper.builder()
			.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
			.disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
			.build();

	private Json() {
	}

	// JSON olmayan metinde (HTML hata sayfası, bilerek bozulmuş gövde) hata vermez, boş düğüm döner.
	public static JsonNode parse(String text) {
		try {
			JsonNode node = text == null ? null : MAPPER.readTree(text);
			return node == null ? MissingNode.getInstance() : node;
		} catch (JsonProcessingException e) {
			return MissingNode.getInstance();
		}
	}

	public static String write(Object value) {
		try {
			return MAPPER.writeValueAsString(value);
		} catch (JsonProcessingException e) {
			throw new IllegalArgumentException("JSON'a çevrilemedi", e);
		}
	}
}
