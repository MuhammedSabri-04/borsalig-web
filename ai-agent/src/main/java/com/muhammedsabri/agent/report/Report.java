// P-13.6 – Bir çalışmanın sonuçları (NFR-CI-08)
package com.muhammedsabri.agent.report;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.muhammedsabri.agent.analysis.LogAnalyst.Case;
import com.muhammedsabri.agent.analysis.LogAnalyst.Diagnosis;
import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Exploration;
import com.muhammedsabri.agent.explore.GoalResult;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.scenario.ScenarioResult;

// Çalışma ilerledikçe dolar: ajan yarıda kalsa da o ana kadarki sonuçlar rapora girer. Dolmayan alan null'dır.
public class Report {

	private final long start = System.nanoTime();
	private final List<Finding> startFindings = new ArrayList<>();
	private final List<ScenarioResult> scenarios = new ArrayList<>();
	private final List<GoalResult> goals = new ArrayList<>();
	ChangedCode changes;
	LlmGateway llm;
	private MissingTests missingTests;
	Exploration exploration;
	private Diagnosis diagnosis;
	String failure;

	public void started(ChangedCode changes, LlmGateway llm) {
		this.changes = changes;
		this.llm = llm;
	}

	// Hiçbir şey denenmeden, başlangıç durumunda bulunanlar.
	public void addStart(List<Finding> findings) {
		startFindings.addAll(findings);
	}

	public void add(ScenarioResult result) {
		scenarios.add(result);
	}

	public void add(GoalResult result) {
		goals.add(result);
	}

	public void missingTests(MissingTests result) {
		missingTests = result;
	}

	public void exploration(Exploration result) {
		exploration = result;
	}

	public void diagnosis(Diagnosis result) {
		diagnosis = result;
	}

	// Ajan işini yapamadı (çıkış kodu 2).
	public void failed(String reason) {
		failure = reason;
	}

	public MissingTests missingTests() {
		return missingTests;
	}

	public Diagnosis diagnosis() {
		return diagnosis;
	}

	List<ScenarioResult> scenarios() {
		return scenarios;
	}

	List<GoalResult> goals() {
		return goals;
	}

	long millis() {
		return (System.nanoTime() - start) / 1_000_000;
	}

	// AI keşfi neden yapılamadı, yapıldıysa null.
	String unavailable() {
		return exploration == null ? null : exploration.unavailable();
	}

	public boolean hasRed() {
		return !redCases().isEmpty();
	}

	// Kesin hata bulunan yerler.
	public List<Case> redCases() {
		return cases().map(each -> new Case(each.where(), each.rules(), each.findings().stream().filter(Finding::isRed).toList(),
				each.steps())).filter(each -> !each.findings().isEmpty()).toList();
	}

	List<Case> yellowCases() {
		return cases().map(each -> new Case(each.where(), each.rules(),
				each.findings().stream().filter(finding -> !finding.isRed()).toList(), each.steps()))
				.filter(each -> !each.findings().isEmpty()).toList();
	}

	private Stream<Case> cases() {
		return Stream.of(Stream.of(new Case("Başlangıç durumu", List.of(), startFindings, List.of())),
				scenarios.stream().map(each -> new Case(each.name(), each.rules(), each.findings(), each.steps())),
				goals.stream().map(each -> new Case(each.goal().requirement().toString(),
						List.of(each.goal().requirement().no()), each.findings(), each.steps())))
				.flatMap(each -> each);
	}

	// Raporun ilk cümlesi, kararın kendisi.
	String verdict() {
		long red = redCases().stream().mapToLong(each -> each.findings().size()).sum();
		long yellow = yellowCases().stream().mapToLong(each -> each.findings().size()).sum();
		String suspicion = yellow == 0 ? "" : ", " + yellow + " şüphe var";
		if (failure != null) {
			return "❌ AI test ajanı çalışmasını bitiremedi, deploy durduruldu" + (red == 0 ? "" : ", " + red + " kesin hata var");
		}
		return red > 0 ? "❌ " + red + " kesin hata bulundu, deploy durduruldu" + suspicion
				: "✅ Kesin hata bulunmadı, deploy devam edebilir" + suspicion;
	}
}
