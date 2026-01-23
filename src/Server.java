package src;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;

/**
 *  Multi-threaded TLS chat server
 *  - Certificates and keystores are generated automatically at runtime
 *  - Handles multiple clients using threads
 */
class Server {
    // Thread-safe list to hold all connected clients
    public static final List<ClientHandler> clients = Collections.synchronizedList(new ArrayList<>());

    // Server running flag
    private static volatile boolean running = true;

    // SSL server socket in use
    private static SSLServerSocket serverSocket;

    // First client to connect becomes host
    private static ClientHandler hostClient;

    /**
     * Main method entry point
     * @param args optional argument for server port.
     */
    public static void main(String[] args) {
        int port = 2000; // default port

        if (args.length > 0) port = Integer.parseInt(args[0]); // Allow port override

        try {
            // Creating SSLContext using TLSContext helper class
            SSLContext ctx = TLSContext.serverContext();

            // Create server socket from SSLContext
            SSLServerSocketFactory factory = ctx.getServerSocketFactory();
            serverSocket = (SSLServerSocket) factory.createServerSocket(port);

            // Removes client auth requirement
            serverSocket.setNeedClientAuth(false);

            // Restricts TLS version to 1.3
            serverSocket.setEnabledProtocols(new String[] {"TLSv1.3"});

            // Restrics ciphers suites for security (AES)
            serverSocket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});
            
            // Prints server info (host and port)
            String host = InetAddress.getLocalHost().getHostName();
            System.out.println("Server started at " + host + ":" + port);

            // Accepts clients in loop
            while (running) {
                SSLSocket clientSocket = (SSLSocket) serverSocket.accept();

                // Limit cipher suites per client
                clientSocket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});

                // Create new client 
                ClientHandler clientHandler = new ClientHandler(clientSocket);

                clients.add(clientHandler); // Add client to handler list
                Server.registerHost(clientHandler); // Assings to host if none exist 
                clientHandler.start(); // Start client thread

                System.out.println("New client connected: " + clientSocket.getInetAddress().getHostAddress() + ". Current clients: " + clients.size());
            }
            
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Broadcasts a message to all connected clients except the sender.
     * @param message message to broadcast
     * @param sender the client sending the message (null for server messages)
     */
    public static synchronized void broadcastMessage(String message, ClientHandler sender) {
        // If sender name is null, assign prefix server (not for users)
        String prefix = (sender == null) ? "SERVER" : sender.getClientHost();

        System.out.println(prefix + ": " + message); // Server terminal print
        for (ClientHandler c : clients){
            // Send message to users except the sender
            if(c != sender) c.sendMessage(prefix + ": " + message);
        }
    }
    
    /**
     * Removes a client from the list of connected clients.
     * @param client the client to remove
     */
    public static synchronized void removeClient(ClientHandler client){
        clients.remove(client);
        System.out.println("Client disconnected: " + client.getClientHost() + ". Current clients: " + clients.size());
    } 

    /**
     * Registers host
     * @param c client to be registered to be host
     */
    public static synchronized void registerHost(ClientHandler c){
        if(hostClient == null){ // If there is no host
            hostClient = c;
            c.setHost(true); // Assign client to host
            System.out.println("Host assigned");
        }
    }

    /**
     * Method for server and connection shutdown
     * @param reason reason for shutdown
     */
    public static synchronized void shutDown(String reason){
        running = false;

        // broadcast reason for shutdown
        broadcastMessage(new Message("SYSTEM", "SERVER","ALL", reason).serialize(), null);

        // Close each client
        for (ClientHandler c : clients){
            c.close();
        }
        clients.clear(); // Clear client list

        // Close server connection
        try {
            serverSocket.close();
        } catch (Exception e) {}
        System.out.println("Server stopped");
    }
}

/**
 * Handles a single client connection in its own thread
 * Handles brodcasts, login, chat and quit messages
 */
class ClientHandler extends Thread {

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    private String username = "unknown";

    private boolean isHost = false;

    /**
     * Constructor for ClientHandler. Initializes ClientHandler with the given socket.
     * @param socket
     */
    public ClientHandler(Socket socket){
        this.socket = socket;
        try{
            // Socket connections
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);

        } catch (IOException e){
            System.out.println("Error setting up client handler: " + e.getMessage());
        }
    }

    // For getting client name
    public String getClientHost(){
        return username;
    }

    // Send message out
    public void sendMessage(String message){
        out.println(message);
    }

    // Is client server host
    public boolean isHost() {
        return isHost;
    }

    // Set client as host
    public void setHost(boolean isHost) {
        this.isHost = isHost;
    }

    // Method for safe remote client disconnection
    public void close(){
        if(socket.isClosed()) return;
        try {
            socket.close();
        } catch (Exception e) {
            System.err.println("Error closing client:  " + e.getMessage());
        }
    }

    /**
     * Main loop to read messages from the client and broadcast them.
     * Terminates when the client sends "/quit" or disconnects.
     */
    public void run(){
        try{
            String line;
            // Client messages
            while((line = in.readLine()) != null){
                Message msg = Message.deserialize(line); // Deserialize user message for reading

                // Message command type
                switch (msg.type) {
                    case "LOGIN" ->{
                        // Gets username and broadcast user login
                        username = msg.from;
                        Server.broadcastMessage(new Message("SYSTEM", "SERVER", "ALL", username + " joined").serialize(), this);
                        
                        // Send current usercount to new clients
                        synchronized (Server.clients){
                            sendMessage(new Message("SYSTEM", "SERVER", username, "Currently online: " + Server.clients.size()).serialize());
                        }
                    }
                    case "CHAT" -> {
                        // Create Message object with payload
                        Message chatMsg = new Message("CHAT", username, "ALL", msg.payload);
                        // Serialize and send object to server
                        Server.broadcastMessage(chatMsg.serialize(), this);
                    }
                    case "QUIT" -> {
                        if(isHost){
                            // Host terminates server
                            Server.shutDown("Connection terminated by host");
                        } else {
                            // User disconnects
                            Server.broadcastMessage(new Message("SYSTEM", "SERVER", "ALL", username + " left").serialize(), this);
                            break;
                        }
                    }
                }
            }

        } catch (Exception e){
            
        } finally { 
            // Clean up resources
            try{
                in.close();
                out.close();
                socket.close();
            } catch (IOException e){
                System.err.println("Error closing client: " + e.getMessage());
            }
        // Remove client from server list 
        Server.removeClient(this); 
        }
    }
}