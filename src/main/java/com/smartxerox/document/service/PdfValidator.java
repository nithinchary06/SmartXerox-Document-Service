package com.smartxerox.document.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

@Component
public class PdfValidator {
    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final int MAX_PAGES = 500;
    private static final Set<String> DANGEROUS_KEYS = Set.of(
            "JS", "JavaScript", "EmbeddedFiles", "Launch", "AA", "RichMedia", "XFA");
    private static final Set<String> DANGEROUS_ACTIONS = Set.of("JavaScript", "Launch", "SubmitForm", "ImportData");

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
            inspectForActiveContent(document.getDocumentCatalog().getCOSObject());
            return new PdfValidationResult(pages);
        } catch (InvalidDocumentException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidDocumentException("PDF is corrupted or cannot be parsed", e);
        }
    }

    private void inspectForActiveContent(COSBase root) {
        Set<COSBase> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        inspect(root, visited);
    }

    private void inspect(COSBase base, Set<COSBase> visited) {
        if (base instanceof COSObject object) base = object.getObject();
        if (base == null || !visited.add(base)) return;
        if (base instanceof COSDictionary dictionary) {
            for (var entry : dictionary.entrySet()) {
                String key = entry.getKey().getName();
                if (DANGEROUS_KEYS.contains(key)) {
                    throw new InvalidDocumentException("PDF contains unsupported active content or embedded files");
                }
                COSBase value = entry.getValue();
                if ("S".equals(key) && value instanceof COSName action
                        && DANGEROUS_ACTIONS.contains(action.getName())) {
                    throw new InvalidDocumentException("PDF contains an unsupported action");
                }
                inspect(value, visited);
            }
        } else if (base instanceof COSArray array) {
            for (COSBase value : array) inspect(value, visited);
        }
    }
}
