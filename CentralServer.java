import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/**
 * Central server for the multi-agent job search system.
 *
 * Agents are clients. Each connection handles ONE request:
 *   1. client sends the action name (String)
 *   2. client sends a payload (only for actions that need one)
 *   3. server sends back its response, then closes the connection
 *
 * Actions:
 *   update_user_profile  payload: UserProfile        -> "OK"
 *   get_user_profile     (no payload)                -> UserProfile
 *   update_job_listings  payload: List<Job>          -> "OK"  (adds new jobs, skips duplicate jobIds)
 *   get_job_listings     (no payload)                -> List<Job> (in current sorted order)
 *   match_context        (no payload)                -> UserProfile, then List<Job>
 *   update_matched_jobs  payload: List<Job> (sorted) -> "OK"  (replaces list with the sorted one)
 *   get_version          (no payload)                -> Integer (bumps when profile/jobs change)
 */
public class CentralServer {
    public static final int PORT = 8080;

    private UserProfile userProfile = new UserProfile();
    private final List<Job> jobs = new ArrayList<>();
    private int version = 0;   // lets agents (e.g. the matcher) notice that something changed

    public static void main(String[] args) throws Exception {
        new CentralServer().start();
    }

    public void start() throws Exception {
        ServerSocket serverSocket = new ServerSocket(PORT);
        System.out.println("Central server listening on port " + PORT);

        while (true) {
            Socket client = serverSocket.accept();
            new Thread(() -> handleClient(client)).start();   // one thread per agent connection
        }
    }

    @SuppressWarnings("unchecked")
    private void handleClient(Socket socket) {
        try (Socket s = socket;
             ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
            out.flush();   // send stream header so the client's ObjectInputStream doesn't block
            ObjectInputStream in = new ObjectInputStream(s.getInputStream());

            String action = (String) in.readObject();
            System.out.println("Received action: " + action);

            switch (action) {
                case "update_user_profile":
                    setUserProfile((UserProfile) in.readObject());
                    out.writeObject("OK");
                    break;

                case "get_user_profile":
                    out.writeObject(getUserProfile());
                    break;

                case "update_job_listings":
                    addJobs((List<Job>) in.readObject());
                    out.writeObject("OK");
                    break;

                case "get_job_listings":
                    out.writeObject(getJobs());
                    break;

                case "match_context":
                    out.writeObject(getUserProfile());
                    out.writeObject(getJobs());
                    break;

                case "update_matched_jobs":
                    replaceJobs((List<Job>) in.readObject());
                    out.writeObject("OK");
                    break;

                case "get_version":
                    out.writeObject(getVersion());
                    break;

                default:
                    out.writeObject("UNKNOWN_ACTION");
            }
            out.flush();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---- shared state (synchronized because each agent runs on its own thread) ----

    private synchronized void setUserProfile(UserProfile profile) {
        userProfile = profile;
        version++;
    }

    private synchronized UserProfile getUserProfile() {
        return userProfile;
    }

    private synchronized void addJobs(List<Job> incoming) {
        for (Job newJob : incoming) {
            boolean exists = false;
            for (Job existing : jobs) {
                if (existing.jobId.equals(newJob.jobId)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                jobs.add(newJob);
            }
        }
        version++;
    }

    private synchronized List<Job> getJobs() {
        return new ArrayList<>(jobs);   // copy so it can be serialized safely
    }

    private synchronized void replaceJobs(List<Job> sorted) {
        jobs.clear();
        jobs.addAll(sorted);   // doesn't bump version: re-sorting shouldn't re-trigger the matcher
    }

    private synchronized int getVersion() {
        return version;
    }
}
