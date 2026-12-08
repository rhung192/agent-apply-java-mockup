import java.util.List;
import java.util.regex.Pattern;

/**
 * Job Matching Agent
 *   Percepts: server version number (did the profile or job list change?), profile + jobs (match_context)
 *   Actions:  score every job against the profile, sort best-first, send back (update_matched_jobs)
 *   Environment: CentralServer
 *
 * Run:  java JobMatchingAgent   (leave it running; Ctrl+C to stop)
 */
public class JobMatchingAgent {
    // How much each measure counts toward the final score (should add up to 1.0)
    private static final double SKILL_WEIGHT = 0.5;
    private static final double TITLE_WEIGHT = 0.3;
    private static final double LOCATION_WEIGHT = 0.2;

    private static final long POLL_MS = 5000;   // how often to check the server for changes

    public static void main(String[] args) throws Exception {
        new JobMatchingAgent().run();
    }

    public void run() throws Exception {
        System.out.println("Job Matching Agent watching the server (Ctrl+C to stop)...");
        int lastVersion = -1;

        while (true) {
            // Percept: has anything changed on the server since we last matched?
            int version = (Integer) ServerClient.request("get_version", null).get(0);

            if (version != lastVersion) {
                System.out.println("Change detected (server version " + version + "), matching jobs...");
                matchJobs();
                lastVersion = version;
            }
            Thread.sleep(POLL_MS);
        }
    }

    @SuppressWarnings("unchecked")
    private void matchJobs() throws Exception {
        // Percept: profile first, then the job list
        List<Object> context = ServerClient.request("match_context", null);
        UserProfile profile = (UserProfile) context.get(0);
        List<Job> jobs = (List<Job>) context.get(1);

        // Action: score and sort (highest first)
        for (Job job : jobs) {
            job.matchScore = score(profile, job);
        }
        jobs.sort((a, b) -> Double.compare(b.matchScore, a.matchScore));

        // Action: send the sorted list back to the server
        ServerClient.request("update_matched_jobs", jobs);

        System.out.println("Sorted " + jobs.size() + " jobs. Top matches:");
        for (int i = 0; i < Math.min(5, jobs.size()); i++) {
            System.out.println("  " + (i + 1) + ". " + jobs.get(i));
        }
    }

    // ---- scoring: three measures, each between 0 and 1, combined into a 0-100 score ----

    private double score(UserProfile profile, Job job) {
        String jobText = (job.title + " " + job.description + " " + String.join(" ", job.qualifications))
                .toLowerCase();

        double total = skillScore(profile, jobText) * SKILL_WEIGHT
                + titleScore(profile, job) * TITLE_WEIGHT
                + locationScore(profile, job) * LOCATION_WEIGHT;
        return total * 100;
    }

    /** Fraction of the user's skills that appear in the job's title/description/qualifications. */
    private double skillScore(UserProfile profile, String jobText) {
        if (profile.skills.isEmpty()) {
            return 0;
        }
        int hits = 0;
        for (String skill : profile.skills) {
            // Whole-word match so "java" doesn't match "javascript" (and "c++" / "c#" still work)
            Pattern pattern = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(skill.toLowerCase()) + "(?![a-z0-9])");
            if (pattern.matcher(jobText).find()) {
                hits++;
            }
        }
        return (double) hits / profile.skills.size();
    }

    /** Best overlap between any desired title's words and the job title. */
    private double titleScore(UserProfile profile, Job job) {
        String title = job.title.toLowerCase();
        double best = 0;
        for (String desired : profile.desiredTitles) {
            String[] words = desired.toLowerCase().split("\\s+");
            int hits = 0;
            for (String word : words) {
                if (title.contains(word)) {
                    hits++;
                }
            }
            best = Math.max(best, (double) hits / words.length);
        }
        return best;
    }

    /** 1 if the job fits the location/remote preference, otherwise 0. */
    private double locationScore(UserProfile profile, Job job) {
        if (profile.remoteOnly) {
            return job.remote ? 1 : 0;
        }
        if (profile.preferredLocation.isEmpty() || job.city.isEmpty()) {
            return 0;
        }
        return profile.preferredLocation.toLowerCase().contains(job.city.toLowerCase()) ? 1 : 0;
    }
}
