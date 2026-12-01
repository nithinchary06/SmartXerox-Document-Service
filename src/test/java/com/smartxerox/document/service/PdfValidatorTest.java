package com.smartxerox.document.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class PdfValidatorTest {
    private final PdfValidator validator = new PdfValidator();

    @Test
    void acceptsOnePagePdf() throws Exception {
        assertEquals(1, validator.validate(createPdf(1)).pageCount());
    }

    @Test
    void rejectsNonPdfSignature() {
        assertThrows(InvalidDocumentException.class, () -> validator.validate("not a PDF".getBytes()));
    }

    @Test
    void rejectsCorruptedPdf() {
        assertThrows(InvalidDocumentException.class, () -> validator.validate("%PDF-1.7 broken".getBytes()));
    }

    @Test
    void rejectsPdfWithNoPages() throws Exception {
        assertThrows(InvalidDocumentException.class, () -> validator.validate(createPdf(0)));
    }

    private byte[] createPdf(int pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }
}
