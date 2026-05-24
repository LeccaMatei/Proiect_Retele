package ro.ase.csie.server;

import ro.ase.csie.common.Message;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Server {

    public static final int PORT = 8500;
    private static final long CLIENT_QUERY_TIMEOUT_SECONDS = 5;

    private final ConcurrentHashMap<String, ClientHandler> activeClients = new ConcurrentHashMap<>();
    private final ExecutorService clientPool = Executors.newCachedThreadPool();
    private final ExecutorService queryPool = Executors.newCachedThreadPool();

    public static void main(String[] args) {
        new Server().start();
    }

    public void start() {
        System.out.println("Server pornit pe portul " + PORT);
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (!Thread.currentThread().isInterrupted()) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, this);
                clientPool.submit(handler);
            }
        } catch (IOException e) {
            System.err.println("Eroare server: " + e.getMessage());
        } finally {
            shutdownExecutors();
        }
    }

    public boolean registerClient(String clientName, ClientHandler handler) {
        ClientHandler previous = activeClients.putIfAbsent(clientName, handler);
        if (previous != null) {
            return false;
        }

        System.out.println("Client conectat: " + clientName + " (" + handler.getClientIp() + ")");
        broadcastClientList();
        return true;
    }

    public void removeClient(String clientName) {
        if (clientName == null) {
            return;
        }

        ClientHandler removed = activeClients.remove(clientName);
        if (removed != null) {
            System.out.println("Client deconectat: " + clientName);
            broadcastClientList();
        }
    }

    public void submitQueryRequest(ClientHandler requester, Message request) {
        queryPool.submit(() -> handleQueryRequest(requester, request));
    }

    private void handleQueryRequest(ClientHandler requester, Message request) {
        List<String> targets = normalizeTargets(request.getTargets());
        Map<String, String> aggregatedResults = new LinkedHashMap<>();

        for (String targetName : targets) {
            ClientHandler targetHandler = activeClients.get(targetName);
            if (targetHandler == null) {
                aggregatedResults.put(targetName, "EROARE: client indisponibil sau deconectat.");
                continue;
            }

            try {
                String result = targetHandler.executeRemoteCommand(
                        request.getPayload(),
                        request.getSenderName(),
                        CLIENT_QUERY_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS
                );
                aggregatedResults.put(targetName, result);
            } catch (Exception e) {
                aggregatedResults.put(targetName, "EROARE: " + e.getMessage());
            }
        }

        Message response = Message.of(
                Message.Type.FINAL_RESPONSE,
                "SERVER",
                "127.0.0.1",
                "Rezultate agregate pentru comanda: " + request.getPayload()
        );
        response.setAggregatedResults(aggregatedResults);
        requester.sendMessage(response);
    }

    private List<String> normalizeTargets(List<String> requestedTargets) {
        if (requestedTargets == null || requestedTargets.isEmpty()) {
            return new ArrayList<>(activeClients.keySet());
        }
        return requestedTargets.stream()
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();
    }

    private void broadcastClientList() {
        List<String> clientNames = new ArrayList<>(activeClients.keySet());
        clientNames.sort(String::compareToIgnoreCase);

        Message update = Message.of(Message.Type.UPDATE_LIST, "SERVER", "127.0.0.1", "Lista clienti actualizata");
        update.setTargets(clientNames);

        activeClients.values().forEach(handler -> handler.sendMessage(update));
    }

    private void shutdownExecutors() {
        clientPool.shutdownNow();
        queryPool.shutdownNow();
    }
}
