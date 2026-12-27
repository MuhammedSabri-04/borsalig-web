// P-13.11 – repair-tests komutunun parametreleri, P-13.12 – evidence
package com.muhammedsabri.agent;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

// reports: kırılan aşamanın surefire raporları. evidence: kırılan E2E testlerinin adres ve konsol kayıtları. output: onarılan testlerin ve report.md'nin klasörü. summary ve baseSha null olabilir.
public record RepairTestsOptions(Path project, Path reports, Path evidence, Path output, Path summary, String baseSha, int maxSeconds,
		int maxLlmCalls) {

	private static final Set<String> NAMES = Set.of("project", "reports", "evidence", "output", "summary", "base-sha", "max-seconds",
			"max-llm-calls");

	public static RepairTestsOptions parse(String[] args) {
		Map<String, String> values = AgentOptions.values(args, NAMES);
		// Dosya yolları karşılaştırılır, göreli kalsaydı aynı dosya iki farklı yol olurdu.
		Path project = Path.of(values.getOrDefault("project", ".")).toAbsolutePath().normalize();
		return new RepairTestsOptions(project,
				values.containsKey("reports") ? Path.of(values.get("reports")) : project.resolve("target/surefire-reports"),
				values.containsKey("evidence") ? Path.of(values.get("evidence")) : project.resolve("target/e2e"),
				values.containsKey("output") ? Path.of(values.get("output")) : project.resolve("target/ai-repair"),
				AgentOptions.optionalPath(values.get("summary")), values.get("base-sha"),
				AgentOptions.number(values, "max-seconds", 600), AgentOptions.number(values, "max-llm-calls", 12));
	}
}
