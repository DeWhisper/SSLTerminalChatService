package src;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatDarkLaf;

import java.awt.BorderLayout;
import java.awt.GridLayout;

/**
 * Chat App
 * 
 * SwingBased GUI entrypoint to TLS Chat system
 * Allows both local server and client connection
 */
public class ChatApp {
    /**
     * Main Method, application entry point
     * @param args unused
     */
    public static void main(String[] args) {
        try {
            // Apply FlatLaf dark theme to UI
            FlatDarkLaf.setup();
        } catch (Exception e) {
            System.out.println("Failed to initialize FlatLaf: " + e.getMessage());
        }
        // Ensure Swing UI is created on event thread
        SwingUtilities.invokeLater(() -> showEntryWindow());
    }

    /**
     * Initial entry window where user chooses server or client start
     */
    private static void showEntryWindow(){
        // UI
        JFrame frame = new JFrame("Silent Key"); 
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(400, 300);
        frame.setLayout(new GridLayout(3, 1, 10, 10));

        // Button for server or client start
        JButton serverBtn = new JButton("Start Server");
        JButton clientBtn = new JButton("Connect to Client");

        JLabel infoLabel = new JLabel("Choose mode:", SwingConstants.CENTER);

        // Start server locally
        serverBtn.addActionListener(e -> {
            frame.dispose();
            startServerConsole();
        });

        // Start client connection window
        clientBtn.addActionListener(e -> {
            frame.dispose();
            showClientConnectionWindow();
        });

        // Adding UI Objects to frame
        frame.add(infoLabel);
        frame.add(serverBtn);
        frame.add(clientBtn);
        
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /**
     * Starts server in a background thread and connects to server as a client
     */
    private static void startServerConsole() {
        new Thread(() -> Server.main(new String[]{})).start();
        JOptionPane.showMessageDialog(null, "Server started on default port 2000.");
        
        // Automatically open chat window as server client
        openChatWindow("127.0.0.1", 2000, "Server");
    }

    /**
     * Window for entering server connection details
     */
    private static void showClientConnectionWindow(){
        // UI
        JFrame frame = new JFrame("Connect to Server");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(400,300);
        frame.setLayout(new GridLayout(4,2,5,5));

        // Connection details fields
        JLabel ipLabel = new JLabel("Server IP:");
        JTextField ipField = new JTextField("127.0.0.1");
        JLabel portLabel = new JLabel("Port:");
        JTextField portField = new JTextField("2000");
        JLabel userLabel = new JLabel("Username:");
        JTextField userField = new JTextField();

        // Connect button
        JButton connectBtn = new JButton("Connect");

        // Add UI to frame
        frame.add(ipLabel);
        frame.add(ipField);
        frame.add(portLabel);
        frame.add(portField);
        frame.add(userLabel);
        frame.add(userField);
        frame.add(new JLabel());
        frame.add(connectBtn);

        // Handle connection button press
        connectBtn.addActionListener(e -> {
            // Get field inputs for connection
            String host = ipField.getText();
            int port = Integer.parseInt(portField.getText());
            String username = userField.getText().trim();

            // Default username if empty to "Anon"
            if(username.isEmpty()) username = "Anon";

            // Change current frame to chat frame
            frame.dispose();
            openChatWindow(host, port, username);
        });
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /**
     * Main chat window
     * @param host host-ip to connect to
     * @param port port number for connection
     * @param username client username
     */
    private static void openChatWindow(String host, int port, String username){
        JFrame frame = new JFrame("Chat - " + username);    // Window title with client name
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(500,400);
        frame.setLayout(new BorderLayout());

        // Chat display area
        JTextArea chatArea = new JTextArea();
        chatArea.setEditable(false);
        JScrollPane scrollPanel = new JScrollPane(chatArea);

        // Message field
        JTextField inputField = new JTextField();

        // Send and disconnect button
        JButton sendBtn = new JButton("Send");
        JButton disconnectBtn = new JButton("Disconnect");

        // Panel and UI Layout
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(inputField, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new GridLayout(1,2));
        btnPanel.add(sendBtn);
        btnPanel.add(disconnectBtn);
        bottomPanel.add(btnPanel, BorderLayout.EAST);

        // Add panel to frame
        frame.add(scrollPanel, BorderLayout.CENTER);
        frame.add(bottomPanel, BorderLayout.SOUTH);

        // Disable buttons until connection is established
        sendBtn.setEnabled(false);
        disconnectBtn.setEnabled(false);

        Client client = new Client();   // New client (this)
        try {
            // Connect to server using TLS client
            client.connect(host, port, username, new Client.MessageListener(){
                // Method for updating chatArea UI for each incoming message
                @Override
                public void onMessage(String msg){
                    SwingUtilities.invokeLater(() -> {
                        chatArea.append(msg + "\n");
                        chatArea.setCaretPosition(chatArea.getDocument().getLength());
                    });
                }
                // Method for updating UI during disconnection
                @Override
                public void onDisconnect(){
                    SwingUtilities.invokeLater(() -> {
                        // Disable buttons during disconnection
                        sendBtn.setEnabled(false);
                        disconnectBtn.setEnabled(false);
                        // Notifying user
                        JOptionPane.showMessageDialog(frame, "Disconnected from server.");
                        frame.dispose();    // Remove frame
                    });
                }
            });
            // Enable buttons after established connection
            sendBtn.setEnabled(true);
            disconnectBtn.setEnabled(true);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Failed to connect: " + e.getMessage());
            frame.dispose();
            return;
        }

        // Send message handler
        sendBtn.addActionListener(e -> {
            String text = inputField.getText().trim();
            if(!text.isEmpty()){
                // Send message to server for other users
                client.send(text, username);

                // Echo message locally
                chatArea.append(username + ": " + text + "\n");
                chatArea.setCaretPosition(chatArea.getDocument().getLength());
                inputField.setText(""); // Reset inputField
            }
        });

        // Allow Enter key to send
        inputField.addActionListener(e -> sendBtn.doClick());

        // Disconnect handler 
        disconnectBtn.addActionListener(e -> client.disconnect(username));

        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        inputField.requestFocusInWindow();
    }
}
