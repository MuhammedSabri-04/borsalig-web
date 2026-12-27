// P-13.5 – requirements.md'yi okur
package com.muhammedsabri.agent.explore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.muhammedsabri.agent.AgentException;

public class Requirements {

	// Hücredeki "\|" tablo ayracı değildir.
	private static final Pattern CELL_END = Pattern.compile("(?<!\\\\)\\|");
	private static final Pattern ROW = Pattern.compile("\\| (N?FR-[A-Z]+-\\d+) \\|.*");
	private static final Pattern INVARIANT = Pattern.compile("### (INV-\\d+) – (.+)");
	private static final String DEFINITION = "**Tanım:** ";

	private final Map<String, Requirement> all = new LinkedHashMap<>();

	private Requirements() {
	}

	public static Requirements read(Path file) {
		try {
			return of(Files.readAllLines(file), file.toString());
		} catch (IOException e) {
			throw new AgentException("Gereksinimler okunamadı: " + file, e);
		}
	}

	// source: hata cümlesinde geçecek ad.
	public static Requirements of(List<String> lines, String source) {
		Requirements requirements = new Requirements();
		Matcher invariant = null;
		for (String line : lines) {
			Matcher heading = INVARIANT.matcher(line);
			if (heading.matches()) {
				invariant = heading;
			} else if (invariant != null && line.startsWith(DEFINITION)) {
				requirements.add(new Requirement(invariant.group(1), invariant.group(2), "",
						line.substring(DEFINITION.length()), ""));
				invariant = null;
			} else if (ROW.matcher(line).matches()) {
				// | No | Gereksinim | Yetki | Kabul kriteri | İlgili |
				String[] cells = CELL_END.split(line);
				requirements.add(new Requirement(cell(cells, 1), cell(cells, 2), cell(cells, 3), cell(cells, 4),
						cell(cells, 5)));
			}
		}
		// Dosyanın biçimi değişirse ajan "hiç gereksinim yok" diye sessizce hedefsiz kalmasın.
		if (requirements.explorable().isEmpty()) {
			throw new AgentException("Dosyada gereksinim tablosu bulunamadı: " + source);
		}
		return requirements;
	}

	private static String cell(String[] cells, int index) {
		return index < cells.length ? cells[index].strip().replace("\\|", "|") : "";
	}

	private void add(Requirement requirement) {
		all.put(requirement.no(), requirement);
	}

	// Yoksa null.
	public Requirement find(String no) {
		return no == null ? null : all.get(no.strip());
	}

	public Collection<Requirement> all() {
		return all.values();
	}

	public List<Requirement> explorable() {
		return all.values().stream().filter(Requirement::isExplorable).toList();
	}
}
