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

import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;

/**
 *  Multi-threaded chat server with SSL
 *  To run with SSL configuration:
 *  java "-Djavax.net.ssl.keyStore=keystore" "-Djavax.net.ssl.keyStorePassword=123456" -cp . Server
 *  Note that the password in this case is '123456' and will be different
 */
class Server {
    // Thread-safe list to hold all connected clients
    private static final List<ClientHandler> clients = Collections.synchronizedList(new ArrayList<>());

    /**
     * Main method to start the server.
     * @param args Optional command line arguments  for port number.
     */
    public static void main(String[] args) {
        int port = 2000; // default port

        if (args.length > 0) port = Integer.parseInt(args[0]);  // Allow port to be set via command line argument

        try {
            // Creating SSL Factory to create an SSLServerSocket for the given port
            SSLServerSocketFactory factory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
            SSLServerSocket serverSocket = (SSLServerSocket) factory.createServerSocket(port);

            // Removes client auth requirement
            serverSocket.setNeedClientAuth(false);

            // Sets protocol to TLS 1.3 and Cipher suite for encryption
            serverSocket.setEnabledProtocols(new String[] {"TLSv1.3"});
            serverSocket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});
            
            // Prints server host and port info to console when launched
            String host = InetAddress.getLocalHost().getHostName();
            System.out.println("Server started at " + host + ":" + port);

            while (true) {
                // Accept new client connection
                SSLSocket clientSocket = (SSLSocket) serverSocket.accept();
                // Limits Cipher suites that may be negotiated
                clientSocket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});

                // Create a new client handler and start its thread
                ClientHandler clientHandler = new ClientHandler(clientSocket);
                clients.add(clientHandler);
                clientHandler.start();

                System.out.println("New client connected: " + clientSocket.getInetAddress().getHostAddress() + ". Current clients: " + clients.size());
            }
            
        } catch (IOException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Broadcasts a message to all connected clients except the sender.
     * @param message message to broadcast
     * @param sender the client sending the message
     */
    public static synchronized void broadcastMessage(String message, ClientHandler sender) {
        System.out.println(sender.getClientHost() + ": " + message);
        for (ClientHandler c : clients){
            if(c != sender) c.sendMessage(sender.getClientHost() + ": " + message); // Logic to avoid sending the message back to the sender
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
}

/**
 * Handles communication with a single client.
 * Ruins in its own thread.
 */
class ClientHandler extends Thread {

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    /**
     * Constructor for ClientHandler. Initializes ClientHandler with the given socket.
     * @param socket
     */
    public ClientHandler(Socket socket){
        this.socket = socket;
        try{
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);

        } catch (IOException e){
            System.out.println("Error setting up client handler: " + e.getMessage());
        }
    }

    /**
     * Gets the hostname of the connected client.
     * @return client hostname
     */
    public String getClientHost(){
        return socket.getInetAddress().getHostName();
    }

    /**
     * Sends a message to the client.
     * @param message message to send
     */
    public void sendMessage(String message){
        out.println(message);
    }

    /**
     * Main loop to read messages from the client and broadcast them.
     * Terminates when the client sends "/quit" or disconnects.
     */
    public void run(){
        try{
            String message;

            while((message = in.readLine()) != null){
                if(message.equals("/quit")) break;
                Server.broadcastMessage(message, this);
            }

        } catch (IOException e){
            
        } finally { 
            // Clean up resources
            try{
                in.close();
                out.close();
                socket.close();
            } catch (IOException e){}

        Server.removeClient(this);
        }
    }
}