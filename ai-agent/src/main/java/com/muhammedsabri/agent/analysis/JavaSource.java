// P-13.9 – Java dosyasını okur
package com.muhammedsabri.agent.analysis;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.type.PrimitiveType;
import com.muhammedsabri.agent.AgentException;

public class JavaSource {

	// JavaParser "int" yazısını bilgisayarın diliyle küçük harfe çevirir, Türkçe Windows'ta "ınt" çıkar ve üretilen kod
	// derlenmezdi. Yazı, sınıf yüklenirken bir kez hesaplanır; dil sadece o an için değiştirilir.
	static {
		Locale original = Locale.getDefault();
		Locale.setDefault(Locale.ROOT);
		PrimitiveType.Primitive.values();
		Locale.setDefault(original);
	}

	private JavaSource() {
	}

	public static ParseResult<CompilationUnit> parse(String code) {
		return parser().parse(code);
	}

	private static JavaParser parser() {
		return new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_21));
	}

	public static CompilationUnit read(Path file) {
		try {
			ParseResult<CompilationUnit> result = parser().parse(file);
			return result.getResult().filter(unit -> result.isSuccessful())
					.orElseThrow(() -> new AgentException("Java dosyası okunamadı: " + file + " " + result.getProblems()));
		} catch (IOException e) {
			throw new AgentException("Java dosyası okunamadı: " + file, e);
		}
	}
}
