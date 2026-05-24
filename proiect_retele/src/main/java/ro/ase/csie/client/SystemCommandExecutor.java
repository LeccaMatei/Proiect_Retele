package ro.ase.csie.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;


public final class SystemCommandExecutor {

    private static final long PROCESS_TIMEOUT_SECONDS = 4;

    private SystemCommandExecutor() {
    }

    public static String execute(String command) {
        List<String> systemCommand = switch (command) {
            case "get-cpu" -> List.of("uptime");
            case "get-disk" -> List.of("df", "-h");
            default -> null;
        };

        if (systemCommand == null) {
            return "EROARE: comanda nepermisa. Sunt acceptate doar get-cpu si get-disk.";
        }

        ProcessBuilder processBuilder = new ProcessBuilder(systemCommand);
        processBuilder.redirectErrorStream(true);

        try {
            Process process = processBuilder.start();
            boolean finished = process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return "EROARE: executia comenzii a depasit " + PROCESS_TIMEOUT_SECONDS + " secunde.";
            }

            String output = readProcessOutput(process);
            if (process.exitValue() != 0) {
                return "EROARE: comanda a returnat codul " + process.exitValue() + "\n" + output;
            }
            return output.isBlank() ? "(comanda nu a produs output)" : output;
        } catch (IOException e) {
            return "EROARE: comanda nu poate fi executata pe acest sistem: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "EROARE: executia comenzii a fost intrerupta.";
        }
    }

    private static String readProcessOutput(Process process) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append(System.lineSeparator());
            }
        }
        return builder.toString().trim();
    }
}
