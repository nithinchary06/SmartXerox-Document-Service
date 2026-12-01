package com.smartxerox.document.scanner;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class ClamAvScannerTest {
    @Test
    void sendsInstreamProtocolAndReturnsClean() throws Exception {
        byte[] payload = new byte[5000];
        for (int i = 0; i < payload.length; i++) payload[i] = (byte) (i % 251);
        assertEquals(ScanResult.CLEAN, scanAgainstFakeClam(payload, "stream: OK\n"));
    }

    @Test
    void returnsInfectedWhenClamAvReportsFound() throws Exception {
        assertEquals(ScanResult.INFECTED, scanAgainstFakeClam("infected-test".getBytes(StandardCharsets.UTF_8),
                "stream: Test.Malware FOUND\n"));
    }

    @Test
    void scannerConnectionFailureIsFailClosed() throws Exception {
        int port;
        try (ServerSocket server = new ServerSocket(0)) { port = server.getLocalPort(); }
        ClamAvScanner scanner = new ClamAvScanner("127.0.0.1", port, 500);
        assertThrows(ScannerUnavailableException.class, () -> scanner.scan(new byte[]{1, 2, 3}));
    }

    private ScanResult scanAgainstFakeClam(byte[] payload, String response) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            AtomicReference<Throwable> serverFailure = new AtomicReference<>();
            AtomicReference<byte[]> received = new AtomicReference<>();
            Thread worker = new Thread(() -> {
                try (Socket socket = server.accept();
                     DataInputStream in = new DataInputStream(socket.getInputStream());
                     DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {
                    ByteArrayOutputStream command = new ByteArrayOutputStream();
                    int value;
                    while ((value = in.read()) != 0) command.write(value);
                    assertEquals("zINSTREAM", command.toString(StandardCharsets.US_ASCII));
                    ByteArrayOutputStream data = new ByteArrayOutputStream();
                    while (true) {
                        int chunkLength = in.readInt();
                        if (chunkLength == 0) break;
                        byte[] chunk = new byte[chunkLength];
                        in.readFully(chunk);
                        data.write(chunk);
                    }
                    received.set(data.toByteArray());
                    out.write(response.getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                } catch (Throwable t) { serverFailure.set(t); }
            });
            worker.start();
            ScanResult result = new ClamAvScanner("127.0.0.1", server.getLocalPort(), 2000).scan(payload);
            worker.join(3000);
            assertFalse(worker.isAlive(), "fake ClamAV server thread should finish");
            if (serverFailure.get() != null) throw new AssertionError("fake ClamAV server failed", serverFailure.get());
            assertArrayEquals(payload, received.get());
            return result;
        }
    }
}
