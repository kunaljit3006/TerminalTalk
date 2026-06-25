import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Server.java - The heart of TerminalTalk.
 *
 * This is the central server that all users connect to.
 * It listens on a specific port (8080 by default), and every time
 * a new user joins, it hands them off to a ClientHandler thread.
 *
 * We use a ConcurrentHashMap to keep track of who is online,
 * because multiple threads might add or remove users at the same time.
 * A regular HashMap would break in that situation.
 */
public class Server {

    // the port number our server will listen on
    private static final int PORT = 8080;

    // this map stores every active user: username -> their handler object
    // ConcurrentHashMap is thread-safe, so we don't have to worry about
    // two threads modifying this map at the exact same time
    private static Map<String, ClientHandler> activeUsers = new ConcurrentHashMap<>();

    public static void main(String[] args) {

        System.out.println("===========================================");
        System.out.println("   TerminalTalk Server is starting up...");
        System.out.println("===========================================");

        // a thread pool that reuses threads instead of creating a brand new one
        // for every single connection. this is more efficient and prevents
        // the server from crashing if too many people join at once.
        ExecutorService threadPool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            System.out.println("[SERVER] Listening on port " + PORT + "...");
            System.out.println("[SERVER] Waiting for users to connect.\n");

            // this loop runs forever, constantly accepting new connections
            while (true) {
                // .accept() blocks here until someone connects
                Socket clientSocket = serverSocket.accept();

                System.out.println("[SERVER] New connection from: "
                        + clientSocket.getInetAddress().getHostAddress());

                // create a handler for this new client and run it on a thread
                ClientHandler handler = new ClientHandler(clientSocket, activeUsers);
                threadPool.execute(handler);
            }

        } catch (IOException e) {
            System.out.println("[SERVER] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Sends a message to every single user currently online.
     * This is used for announcements like "UserX has joined!" or
     * when someone sends a regular chat message.
     *
     * @param message    the text to broadcast
     * @param exclude    the username to skip (usually the sender)
     */
    public static void broadcastMessage(String message, String exclude) {
        for (Map.Entry<String, ClientHandler> entry : activeUsers.entrySet()) {
            // don't send the message back to the person who sent it
            if (!entry.getKey().equals(exclude)) {
                entry.getValue().sendMessage(message);
            }
        }
    }

    /**
     * Sends a private message to one specific user.
     * Returns true if the user was found, false otherwise.
     */
    public static boolean sendPrivateMessage(String targetUser, String message) {
        ClientHandler target = activeUsers.get(targetUser);
        if (target != null) {
            target.sendMessage(message);
            return true;
        }
        return false;
    }

    /**
     * Returns a list of all usernames that are currently connected.
     */
    public static Set<String> getOnlineUsers() {
        return activeUsers.keySet();
    }
}
