package com.smartxerox.document.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartxerox.document.enums.DocumentScanStatus;
import com.smartxerox.document.repository.DocumentRepository;
import com.smartxerox.document.scanner.MalwareScanner;
import com.smartxerox.document.scanner.ScanResult;
import com.smartxerox.document.scanner.ScannerUnavailableException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import java.io.ByteArrayOutputStream;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DocumentControllerIntegrationTest {
    private static final String KEY = "test-document-key";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired DocumentRepository repository;
    @MockitoBean MalwareScanner scanner;

    @BeforeEach
    void setUp() { when(scanner.scan(any(byte[].class))).thenReturn(ScanResult.CLEAN); }

    @Test
    void documentEndpointsRequireServiceKey() throws Exception {
        mvc.perform(multipart("/api/v1/documents").file(pdfFile("test.pdf")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void rejectsNonPdfExtensionAndMimeBeforeScanning() throws Exception {
        byte[] validPdf = createPdf(1);
        MockMultipartFile wrongExtension = new MockMultipartFile("file", "document.txt", "application/pdf", validPdf);
        mvc.perform(multipart("/api/v1/documents").file(wrongExtension).header("X-Document-Service-Key", KEY))
                .andExpect(status().isBadRequest());

        MockMultipartFile wrongMime = new MockMultipartFile("file", "document.pdf", "image/png", validPdf);
        mvc.perform(multipart("/api/v1/documents").file(wrongMime).header("X-Document-Service-Key", KEY))
                .andExpect(status().isBadRequest());
        verify(scanner, never()).scan(any(byte[].class));
    }

    @Test
    void cleanPdfUploadMetadataAndDownloadWork() throws Exception {
        byte[] bytes = createPdf(2);
        MockMultipartFile file = new MockMultipartFile("file", "../../report.pdf", "application/pdf", bytes);
        String response = mvc.perform(multipart("/api/v1/documents").file(file)
                .header("X-Document-Service-Key", KEY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanStatus").value("CLEAN"))
                .andExpect(jsonPath("$.pageCount").value(2))
                .andExpect(jsonPath("$.sha256").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(response).get("id").asText();

        mvc.perform(get("/api/v1/documents/" + id).header("X-Document-Service-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalName").value("report.pdf"));

        mvc.perform(get("/api/v1/documents/" + id + "/download").header("X-Document-Service-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void infectedPdfIsQuarantinedAndCannotBeDownloaded() throws Exception {
        when(scanner.scan(any(byte[].class))).thenReturn(ScanResult.INFECTED);
        String response = mvc.perform(multipart("/api/v1/documents").file(pdfFile("infected.pdf"))
                .header("X-Document-Service-Key", KEY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.scanStatus").value("INFECTED"))
                .andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(response).get("id").asText();

        mvc.perform(get("/api/v1/documents/" + id + "/download").header("X-Document-Service-Key", KEY))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidPdfIsRejectedBeforeScannerRuns() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "bad.pdf", "application/pdf", "not pdf".getBytes());
        mvc.perform(multipart("/api/v1/documents").file(file).header("X-Document-Service-Key", KEY))
                .andExpect(status().isBadRequest());
        verify(scanner, never()).scan(any(byte[].class));
    }

    @Test
    void scannerUnavailableFailsClosedWithoutPersistingDocument() throws Exception {
        when(scanner.scan(any(byte[].class))).thenThrow(new ScannerUnavailableException("scanner down"));
        long before = repository.count();
        mvc.perform(multipart("/api/v1/documents").file(pdfFile("retry.pdf"))
                .header("X-Document-Service-Key", KEY))
                .andExpect(status().isServiceUnavailable());
        assertEquals(before, repository.count());
    }

    @Test
    void deleteRemovesDocument() throws Exception {
        String response = mvc.perform(multipart("/api/v1/documents").file(pdfFile("delete-me.pdf"))
                .header("X-Document-Service-Key", KEY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(response).get("id").asText();
        mvc.perform(delete("/api/v1/documents/" + id).header("X-Document-Service-Key", KEY))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/documents/" + id).header("X-Document-Service-Key", KEY))
                .andExpect(status().isNotFound());
    }

    private MockMultipartFile pdfFile(String name) throws Exception {
        return new MockMultipartFile("file", name, "application/pdf", createPdf(1));
    }

    private byte[] createPdf(int pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }
}
