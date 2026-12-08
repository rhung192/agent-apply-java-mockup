import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Data object for one job posting returned by the JSearch API.
 * Field names loosely mirror JSearch's response (job_id, job_title, etc.).
 */
public class Job implements Serializable {
    private static final long serialVersionUID = 1L;

    public String jobId = "";            // JSearch job_id (used to avoid duplicates)
    public String title = "";            // job_title
    public String employerName = "";     // employer_name
    public String city = "";             // job_city
    public String state = "";            // job_state
    public String country = "";          // job_country
    public boolean remote = false;       // job_is_remote
    public String employmentType = "";   // job_employment_type (FULLTIME, INTERN, ...)
    public String description = "";      // job_description
    public String applyLink = "";        // job_apply_link
    public String postedAt = "";         // job_posted_at_datetime_utc

    public List<String> qualifications = new ArrayList<>();  // job_highlights -> Qualifications

    // Filled in by the Job Matching Agent
    public double matchScore = 0.0;

    public Job() {}

    @Override
    public String toString() {
        return String.format("[%.2f] %s @ %s (%s, %s)", matchScore, title, employerName, city, state);
    }
}
