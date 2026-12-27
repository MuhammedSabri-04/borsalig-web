// P-13.11 – LLM'in önerdiği bir değişiklik
package com.muhammedsabri.agent.repair;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.muhammedsabri.agent.llm.Prompts;

public record Edit(String before, String after) {

	// code: değişmiş dosya, uygulanamadıysa null. problem: neden uygulanamadığı.
	record Applied(String code, String problem) {
	}

	// Metin dosyada kaç kez geçiyorsa hepsi değişir: adı değişen metot çoğu zaman birçok testte çağrılır.
	static Applied apply(String code, List<Edit> edits) {
		String result = code;
		for (Edit edit : edits) {
			if (edit.before().isBlank()) {
				return new Applied(null, "old boş olamaz");
			}
			Matcher found = patternOf(edit.before().strip()).matcher(result);
			if (!found.find()) {
				return new Applied(null, "Bu metin dosyada yok, aynen kopyala: " + Prompts.shorten(edit.before(), 300));
			}
			String after = edit.after().strip().replace("\r\n", "\n");
			result = found.replaceAll(Matcher.quoteReplacement(code.contains("\r\n") ? after.replace("\n", "\r\n") : after));
		}
		return result.equals(code) ? new Applied(null, "Dosyada hiçbir şey değişmedi") : new Applied(result, null);
	}

	// LLM girintiyi ve satır sonunu çoğu zaman farklı yazar, boşlukların türüne bakılmaz. "quote(" ararken "requote(" bulunmaz.
	private static Pattern patternOf(String text) {
		String words = Stream.of(text.split("\\s+")).map(Pattern::quote).collect(Collectors.joining("\\s+"));
		return Pattern.compile((Character.isJavaIdentifierPart(text.charAt(0)) ? "(?<![\\p{L}\\p{N}_$])" : "") + words
				+ (Character.isJavaIdentifierPart(text.charAt(text.length() - 1)) ? "(?![\\p{L}\\p{N}_$])" : ""));
	}
}
