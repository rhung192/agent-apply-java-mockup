import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/**
 * Small helper every agent uses to talk to the CentralServer.
 * One call = one connection = one action. Returns everything the server sent back
 * (most actions send one object; match_context sends two).
 */
public class ServerClient {
    private static final String HOST = "localhost";

    public static List<Object> request(String action, Object payload) throws Exception {
        List<Object> responses = new ArrayList<>();

        try (Socket socket = new Socket(HOST, CentralServer.PORT);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            out.flush();   // send stream header first (the server does the same)
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            out.writeObject(action);
            if (payload != null) {
                out.writeObject(payload);
            }
            out.flush();

            try {
                while (true) {
                    responses.add(in.readObject());   // read until the server closes the connection
                }
            } catch (EOFException done) {
                // server finished replying
            }
        }
        return responses;
    }
}
