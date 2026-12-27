// P-13.1 – Kayıtlı adımları LLM olmadan yeniden çalıştırma, P-13.5 – aynı anda atılanlar yine aynı anda
package com.muhammedsabri.agent.api;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.muhammedsabri.agent.api.World.Investor;

// Bulunan hata bir kez daha denenir (K14). İkinci denemede kullanıcılar ve kayıtlar yenidir, yani id'leri farklıdır:
// ilk denemede "57 numaralı emri iptal et" adımı, ikincide o emrin yeni numarasına gitmelidir. Bunun için iki denemenin
// cevapları yan yana okunur, "57 → 63" gibi eşlemeler çıkarılır ve sonraki isteklere uygulanır.
//
// Sınırı: ajanın kendi seçtiği benzersiz metinler (yeni bir e-posta veya sembol) değişmez, ikinci denemede 409 alır.
public final class Replay {

	// Anahtar türü de içerir ("orders:57"): 57 numaralı emir ile 57 numaralı portföy ayrı kayıtlardır.
	private final Map<String, String> newValues = new HashMap<>();

	private Replay() {
	}

	// Dönen liste, aynı isteklerin yeni dünyadaki sonuçlarıdır.
	public static List<Step> run(World recorded, World fresh) {
		return run(recorded, fresh, () -> {
		});
	}

	// afterEach: her istekten (aynı anda atılanlarda her gruptan) sonra çalışır, hakem denetimi içindir.
	public static List<Step> run(World recorded, World fresh, Runnable afterEach) {
		if (recorded.investors().size() != fresh.investors().size()) {
			throw new IllegalArgumentException("İki dünyada aynı sayıda yatırımcı olmalı");
		}
		Replay replay = new Replay();
		for (int i = 0; i < recorded.investors().size(); i++) {
			replay.learn(recorded.investors().get(i), fresh.investors().get(i));
		}
		List<Step> steps = recorded.steps();
		for (int i = 0; i < steps.size();) {
			Integer group = steps.get(i).together();
			int end = i + 1;
			while (group != null && end < steps.size() && group.equals(steps.get(end).together())) {
				end++;
			}
			List<Step> before = steps.subList(i, end);
			List<Request> requests = before.stream().map(step -> replay.translate(step.request())).toList();
			List<Step> again = group == null ? List.of(fresh.client().send(requests.getFirst()))
					: fresh.client().sendTogether(requests);
			for (int j = 0; j < before.size(); j++) {
				replay.learn(resourceOf(before.get(j).path()), before.get(j).json(), again.get(j).json());
			}
			afterEach.run();
			i = end;
		}
		return fresh.steps();
	}

	private void learn(Investor before, Investor after) {
		put("users", before.userId(), after.userId());
		put("portfolios", before.portfolioId(), after.portfolioId());
		put("email", before.email(), after.email());
	}

	// idKind: bu nesnedeki yalın "id" alanının türü, bilinmiyorsa null.
	private void learn(String idKind, JsonNode before, JsonNode after) {
		if (before.isArray()) {
			for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
				learn(idKind, before.get(i), after.get(i));
			}
			return;
		}
		before.properties().forEach(field -> {
			String name = field.getKey();
			JsonNode newValue = after.path(name);
			if (field.getValue().isContainerNode()) {
				learn(switch (name) {
					case "data", "content" -> idKind;
					case "user" -> "users";
					default -> null;
				}, field.getValue(), newValue);
			} else if (newValue.isValueNode() && !newValue.isNull()) {
				String kind = name.equals("id") ? idKind : kindOf(name);
				if (kind != null) {
					put(kind, field.getValue().asText(), newValue.asText());
				}
			}
		});
	}

	private void put(String kind, Object before, Object after) {
		newValues.put(kind + ":" + before, String.valueOf(after));
	}

	private String newValue(String kind, String value) {
		return newValues.getOrDefault(kind + ":" + value, value);
	}

	private Request translate(Request request) {
		return new Request(request.user(), request.method(), translatePath(request.path()), translateBody(request.body()));
	}

	private String translatePath(String path) {
		int question = path.indexOf('?');
		String[] segments = (question < 0 ? path : path.substring(0, question)).split("/", -1);
		for (int i = 1; i < segments.length; i++) {
			segments[i] = newValue(switch (segments[i - 1]) {
				case "members" -> "users";
				case "items" -> "instruments";
				default -> segments[i - 1];
			}, segments[i]);
		}
		String translated = String.join("/", segments);
		if (question < 0) {
			return translated;
		}
		String[] parameters = path.substring(question + 1).split("&", -1);
		for (int i = 0; i < parameters.length; i++) {
			int equals = parameters[i].indexOf('=');
			String kind = equals < 0 ? null : kindOf(parameters[i].substring(0, equals));
			if (kind != null) {
				parameters[i] = parameters[i].substring(0, equals + 1) + newValue(kind, parameters[i].substring(equals + 1));
			}
		}
		return translated + "?" + String.join("&", parameters);
	}

	private String translateBody(String body) {
		JsonNode json = Json.parse(body);
		// Değişecek bir şey yoksa metnin aslı gider: bilerek bozulmuş gövde ikinci denemede de aynı bozukluktadır.
		return translateFields(json) ? Json.write(json) : body;
	}

	private boolean translateFields(JsonNode node) {
		boolean changed = false;
		if (node instanceof ArrayNode array) {
			for (JsonNode item : array) {
				changed |= translateFields(item);
			}
		} else if (node instanceof ObjectNode object) {
			for (String name : List.copyOf(object.propertyStream().map(Map.Entry::getKey).toList())) {
				JsonNode value = object.get(name);
				String kind = kindOf(name);
				if (value.isContainerNode()) {
					changed |= translateFields(value);
				} else if (kind != null && !newValue(kind, value.asText()).equals(value.asText())) {
					String translated = newValue(kind, value.asText());
					if (value.isNumber()) {
						object.put(name, Long.parseLong(translated));
					} else {
						object.put(name, translated);
					}
					changed = true;
				}
			}
		}
		return changed;
	}

	// "/api/v1/orders/57/cancel" → "orders", "/api/v1/admin/users/3" → "users". Portföyün işlem listesindeki id'ler
	// portföyün değil işlemlerindir.
	private static String resourceOf(String path) {
		String[] segments = URI.create(path).getPath().split("/");
		if (segments[segments.length - 1].equals("trades")) {
			return "trades";
		}
		int index = segments.length > 3 && segments[3].equals("admin") ? 4 : 3;
		return index < segments.length ? segments[index] : null;
	}

	// Alan adından tür: portfolioId → portfolios. Tür adları adreslerdekiyle aynıdır.
	private static String kindOf(String field) {
		return switch (field) {
			case "inviteCode", "email" -> field;
			case "ownerId" -> "users";
			default -> field.endsWith("Id") ? field.substring(0, field.length() - 2) + "s" : null;
		};
	}
}
