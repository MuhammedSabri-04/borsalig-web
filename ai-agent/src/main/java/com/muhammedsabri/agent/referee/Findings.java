// P-13.2 – Bir denetimde toplanan bulgular
package com.muhammedsabri.agent.referee;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.muhammedsabri.agent.referee.Finding.Type;

class Findings {

	private final String after;
	private final List<Finding> list = new ArrayList<>();

	Findings(String after) {
		this.after = after;
	}

	void require(boolean holds, String rule, String expected, String actual) {
		if (!holds) {
			list.add(new Finding(Type.RED, rule, expected, actual, after));
		}
	}

	// compareTo: 2.0 ile 2.00 eşittir, equals bunları farklı sayardı.
	void equal(String rule, String what, BigDecimal expected, BigDecimal actual) {
		require(expected.compareTo(actual) == 0, rule, what + " = " + expected.toPlainString(), actual.toPlainString());
	}

	List<Finding> list() {
		return List.copyOf(list);
	}
}
