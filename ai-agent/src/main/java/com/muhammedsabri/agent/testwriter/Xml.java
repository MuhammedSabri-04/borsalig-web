// P-13.9 – Mutasyon ve test raporlarını okur
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Path;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.xml.sax.SAXException;

import com.muhammedsabri.agent.AgentException;

public class Xml {

	private Xml() {
	}

	public static Element read(Path file) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			// Dosya başka dosyalara veya adreslere yönlendiremesin.
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			return factory.newDocumentBuilder().parse(file.toFile()).getDocumentElement();
		} catch (IOException | SAXException | ParserConfigurationException e) {
			throw new AgentException("Rapor okunamadı: " + file, e);
		}
	}
}
