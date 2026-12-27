// P-13.4 – Dakikalık istek ve token sınırı
package com.muhammedsabri.agent.llm;

import java.util.ArrayDeque;
import java.util.Deque;

// Son bir dakikada atılan istekleri tutar. Sınırı aşıp 429 almak yerine beklemek ucuzdur: 429 da istek hakkından yer.
final class Pacer {

	private static final long WINDOW = 60_000;

	private final int requestsPerMinute;
	private final int tokensPerMinute;
	private final Deque<Call> calls = new ArrayDeque<>();
	private int lastTokens;

	Pacer(int requestsPerMinute, int tokensPerMinute) {
		this.requestsPerMinute = requestsPerMinute;
		this.tokensPerMinute = tokensPerMinute;
	}

	// Sıradaki istek için beklenecek süre (ms). Konuşma uzadıkça istek büyür, bu yüzden en az bir önceki kadar token
	// harcayacağı varsayılır.
	long delay(long now) {
		while (!calls.isEmpty() && calls.peekFirst().time() + WINDOW <= now) {
			calls.removeFirst();
		}
		long tokens = calls.stream().mapToLong(Call::tokens).sum() + lastTokens;
		int requests = calls.size();
		long delay = 0;
		for (Call call : calls) {
			if (requests < requestsPerMinute && tokens <= tokensPerMinute) {
				break;
			}
			requests--;
			tokens -= call.tokens();
			delay = call.time() + WINDOW - now;
		}
		return delay;
	}

	void record(long time, int tokens) {
		calls.addLast(new Call(time, tokens));
		if (tokens > 0) {
			lastTokens = tokens;
		}
	}

	private record Call(long time, int tokens) {
	}
}
