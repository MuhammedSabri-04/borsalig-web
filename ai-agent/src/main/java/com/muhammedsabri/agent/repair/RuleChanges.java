// P-13.11 – Metni değişen gereksinimler
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.Git;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.Requirements;

// before: metni değişen numaralar ve eski hâlleri. note: eski metin neden okunamadı, okunduysa null.
public record RuleChanges(Map<String, Requirement> before, String note) {

	public static final String FILE = "docs/requirements.md";

	public static RuleChanges since(Path project, String baseSha, Requirements now) {
		Git.Output old = Git.show(project, baseSha, FILE);
		if (old.error() != null) {
			return new RuleChanges(Map.of(), old.error());
		}
		try {
			return between(Requirements.of(old.text().lines().toList(), FILE + " " + baseSha), now);
		} catch (AgentException e) {
			return new RuleChanges(Map.of(), e.getMessage());
		}
	}

	// Yeni eklenen numara değişmiş sayılmaz: karşılaştırılacak eski bir beklenti yoktur.
	static RuleChanges between(Requirements old, Requirements now) {
		Map<String, Requirement> before = new LinkedHashMap<>();
		for (Requirement each : now.all()) {
			Requirement was = old.find(each.no());
			// "İlgili" hücresi başka satırlara bağlantıdır, kuralın kendisi değildir.
			if (was != null && !(was.title().equals(each.title()) && was.access().equals(each.access())
					&& was.criterion().equals(each.criterion()))) {
				before.put(each.no(), was);
			}
		}
		return new RuleChanges(before, null);
	}

	boolean isChanged(Collection<String> rules) {
		return rules.stream().anyMatch(before::containsKey);
	}
}
