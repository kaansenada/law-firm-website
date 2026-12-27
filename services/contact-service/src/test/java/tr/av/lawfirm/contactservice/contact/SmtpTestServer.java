package tr.av.lawfirm.contactservice.contact;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

class SmtpTestServer implements AutoCloseable {

    static final String HANG_UP = "";
    static final String BODY_START = "BODY_START";
    static final String BODY_END = ".";

    private final ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
    private final String failingStep;
    private final String failingReply;

    SmtpTestServer(String failingStep, String failingReply) throws IOException {
        this.failingStep = failingStep;
        this.failingReply = failingReply;
        Thread.ofVirtual().start(this::serveOneClient);
    }

    String host() {
        return listener.getInetAddress().getHostAddress();
    }

    int port() {
        return listener.getLocalPort();
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }

    private void serveOneClient() {
        try (Socket client = listener.accept();
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))) {
            boolean open = reply(client, "220 test");
            while (open) {
                String line = in.readLine();
                open = line != null && answer(client, in, line.split("[ :]")[0]);
            }
            // WHY: a full close can reset the connection on the client's next write, which hides the clean end of stream under test.
            client.shutdownOutput();
            in.lines().forEach(ignored -> { });
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private boolean answer(Socket client, BufferedReader in, String command) throws IOException {
        if (!command.equals("DATA") || failingStep.equals("DATA")) {
            return reply(client, replyTo(command));
        }
        reply(client, "354 go ahead");
        if (failingStep.equals(BODY_START)) {
            return reply(client, failingReply);
        }
        String line = in.readLine();
        while (line != null && !line.equals(BODY_END)) {
            line = in.readLine();
        }
        return reply(client, replyTo(BODY_END));
    }

    private String replyTo(String step) {
        return step.equals(failingStep) ? failingReply : "250 OK";
    }

    private static boolean reply(Socket client, String reply) throws IOException {
        if (reply.equals(HANG_UP)) {
            return false;
        }
        client.getOutputStream().write((reply + "\r\n").getBytes(StandardCharsets.US_ASCII));
        return true;
    }
}
