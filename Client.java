import java.io.*;
import java.net.*;

/**
 * Client.java - The program each user runs to connect to TerminalTalk.
 *
 * When you run this, it connects to the server and does two things
 * at the same time:
 *   1. A background thread that constantly listens for messages
 *      coming FROM the server (like other people's chat messages)
 *      and prints them on your screen.
 *   2. The main thread reads whatever you type on your keyboard
 *      and sends it TO the server.
 *
 * This two-thread setup is necessary because reading from the keyboard
 * and reading from the network are both "blocking" operations —
 * they freeze the program until something happens. Without two threads,
 * you wouldn't be able to type while also receiving messages.
 */
public class Client {

    // change this to the server's IP address if you are running
    // the server on a different computer on your network
    private static final String SERVER_ADDRESS = "localhost";
    private static final int SERVER_PORT = 8080;

    public static void main(String[] args) {

        System.out.println("Connecting to TerminalTalk server...");

        try (Socket socket = new Socket(SERVER_ADDRESS, SERVER_PORT)) {

            System.out.println("Connected! You can start chatting.\n");

            // set up streams to talk to the server
            BufferedReader fromServer = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
            PrintWriter toServer = new PrintWriter(
                    socket.getOutputStream(), true);
            BufferedReader keyboard = new BufferedReader(
                    new InputStreamReader(System.in));

            // --- Thread 1: Listening for messages from the server ---
            // this runs in the background so we can receive messages
            // even while we are busy typing our own message
            Thread listenerThread = new Thread(() -> {
                try {
                    String serverMessage;
                    while ((serverMessage = fromServer.readLine()) != null) {
                        System.out.println(serverMessage);
                    }
                } catch (IOException e) {
                    // this happens when the server shuts down or
                    // we get disconnected
                    System.out.println("\nDisconnected from the server.");
                }
            });

            // mark it as a daemon thread so it automatically stops
            // when the main thread exits (when the user types /quit)
            listenerThread.setDaemon(true);
            listenerThread.start();

            // --- Thread 2 (Main Thread): Reading keyboard input ---
            // whatever the user types gets sent straight to the server
            String userInput;
            System.out.print("> ");
            while ((userInput = keyboard.readLine()) != null) {
                toServer.println(userInput);
                System.out.print("> ");

                // if the user typed /quit, we should stop the client too
                if (userInput.equalsIgnoreCase("/quit")) {
                    break;
                }
            }

        } catch (ConnectException e) {
            // this specific error means no server was found
            System.out.println("Could not connect to the server.");
            System.out.println("Make sure the server is running first!");
            System.out.println("  -> Run: java Server");

        } catch (IOException e) {
            System.out.println("Error: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("Client closed. Bye!");
    }
}
