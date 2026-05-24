package ro.ase.csie.client;

import ro.ase.csie.common.Message;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketException;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CopyOnWriteArrayList;

public class Client {

    private static final String DEFAULT_SERVER_HOST = "localhost";
    private static final int DEFAULT_SERVER_PORT = 8500;

    private final CopyOnWriteArrayList<String> knownClients = new CopyOnWriteArrayList<>();
    private final Scanner scanner = new Scanner(System.in);
    private ObjectOutputStream outputStream;
    private String name;
    private String localIp;
    private volatile boolean running = true;

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : DEFAULT_SERVER_HOST;
        int port = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_SERVER_PORT;
        new Client().start(host, port);
    }

    public void start(String host, int port) {
        System.out.print("Introdu numele clientului: ");
        name = scanner.nextLine().trim();
        localIp = detectLocalIp();

        try (Socket socket = new Socket(host, port)) {
            outputStream = new ObjectOutputStream(socket.getOutputStream());
            outputStream.flush();
            ObjectInputStream inputStream = new ObjectInputStream(socket.getInputStream());

            sendMessage(Message.of(Message.Type.REGISTER, name, localIp, "Conectare client"));

            Thread listenerThread = new Thread(
                    new ServerListener(inputStream, this),
                    "server-listener-" + name
            );
            listenerThread.setDaemon(true);
            listenerThread.start();

            showMenuLoop();
        } catch (IOException e) {
            System.err.println("Nu se poate conecta la server: " + e.getMessage());
        } finally {
            running = false;
        }
    }

    private void showMenuLoop() {
        while (running) {
            System.out.println();
            System.out.println("===== Meniu Operator =====");
            System.out.println("1. Vezi lista de clienti");
            System.out.println("2. Trimite o comanda catre toti clientii");
            System.out.println("3. Trimite o comanda catre anumiti clienti");
            System.out.println("4. Deconectare");
            System.out.print("Alege optiunea: ");

            String option = scanner.nextLine().trim();
            switch (option) {
                case "1" -> printKnownClients();
                case "2" -> sendCommandToAll();
                case "3" -> sendCommandToSelectedClients();
                case "4" -> disconnect();
                default -> System.out.println("Optiune invalida.");
            }
        }
    }

    private void printKnownClients() {
        if (knownClients.isEmpty()) {
            System.out.println("Nu exista clienti conectati.");
            return;
        }
        System.out.println("Clienti activi:");
        knownClients.forEach(client -> System.out.println(" - " + client));
    }

    private void sendCommandToAll() {
        String command = readAllowedCommand();
        if (command == null) {
            return;
        }

        Message message = Message.of(Message.Type.QUERY_REQUEST, name, localIp, command);
        sendMessage(message);
        System.out.println("Cerere trimisa catre toti clientii activi.");
    }

    private void sendCommandToSelectedClients() {
        String command = readAllowedCommand();
        if (command == null) {
            return;
        }

        System.out.print("Introdu numele clientilor, separate prin virgula: ");
        List<String> targets = Arrays.stream(scanner.nextLine().split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();

        Message message = Message.of(Message.Type.QUERY_REQUEST, name, localIp, command);
        message.setTargets(targets);
        sendMessage(message);
        System.out.println("Cerere trimisa catre: " + targets);
    }

    private String readAllowedCommand() {
        System.out.print("Comanda permisa (get-cpu/get-disk): ");
        String command = scanner.nextLine().trim();
        if (!command.equals("get-cpu") && !command.equals("get-disk")) {
            System.out.println("Comanda nepermisa. Sunt acceptate doar get-cpu si get-disk.");
            return null;
        }
        return command;
    }

    private void disconnect() {
        sendMessage(Message.of(Message.Type.DISCONNECT, name, localIp, "Deconectare"));
        running = false;
        System.out.println("Client deconectat.");
    }

    public void updateClientList(List<String> clients) {
        knownClients.clear();
        if (clients != null) {
            knownClients.addAll(clients);
        }
        System.out.println();
        System.out.println("[UPDATE] Lista clientilor a fost actualizata: " + knownClients);
    }

    public void executeServerCommand(String command) {
        String result = SystemCommandExecutor.execute(command);
        Message response = Message.of(Message.Type.QUERY_RESPONSE, name, localIp, result);
        sendMessage(response);
    }

    public void printFinalResponse(Message message) {
        System.out.println();
        System.out.println("===== Raspuns final server =====");
        System.out.println(message.getPayload());
        if (message.getAggregatedResults() == null || message.getAggregatedResults().isEmpty()) {
            return;
        }
        message.getAggregatedResults().forEach((client, result) -> {
            System.out.println();
            System.out.println("[" + client + "]");
            System.out.println(result);
        });
    }

    public void stopClient(String reason) {
        running = false;
        System.out.println("Client oprit: " + reason);
    }

    private void sendMessage(Message message) {
        try {
            synchronized (this) {
                outputStream.writeObject(message);
                outputStream.flush();
                outputStream.reset();
            }
        } catch (IOException e) {
            running = false;
            System.err.println("Eroare la trimiterea mesajului: " + e.getMessage());
        }
    }

    private String detectLocalIp() {
        try {
            return NetworkInterface.networkInterfaces()
                    .filter(networkInterface -> {
                        try {
                            return networkInterface.isUp() && !networkInterface.isLoopback();
                        } catch (SocketException e) {
                            return false;
                        }
                    })
                    .flatMap(NetworkInterface::inetAddresses)
                    .filter(address -> address instanceof Inet4Address)
                    .findFirst()
                    .map(Object::toString)
                    .map(value -> value.replace("/", ""))
                    .orElse("127.0.0.1");
        } catch (SocketException e) {
            return "127.0.0.1";
        }
    }
}
