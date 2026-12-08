import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Data object holding the job seeker's profile.
 * Serializable so it can be sent over sockets between the server and agents.
 */
public class UserProfile implements Serializable {
    private static final long serialVersionUID = 1L;

    public String name = "";
    public String email = "";
    public String summary = "";
    public String education = "";
    public String preferredLocation = "";
    public boolean remoteOnly = false;

    public List<String> desiredTitles = new ArrayList<>();   // e.g. "Software Engineer Intern"
    public List<String> skills = new ArrayList<>();          // e.g. "Java", "SQL"
    public List<String> experience = new ArrayList<>();      // one bullet/entry per string

    public UserProfile() {}

    @Override
    public String toString() {
        return "UserProfile{name=" + name + ", titles=" + desiredTitles
                + ", location=" + preferredLocation + ", remoteOnly=" + remoteOnly
                + ", skills=" + skills + "}";
    }
}
