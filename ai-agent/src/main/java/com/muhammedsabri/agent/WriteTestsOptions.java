// P-13.9 – write-tests komutunun parametreleri
package com.muhammedsabri.agent;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

// mutations: PIT'in önceden üretilen raporu. output: testlerin ve report.md'nin klasörü. summary ve baseSha null olabilir.
public record WriteTestsOptions(Path project, Path mutations, Path output, Path summary, String baseSha, int maxSeconds,
		int maxLlmCalls) {

	private static final Set<String> NAMES = Set.of("project", "mutations", "output", "summary", "base-sha", "max-seconds",
			"max-llm-calls");

	public static WriteTestsOptions parse(String[] args) {
		Map<String, String> values = AgentOptions.values(args, NAMES);
		Path project = Path.of(values.getOrDefault("project", "."));
		return new WriteTestsOptions(project,
				values.containsKey("mutations") ? Path.of(values.get("mutations")) : project.resolve("target/pit-reports/mutations.xml"),
				values.containsKey("output") ? Path.of(values.get("output")) : project.resolve("target/ai-tests"),
				AgentOptions.optionalPath(values.get("summary")), values.get("base-sha"),
				AgentOptions.number(values, "max-seconds", 1_200), AgentOptions.number(values, "max-llm-calls", 20));
	}
}
