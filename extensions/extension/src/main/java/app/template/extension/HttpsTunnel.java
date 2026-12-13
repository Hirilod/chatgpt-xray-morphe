package app.template.extension;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

final class HttpsTunnel {
    static boolean useXray(boolean profileExists, boolean stopped) {
        return profileExists && !stopped;
    }

    static boolean open(InputStream client, OutputStream reply, Socket upstream, int port,
                        byte[] auth, Set<String> allowed) throws IOException {
        ByteArrayOutputStream headers = new ByteArrayOutputStream();
        int tail = 0;
        do {
            int next = client.read();
            if (next < 0 || headers.size() >= 65536) throw new IOException("Invalid CONNECT headers");
            headers.write(next);
            tail = (tail << 8) | next;
        } while (tail != 0x0d0a0d0a);
        byte[] request = headers.toByteArray();
        String first = new String(request, StandardCharsets.US_ASCII).split("\r\n", 2)[0];
        if (!first.matches("CONNECT [a-zA-Z0-9._-]{1,253}:443 HTTP/1[.][01]")) throw new IOException("Invalid destination");
        String host = first.substring(8, first.indexOf(':')).toLowerCase(Locale.ROOT);
        if (allowed != null && !allowed.contains(host)) {
            reply.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\nContent-Length: 0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            return false;
        }
        if (port == -1) {
            upstream.connect(new InetSocketAddress(host, 443), 12000);
            reply.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        } else {
            upstream.connect(new InetSocketAddress("127.0.0.1", port), 3000);
            OutputStream output = upstream.getOutputStream();
            output.write(request, 0, request.length - 2);
            output.write(auth);
            output.flush();
        }
        return true;
    }

    static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[16384];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
    }
}
