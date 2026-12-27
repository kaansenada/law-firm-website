package tr.av.lawfirm.websupport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

// WHY: a raw socket, because broken answers (dropped, cut off, stalled) are what is under test.
public class StubContactService implements AutoCloseable {

    public record Received(String head, String body) {
    }

    public final List<Received> received = new CopyOnWriteArrayList<>();

    private final ServerSocket listener = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    private final List<Socket> open = new CopyOnWriteArrayList<>();
    private volatile String reply = "";
    private volatile boolean keepOpen;

    public StubContactService() throws IOException {
        Thread.ofVirtual().start(this::accept);
    }

    public String url() {
        return "http://127.0.0.1:" + listener.getLocalPort();
    }

    public void answer(int status, String headers, String body) {
        answerRaw("HTTP/1.1 " + status + " X\r\n" + headers + "Content-Length: "
                + body.getBytes(StandardCharsets.UTF_8).length + "\r\nConnection: close\r\n\r\n" + body, false);
    }

    // WHY: an empty reply drops the connection once the request is read; keepOpen leaves the client waiting.
    public void answerRaw(String raw, boolean stayOpen) {
        received.clear();
        reply = raw;
        keepOpen = stayOpen;
    }

    private void accept() {
        while (!listener.isClosed()) {
            try {
                Socket client = listener.accept();
                open.add(client);
                Thread.ofVirtual().start(() -> serve(client));
            } catch (IOException ex) {
                return;
            }
        }
    }

    private void serve(Socket client) {
        try {
            InputStream in = client.getInputStream();
            String head = readHead(in);
            int length = head.toLowerCase(Locale.ROOT).lines()
                    .filter(line -> line.startsWith("content-length:"))
                    .mapToInt(line -> Integer.parseInt(line.substring(15).strip()))
                    .findFirst().orElse(0);
            received.add(new Received(head, new String(in.readNBytes(length), StandardCharsets.UTF_8)));
            client.getOutputStream().write(reply.getBytes(StandardCharsets.UTF_8));
            client.getOutputStream().flush();
            if (!keepOpen) {
                client.close();
            }
        } catch (IOException ex) {
            // WHY: the client may close first; what was received is already recorded.
            open.remove(client);
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        while (!head.toString(StandardCharsets.US_ASCII).endsWith("\r\n\r\n")) {
            int next = in.read();
            if (next < 0) {
                throw new IOException("closed before the headers ended");
            }
            head.write(next);
        }
        return head.toString(StandardCharsets.US_ASCII);
    }

    @Override
    public void close() throws IOException {
        listener.close();
        for (Socket client : open) {
            client.close();
        }
    }
}
