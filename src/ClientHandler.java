import java.io.*;
import java.net.Socket;
import java.sql.Connection;

public class ClientHandler implements Runnable {
    private Socket socket;
    private CommandProcessor processor;

    public ClientHandler(Socket socket, Connection dbConnection) {
        this.socket = socket;
        this.processor = new CommandProcessor(dbConnection);
    }

    @Override
    public void run() {
        try (
                ObjectInputStream input = new ObjectInputStream(socket.getInputStream());
                ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream())
        ) {
            Object authObj = input.readObject();

            if (authObj instanceof AuthRequest) {
                AuthResponse authResponse = processor.authenticate((AuthRequest) authObj);
                output.writeObject(authResponse);
                output.flush();

                if (authResponse.isSuccess()) {
                    while (!socket.isClosed()) {
                        try {
                            Object commandObj = input.readObject();
                            if (commandObj instanceof Command) {
                                Object response = processor.processCommand((Command) commandObj);
                                output.writeObject(response);
                                output.flush();
                            } else if ("EXIT".equals(commandObj)) {
                                break;
                            }
                        } catch (EOFException e) {
                            break;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Ошибка обработки клиента: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException e) { }
        }
    }
}