package src;
/**
 * Message class for the chat system
 * Represent a single message between client and server
 * Supports serialization and deserialization
 */
public class Message {
    public String type; // Message type (LOGIN, CHAT, QUIT, SERVER)
    public String from; // Sender username
    public String to;   // Recipient username or "ALL" 
    public long timestamp;  // Timestamp in milliseconds
    public String payload;  // Message content

    // Constructor
    public Message(String type, String from, String to, String payload) {
        this.type = type;
        this.from = from;
        this.to = to;
        this.timestamp = System.currentTimeMillis(); // Get current message timestamp
        this.payload = payload;
    }

    // Serialize message with format
    public String serialize() {
        return type + "|" + from + "|" + to + "|" + timestamp + "|" + payload;
    }

    // Deserial message with format
    public static Message deserialize(String line){
        String[] parts = line.split("\\|", 5);
        String type = parts[0];
        String from = parts[1];
        String to = parts[2];
        long timestamp = Long.parseLong(parts[3]);
        String payload = parts[4];
        
        // Create new message with deserialized message content
        Message msg = new Message(type, from, to, payload);
        msg.timestamp = timestamp;
        return msg;
    }
}
