// P-13.11 – Kırılan testin durumuna karar verir, LLM'e sorulmaz (K17)
package com.muhammedsabri.agent.repair;

import com.muhammedsabri.agent.repair.BrokenTest.Kind;

public record Classifier(RuleChanges changes, TestEdits edits) {

	Verdict verdictOf(BrokenTest broken) {
		State state = stateOf(broken);
		String edit = state == State.CODE_BROKEN && broken.kind() == Kind.FAILED && !broken.test().method().isEmpty()
				? edits.of(broken.test()) : "";
		return edit.isEmpty() ? new Verdict(broken, state) : new Verdict(broken, State.TEST_CHANGED, edit);
	}

	// Sıra önemlidir. Emin olunamayan her durum "kod bozulmuş"tur: teste dokunulmaz, bir insan bakar.
	State stateOf(BrokenTest broken) {
		if (broken.hasPassed()) {
			return State.UNSTABLE;
		}
		if (broken.kind() == Kind.MAIN_NOT_COMPILED) {
			return State.CODE_BROKEN;
		}
		if (changes.isChanged(broken.test().rules())) {
			return State.RULE_CHANGED;
		}
		return broken.kind() == Kind.TEST_NOT_COMPILED || !broken.oldIds().isEmpty() ? State.TEST_OUTDATED : State.CODE_BROKEN;
	}
}
