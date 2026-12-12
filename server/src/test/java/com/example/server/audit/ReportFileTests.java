package com.example.server.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class ReportFileTests {

	@Test
	void csvQuotesSpecialCharactersAndDisarmsFormulas() {
		String csv = new String(ReportFile.csv(List.of(
				List.of("plain", "a,b", "say \"hi\"", "two\nlines"),
				List.of("=1+1", "@cmd", "-3", ""))), StandardCharsets.UTF_8);

		assertEquals("﻿plain,\"a,b\",\"say \"\"hi\"\"\",\"two\nlines\"\r\n'=1+1,'@cmd,'-3,\r\n", csv);
	}

	@Test
	void pdfContainsHeadingsParagraphsAndTables() throws Exception {
		byte[] pdf = new ReportFile().heading("Approval").paragraph("Approved by Ana.")
				.table(List.of("Time", "Author"), List.of(List.of("09:00", "Ben")))
				.pdf("Report", "version 1");

		try (var document = Loader.loadPDF(pdf)) {
			String text = new PDFTextStripper().getText(document);
			for (String expected : List.of("Approval", "Approved by Ana.", "Time", "Author", "09:00", "Ben")) {
				assertTrue(text.contains(expected), expected);
			}
		}
	}
}
