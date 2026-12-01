package com.smartxerox.document.scanner;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

@Component
public class ClamAvScanner implements MalwareScanner {
    private final String host;
    private final int port;
    private final int timeoutMs;

    public ClamAvScanner(@Value("${smartxerox.clamav.host:localhost}") String host,
                         @Value("${smartxerox.clamav.port:3310}") int port,
                         @Value("${smartxerox.clamav.timeout-ms:10000}") int timeoutMs) {
        this.host = host;
        this.port = port;
        this.timeoutMs = timeoutMs;
    }

    @Override
    public ScanResult scan(byte[] content) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\\0".getBytes(StandardCharsets.US_ASCII));
            int offset = 0;
            while (offset < content.length) {
                int chunk = Math.min(2048, content.length - offset);
                out.writeInt(chunk);
                out.write(content, offset, chunk);
                offset += chunk;
            }
            out.writeInt(0);
            out.flush();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            try (InputStream in = socket.getInputStream()) {
                byte[] buffer = new byte[256];
                int count;
                while ((count = in.read(buffer)) != -1) response.write(buffer, 0, count);
            }
            String message = response.toString(StandardCharsets.UTF_8).trim();
            if (message.endsWith("OK")) return ScanResult.CLEAN;
            if (message.contains("FOUND")) return ScanResult.INFECTED;
            throw new IllegalStateException("Unexpected ClamAV response");
        } catch (Exception e) {
            throw new ScannerUnavailableException("Malware scanner is unavailable or returned an invalid response", e);
        }
    }
}
