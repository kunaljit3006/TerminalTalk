import java.io.*;
import java.net.*;
import java.util.*;

/**
 * ClientHandler.java - The bridge between the server and a single user.
 *
 * Every time a new person connects to the server, a new ClientHandler
 * is created just for them and runs on its own separate thread.
 *
 * This class does three main things:
 *   1. Asks the user for a unique username when they first join.
 *   2. Listens for any messages the user types.
 *   3. Figures out what to do with those messages:
 *      - Regular text? Broadcast it to everyone.
 *      - Starts with /msg? Send a private message.
 *      - /users? Show who is online.
 *      - /quit? Disconnect them cleanly.
 */
public class ClientHandler implements Runnable {

    private Socket socket;
    private BufferedReader inputFromClient;
    private PrintWriter outputToClient;
    private String username;
    private Map<String, ClientHandler> activeUsers;

    public ClientHandler(Socket socket, Map<String, ClientHandler> activeUsers) {
        this.socket = socket;
        this.activeUsers = activeUsers;
    }

    @Override
    public void run() {
        try {
            // set up input and output streams for this client's connection
            inputFromClient = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
            outputToClient = new PrintWriter(socket.getOutputStream(), true);

            // --- Step 1: Ask for a username ---
            // we keep asking until they give us a name that isn't already taken
            while (true) {
                outputToClient.println("Welcome to TerminalTalk!");
                outputToClient.println("Enter your username: ");

                username = inputFromClient.readLine();

                // if the connection dropped before they typed anything
                if (username == null || username.trim().isEmpty()) {
                    outputToClient.println("Username cannot be empty. Try again.");
                    continue;
                }

                username = username.trim();

                // check if someone else already has this name
                if (activeUsers.containsKey(username)) {
                    outputToClient.println("Sorry, '" + username + "' is already taken. Pick another one.");
                } else {
                    // name is available, register them
                    activeUsers.put(username, this);
                    break;
                }
            }

            // let the new user know they are in
            outputToClient.println("\nHey " + username + "! You are now connected.");
            outputToClient.println("Type a message to chat, or use these commands:");
            outputToClient.println("  /msg [username] [message]  - send a private message");
            outputToClient.println("  /users                     - see who is online");
            outputToClient.println("  /quit                      - leave the chat");
            outputToClient.println("--------------------------------------------------");

            // announce to everyone else that a new user has joined
            System.out.println("[SERVER] " + username + " has joined the chat.");
            Server.broadcastMessage("[" + username + " has joined the chat]", username);

            // --- Step 2: Listen for messages ---
            // this loop keeps running until the user disconnects
            String message;
            while ((message = inputFromClient.readLine()) != null) {

                // skip empty messages (user just pressed Enter)
                if (message.trim().isEmpty()) {
                    continue;
                }

                // check if it is a command (starts with /)
                if (message.startsWith("/")) {
                    handleCommand(message);
                } else {
                    // it is a regular message, broadcast it to everyone
                    String formattedMessage = username + ": " + message;
                    System.out.println("[CHAT] " + formattedMessage);
                    Server.broadcastMessage(formattedMessage, username);
                }
            }

        } catch (IOException e) {
            // this usually means the user closed their terminal suddenly
            System.out.println("[SERVER] Connection lost with " + username);

        } finally {
            // --- Step 3: Clean up when the user leaves ---
            disconnect();
        }
    }

    /**
     * Handles any message that starts with a forward slash (/).
     * These are special commands, not regular chat messages.
     */
    private void handleCommand(String input) {

        if (input.equalsIgnoreCase("/quit")) {
            // user wants to leave
            outputToClient.println("Goodbye, " + username + "! See you next time.");
            disconnect();

        } else if (input.equalsIgnoreCase("/users")) {
            // user wants to see who is online
            outputToClient.println("\n--- Online Users ---");
            for (String name : Server.getOnlineUsers()) {
                // put a little arrow next to the current user's own name
                if (name.equals(username)) {
                    outputToClient.println("  > " + name + " (you)");
                } else {
                    outputToClient.println("  > " + name);
                }
            }
            outputToClient.println("--------------------\n");

        } else if (input.startsWith("/msg ")) {
            // user wants to send a private message
            // expected format: /msg [username] [message]
            handlePrivateMessage(input);

        } else {
            // unrecognized command
            outputToClient.println("Unknown command: " + input);
            outputToClient.println("Available commands: /msg, /users, /quit");
        }
    }

    /**
     * Parses and sends a private message.
     * Format: /msg [targetUsername] [the actual message]
     */
    private void handlePrivateMessage(String input) {
        // remove the "/msg " part and split the rest
        String remaining = input.substring(5).trim();

        // find the first space to separate the target username from the message
        int spaceIndex = remaining.indexOf(' ');

        if (spaceIndex == -1) {
            outputToClient.println("Usage: /msg [username] [your message]");
            return;
        }

        String targetUser = remaining.substring(0, spaceIndex);
        String privateMessage = remaining.substring(spaceIndex + 1);

        if (targetUser.equals(username)) {
            outputToClient.println("You can't send a private message to yourself!");
            return;
        }

        // try to deliver the message
        String formattedMessage = "[Private from " + username + "]: " + privateMessage;
        boolean delivered = Server.sendPrivateMessage(targetUser, formattedMessage);

        if (delivered) {
            outputToClient.println("[Private to " + targetUser + "]: " + privateMessage);
            System.out.println("[PM] " + username + " -> " + targetUser + ": " + privateMessage);
        } else {
            outputToClient.println("User '" + targetUser + "' is not online.");
        }
    }

    /**
     * Sends a text message to this specific client.
     * Other parts of the code (like Server.broadcastMessage) call this
     * method to push messages into this user's terminal.
     */
    public void sendMessage(String message) {
        outputToClient.println(message);
    }

    /**
     * Cleans up everything when a user leaves.
     * Removes them from the active users list, announces their departure,
     * and closes the socket connection.
     */
    private void disconnect() {
        // only do this if the user was actually registered
        if (username != null && activeUsers.containsKey(username)) {
            activeUsers.remove(username);
            System.out.println("[SERVER] " + username + " has left the chat.");
            Server.broadcastMessage("[" + username + " has left the chat]", username);
        }

        try {
            socket.close();
        } catch (IOException e) {
            // not much we can do here, the connection is already gone
        }
    }
}
