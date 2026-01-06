import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Scanner;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/*
* Client class to connect to a server, send and receive messages over SSL/TLS
* TLS is used since the "SSL_DH_anon_EXPORT_WITH_DES_CBC_SHA" is removed from Java 17+
* Run with SSL configuration:
* java "-Djavax.net.ssl.trustStore=truststore" "-Djavax.net.ssl.trustStorePassword=123456" -cp . Client
* Note: password is dependent on the truststore password
*/
public class Client {

    // Default host and port
    static String host = "127.0.0.1";
    static int port = 2000; 

    // Last line received to avoid duplication
    static volatile String lastLine = "";

    /**
     * Main method to start the client.
     * @param args Command line arguments for host and port.
     */
    public static void main(String[] args) {

        // Handles arguments (host, port)
        if(args.length > 0) host = args[0];
        if(args.length > 1) port = Integer.parseInt(args[1]);

        // Connect to server
        try {
            // Create SSL socket factory, to create SSL socket and connect to server
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket socket = (SSLSocket) factory.createSocket(host, port);

            // Restrict TLS protocol to 1.3
            socket.setEnabledProtocols(new String[] {"TLSv1.3"});

            // Restricts Cipher suite that may be used during TLS handshake
            socket.setEnabledCipherSuites(new String[] {"TLS_AES_128_GCM_SHA256"});

            System.out.println("Connected to server at " + host + ":" + port);

            // Text streams over TLS
            BufferedReader in = new BufferedReader(new java.io.InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

            // Thread to handle incoming messages
            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        if(line.equals(lastLine)) { // Avoid duplicates of last line of message
                            System.out.println(line);
                        } 
                    }
                } catch (Exception e) {
                    System.out.println("Connection closed.");
                }
            });
            receiver.start(); 

            // Handles outgoing messages from user input
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String text = scanner.nextLine();
                Client.lastLine = text;
                out.println(text);

                if(text.equalsIgnoreCase("/quit")) break; // Exit command
            }

            // Cleanup
            receiver.interrupt();
            out.close();
            in.close();
            socket.close();
            scanner.close();
            System.out.println("Disconnected from server.");

        } catch (IOException e) {
            System.out.println("Could not connect to server: " + e.getMessage());
        }
    }
}
