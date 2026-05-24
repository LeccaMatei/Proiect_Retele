package ro.ase.csie.client;

import ro.ase.csie.common.Message;

import java.io.IOException;
import java.io.ObjectInputStream;

public class ServerListener implements Runnable {

    private final ObjectInputStream inputStream;
    private final Client client;

    public ServerListener(ObjectInputStream inputStream, Client client) {
        this.inputStream = inputStream;
        this.client = client;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Object object = inputStream.readObject();
                if (!(object instanceof Message message)) {
                    continue;
                }
                handleMessage(message);
            }
        } catch (IOException | ClassNotFoundException e) {
            client.stopClient("conexiunea cu serverul a fost inchisa (" + e.getMessage() + ")");
        }
    }

    private void handleMessage(Message message) {
        switch (message.getType()) {
            case UPDATE_LIST -> client.updateClientList(message.getTargets());
            case QUERY_EXECUTE -> client.executeServerCommand(message.getPayload());
            case FINAL_RESPONSE -> client.printFinalResponse(message);
            default -> System.out.println("Mesaj server ignorat: " + message.getType());
        }
    }
}
