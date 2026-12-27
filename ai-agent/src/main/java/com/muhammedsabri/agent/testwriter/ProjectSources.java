// P-13.9 – LLM'e gösterilecek proje kodunu okur, P-13.11 – onarım için de
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.github.javaparser.ast.ImportDeclaration;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.llm.Prompts;

// folder: src/main/java.
public record ProjectSources(Path folder) {

	static final String PROJECT = "com.muhammedsabri.";
	private static final int TYPE_LIMIT = 3_000;
	private static final int TYPES_LIMIT = 30_000;

	Path fileOf(String className) {
		return folder.resolve(className.replace('.', '/') + ".java");
	}

	// LLM bunları görmezse olmayan metotlar ve kurucular uydurur.
	public String typesIn(Collection<String> classNames) {
		return Prompts.shorten(classNames.stream().map(this::fileOf).filter(Files::exists)
				.map(each -> Prompts.shorten(withoutImports(each), TYPE_LIMIT)).collect(Collectors.joining("\n\n")), TYPES_LIMIT);
	}

	static Set<String> projectImports(Path file) {
		return JavaSource.read(file).getImports().stream().filter(each -> !each.isStatic() && !each.isAsterisk())
				.map(ImportDeclaration::getNameAsString).filter(name -> name.startsWith(PROJECT))
				.collect(Collectors.toCollection(TreeSet::new));
	}

	static String withoutImports(Path file) {
		return read(file).lines().filter(line -> !line.startsWith("import ") && !line.startsWith("//") && !line.isBlank())
				.collect(Collectors.joining("\n"));
	}

	static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AgentException("Dosya okunamadı: " + file, e);
		}
	}
}
