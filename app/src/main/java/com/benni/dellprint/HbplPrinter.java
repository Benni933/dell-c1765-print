package com.benni.dellprint;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

public final class HbplPrinter {
    private static final int PORT = 9100;
    private static final int CONNECT_TIMEOUT_MS = 10000;

    private HbplPrinter() {
    }

    public static void send(String host, byte[] job) throws IOException {
        if (host.isEmpty() || host.contains("://") || host.contains("/") || host.contains(" ")) {
            throw new IOException("Ungültige Druckeradresse");
        }
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, PORT), CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(CONNECT_TIMEOUT_MS);
            OutputStream output = socket.getOutputStream();
            output.write(job);
            output.flush();
            socket.shutdownOutput();
        } finally {
            socket.close();
        }
    }
}
