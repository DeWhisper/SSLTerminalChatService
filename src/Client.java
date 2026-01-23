package src;
import java.io.BufferedReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * TLS Chat Client
 * Handles incoming messages
 * Sends LOGIN, CHAT, and QUIT messages
 */
public class Client {

    private SSLSocket socket;   // TLS socket to server
    private BufferedReader in;  // Input stream to server
    private PrintWriter out;    // Output stream to server

    private boolean connected = false;  // Client connection status

    /**
     * Interface to handle incoming messages and client disconnection
     */
    public interface MessageListener {
        void onMessage(String msg);
        void onDisconnect();
    }

    /**
     * Method for client-Server connection
     * @param host server hostname
     * @param port server port
     * @param username client username
     * @param listener callback for messages and disconnect
     * @throws Exception
     */
    public void connect(String host, int port, String username, MessageListener listener) throws Exception{
        connected = true;

        // Create TLS socket using client context
        SSLSocketFactory factory = TLSContext.clientContext().getSocketFactory();
        this.socket = (SSLSocket) factory.createSocket(host, port);

        // Restrict TLS protocol and cipher suite for security
        socket.setEnabledProtocols(new String[] {"TLSv1.3"});
        socket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});

        // Text streams for messages
        in = new BufferedReader(new java.io.InputStreamReader(socket.getInputStream()));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

        // Send LOGIN message to server 
        out.println(new Message("LOGIN", username, "SERVER", "").serialize());

        // Thread to handle incoming messages
        new Thread(() -> {
            try {
                String line;
                while (connected && (line = in.readLine()) != null) {
                    // Deserialize message 
                    Message msg = Message.deserialize(line);
                    // Forward to listener callback
                    listener.onMessage(msg.from + ": " + msg.payload);
                }
            } catch (Exception e) {
                if(connected) e.printStackTrace();
            } finally {
                // Clean disconnect
                connected = false;
                listener.onDisconnect();
                try{ socket.close(); } catch (Exception ex ) { ex.printStackTrace();}
            }
        }).start();;
    }

    /**
     * Send chat message to server
     * @param text message
     * @param username username of this client
     */
    public void send(String text, String username) {
        if(!connected) return;

        // Wrap in Message object and serialize
        out.println(new Message("CHAT", username, "ALL", text).serialize());
    }

    /**
     * Method for user disconnection
     * @param username username of this client
     */
    public void disconnect(String username) {
        if(!connected) return;
        connected = false; 

        // Close connection
        try{
            // Notify server about quitting
            if(out != null){
                out.println(new Message("QUIT", username, "SERVER", "").serialize());
            }
            // Close socket
            if(socket != null) socket.close();
        } catch (Exception e){
            System.err.println("Error closing connection: " + e.getMessage());
        }
    }
}
