package ro.ase.csie.server;

import ro.ase.csie.common.Message;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final Server server;
    private final LinkedBlockingQueue<Message> pendingResponses = new LinkedBlockingQueue<>();
    private final Object queryLock = new Object();

    private ObjectOutputStream outputStream;
    private ObjectInputStream inputStream;
    private volatile String clientName;
    private volatile String clientIp;
    private volatile boolean running = true;
    private volatile boolean registered = false;

    public ClientHandler(Socket socket, Server server) {
        this.socket = socket;
        this.server = server;
        this.clientIp = socket.getInetAddress().getHostAddress();
    }

    @Override
    public void run() {
        try {
            outputStream = new ObjectOutputStream(socket.getOutputStream());
            outputStream.flush();
            inputStream = new ObjectInputStream(socket.getInputStream());

            while (running) {
                Object object = inputStream.readObject();
                if (!(object instanceof Message message)) {
                    continue;
                }
                handleMessage(message);
            }
        } catch (EOFException e) {
            System.out.println("Conexiune inchisa de client: " + clientName);
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Eroare handler client " + clientName + ": " + e.getMessage());
        } finally {
            close();
            if (registered) {
                server.removeClient(clientName);
            }
        }
    }

    private void handleMessage(Message message) {
        switch (message.getType()) {
            case REGISTER -> handleRegister(message);
            case QUERY_REQUEST -> server.submitQueryRequest(this, message);
            case QUERY_RESPONSE -> pendingResponses.offer(message);
            case DISCONNECT -> running = false;
            default -> System.out.println("Mesaj ignorat de server: " + message.getType());
        }
    }

    private void handleRegister(Message message) {
        String requestedName = Objects.requireNonNullElse(message.getSenderName(), "").trim();
        if (requestedName.isBlank()) {
            sendFinalError("Numele clientului nu poate fi gol.");
            running = false;
            return;
        }

        this.clientName = requestedName;
        this.clientIp = message.getSenderIp() == null || message.getSenderIp().isBlank()
                ? socket.getInetAddress().getHostAddress()
                : message.getSenderIp();

        boolean registered = server.registerClient(clientName, this);
        if (!registered) {
            sendFinalError("Numele '" + clientName + "' este deja folosit. Reporneste clientul cu alt nume.");
            running = false;
        } else {
            this.registered = true;
        }
    }

    public String executeRemoteCommand(String command, String requesterName, long timeout, TimeUnit unit)
            throws IOException, InterruptedException, TimeoutException {
        synchronized (queryLock) {
            pendingResponses.clear();

            Message execute = Message.of(Message.Type.QUERY_EXECUTE, requesterName, "SERVER", command);
            sendMessageOrThrow(execute);

            Message response = pendingResponses.poll(timeout, unit);
            if (response == null) {
                throw new TimeoutException("timeout dupa " + unit.toSeconds(timeout) + " secunde.");
            }
            return response.getPayload();
        }
    }

    public void sendMessage(Message message) {
        try {
            sendMessageOrThrow(message);
        } catch (IOException e) {
            System.err.println("Nu s-a putut trimite mesaj catre " + clientName + ": " + e.getMessage());
            running = false;
        }
    }

    private void sendMessageOrThrow(Message message) throws IOException {
        synchronized (this) {
            outputStream.writeObject(message);
            outputStream.flush();
            outputStream.reset();
        }
    }

    private void sendFinalError(String error) {
        Message message = Message.of(Message.Type.FINAL_RESPONSE, "SERVER", "127.0.0.1", error);
        sendMessage(message);
    }

    public String getClientIp() {
        return clientIp;
    }

    private void close() {
        running = false;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
