package com.aiinterview.copilot.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.Writer;

@Service
public class ResumeParserService {

    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_PAGES = 20;
    private static final int MAX_TEXT_CHARS = 40_000;

    public void validatePdf(MultipartFile file) throws IOException {
        try (PDDocument document = openPdf(file)) {
            validatePages(document);
        }
    }

    public String extractText(MultipartFile file) throws IOException {
        try (PDDocument document = openPdf(file)) {
            validatePages(document);
            StringBuilder text = new StringBuilder();
            Writer boundedText = new Writer() {
                @Override
                public void write(char[] value, int offset, int length) {
                    if (text.length() + length > MAX_TEXT_CHARS) {
                        throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "PDF text exceeds the limit");
                    }
                    text.append(value, offset, length);
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            };
            new PDFTextStripper().writeText(document, boundedText);
            return text.toString();
        } catch (IOException ex) {
            throw invalidPdf();
        }
    }

    private PDDocument openPdf(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume file is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Resume exceeds 10 MB");
        }
        byte[] bytes = file.getBytes();
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P'
                || bytes[2] != 'D' || bytes[3] != 'F' || bytes[4] != '-') {
            throw invalidPdf();
        }
        try {
            return Loader.loadPDF(bytes);
        } catch (IOException ex) {
            throw invalidPdf();
        }
    }

    private void validatePages(PDDocument document) {
        if (document.isEncrypted() || document.getNumberOfPages() == 0) {
            throw invalidPdf();
        }
        if (document.getNumberOfPages() > MAX_PAGES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "PDF exceeds 20 pages");
        }
    }

    private ResponseStatusException invalidPdf() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "A readable, unencrypted PDF is required");
    }
}
