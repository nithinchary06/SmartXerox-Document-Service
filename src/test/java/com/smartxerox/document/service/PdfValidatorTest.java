package com.smartxerox.document.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript;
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

    @Test
    void rejectsPdfContainingJavascriptOpenAction() throws Exception {
        byte[] activePdf;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.getDocumentCatalog().setOpenAction(new PDActionJavaScript("app.alert('x');"));
            doc.save(out);
            activePdf = out.toByteArray();
        }
        assertThrows(InvalidDocumentException.class, () -> validator.validate(activePdf));
    }

    private byte[] createPdf(int pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }
}
