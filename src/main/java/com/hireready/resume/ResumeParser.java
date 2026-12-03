package com.hireready.resume;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.stream.Collectors;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.hireready.web.ApiException;

/** Extracts raw text from an uploaded resume (PDF, DOCX or TXT). */
@Component
public class ResumeParser {

    public String extractResumeText(String filename, byte[] fileBytes) {
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String text;
        try {
            if (lower.endsWith(".pdf")) {
                text = extractFromPdf(fileBytes);
            } else if (lower.endsWith(".docx")) {
                text = extractFromDocx(fileBytes);
            } else if (lower.endsWith(".txt")) {
                text = new String(fileBytes, StandardCharsets.UTF_8);
            } else {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Unsupported file type. Please upload a PDF, DOCX, or TXT resume.");
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Could not read this file. It may be corrupted or password-protected.");
        }

        text = text.strip();
        if (text.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Could not extract any text from this file. It may be a scanned image — "
                            + "try uploading a text-based PDF or DOCX instead.");
        }
        return text;
    }

    private String extractFromPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String extractFromDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            return document.getParagraphs().stream()
                    .map(XWPFParagraph::getText)
                    .filter(t -> !t.isBlank())
                    .collect(Collectors.joining("\n"));
        }
    }
}
