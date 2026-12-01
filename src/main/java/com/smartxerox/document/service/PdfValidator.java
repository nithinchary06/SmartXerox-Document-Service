package com.smartxerox.document.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

@Component
public class PdfValidator {
    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final int MAX_PAGES = 500;

    public PdfValidationResult validate(byte[] content) {
        if (content == null || content.length < PDF_SIGNATURE.length) {
            throw new InvalidDocumentException("File is not a valid PDF");
        }
        for (int i = 0; i < PDF_SIGNATURE.length; i++) {
            if (content[i] != PDF_SIGNATURE[i]) throw new InvalidDocumentException("Only PDF files are accepted");
        }
        try (PDDocument document = Loader.loadPDF(content)) {
            if (document.isEncrypted()) throw new InvalidDocumentException("Password-protected PDFs are not supported");
            int pages = document.getNumberOfPages();
            if (pages < 1) throw new InvalidDocumentException("PDF must contain at least one page");
            if (pages > MAX_PAGES) throw new InvalidDocumentException("PDF exceeds the maximum page count");
            return new PdfValidationResult(pages);
        } catch (InvalidDocumentException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidDocumentException("PDF is corrupted or cannot be parsed", e);
        }
    }
}
