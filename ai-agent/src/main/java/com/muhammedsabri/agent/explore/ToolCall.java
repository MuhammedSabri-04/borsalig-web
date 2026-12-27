// P-13.5 – LLM'in yaptığı bir araç çağrısı ve aldığı cevap
package com.muhammedsabri.agent.explore;

import java.util.regex.Pattern;

// LLM'in "denedim, doğru çıktı" demesi kanıt değildir, ne yaptığı buradan okunur. Araç reddedildiyse istek hiç atılmamıştır
// ve adımlarda (Step) görünmez, sadece burada görünür.
public record ToolCall(String tool, String arguments, String answer) {

	// Gövde metin içinde metindir ({\"password\":\"…\"}), bu yüzden tırnaktan önce ters bölü olabilir.
	private static final Pattern SECRET = Pattern
			.compile("((?:password|token)\\\\*\"\\s*:\\s*\\\\*\")[^\"\\\\]*+", Pattern.CASE_INSENSITIVE);

	public ToolCall {
		arguments = SECRET.matcher(arguments).replaceAll("$1***");
	}

	@Override
	public String toString() {
		String text = tool + " " + arguments.replaceAll("\\s+", " ") + " → " + answer.replaceAll("\\s+", " ");
		return text.length() <= 300 ? text : text.substring(0, 300) + "…";
	}
}
