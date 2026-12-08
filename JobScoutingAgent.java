import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Job Scouting Agent
 *   Percepts: user profile (from the server)
 *   Actions:  search JSearch, send the jobs it finds to the server (update_job_listings)
 *   Environment: JSearch API + CentralServer
 *
 * Run manually:  java JobScoutingAgent   (CentralServer must already be running)
 */
public class JobScoutingAgent {
    private static final String API_URL = "https://api.openwebninja.com/jsearch/search-v2";

    // Read from an environment variable so the key never lives in the source file.
    // (Quick alternative: replace System.getenv(...) with your key in quotes.)
    private static final String API_KEY = System.getenv("JSEARCH_API_KEY");

    private static final String DEFAULT_QUERY = "software engineer intern";  // used if the profile has no desired titles yet
    private static final String DATE_POSTED = "week";                        // all, today, 3days, week, month
    private static final String COUNTRY = "us";

    public static void main(String[] args) throws Exception {
        new JobScoutingAgent().run();
    }

    public void run() throws Exception {
        // 1. Percept: ask the server for the user profile
        UserProfile profile = (UserProfile) ServerClient.request("get_user_profile", null).get(0);
        System.out.println("Scouting for: " + profile);

        // 2. Turn the profile into JSearch queries (one API request per query)
        List<String> queries = buildQueries(profile);
        System.out.println("This run will use " + queries.size() + " JSearch API request(s).");

        // 3. Action: call JSearch
        List<Job> found = new ArrayList<>();
        for (String query : queries) {
            List<Job> results = searchJSearch(query);
            System.out.println("  \"" + query + "\" -> " + results.size() + " jobs");
            found.addAll(results);
        }

        // 4. Action: send everything to the server (it skips duplicates)
        Object reply = ServerClient.request("update_job_listings", found).get(0);
        System.out.println("Sent " + found.size() + " jobs to server. Server replied: " + reply);

        // Quick check of what the server now holds
        @SuppressWarnings("unchecked")
        List<Job> onServer = (List<Job>) ServerClient.request("get_job_listings", null).get(0);
        System.out.println("Server now has " + onServer.size() + " total jobs.");
    }

    private List<String> buildQueries(UserProfile profile) {
        List<String> queries = new ArrayList<>();
        for (String title : profile.desiredTitles) {
            String query = title;
            if (profile.remoteOnly) {
                query += " remote";
            } else if (!profile.preferredLocation.isEmpty()) {
                query += " in " + profile.preferredLocation;
            }
            queries.add(query);
        }
        if (queries.isEmpty()) {
            queries.add(DEFAULT_QUERY);
        }
        return queries;
    }

    @SuppressWarnings("unchecked")
    private List<Job> searchJSearch(String query) throws Exception {
        String url = API_URL
                + "?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&num_pages=1"                  // 1 page = 1 request against your monthly limit
                + "&date_posted=" + DATE_POSTED
                + "&country=" + COUNTRY;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("x-api-key", API_KEY)
                .method("GET", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {   // helps debug a bad key / limit hit
            System.out.println("JSearch returned HTTP " + response.statusCode() + ": " + response.body());
            return new ArrayList<>();
        }

        // Response shape: { status, request_id, parameters, data: { jobs: [...], cursor } }
        Map<String, Object> root = (Map<String, Object>) MiniJson.parse(response.body());
        Map<String, Object> data = (Map<String, Object>) root.get("data");
        List<Object> rawJobs = (List<Object>) data.get("jobs");

        List<Job> jobs = new ArrayList<>();
        for (Object raw : rawJobs) {
            jobs.add(toJob((Map<String, Object>) raw));
        }
        return jobs;
    }

    /** Maps one JSearch job object onto our Job data class. */
    @SuppressWarnings("unchecked")
    private Job toJob(Map<String, Object> m) {
        Job job = new Job();
        job.jobId = str(m, "job_id");
        job.title = str(m, "job_title");
        job.employerName = str(m, "employer_name");
        job.city = str(m, "job_city");
        job.state = str(m, "job_state");
        job.country = str(m, "job_country");
        job.remote = Boolean.TRUE.equals(m.get("job_is_remote"));
        job.employmentType = str(m, "job_employment_type");
        job.description = str(m, "job_description");
        job.applyLink = str(m, "job_apply_link");
        job.postedAt = str(m, "job_posted_at_datetime_utc");

        Object highlights = m.get("job_highlights");
        if (highlights instanceof Map) {
            Object quals = ((Map<String, Object>) highlights).get("Qualifications");
            if (quals instanceof List) {
                for (Object q : (List<Object>) quals) {
                    job.qualifications.add(q.toString());
                }
            }
        }
        return job;
    }

    /** JSON fields can be null; turn those into "" so Job fields are never null. */
    private String str(Map<String, Object> m, String key) {
        Object value = m.get(key);
        return value == null ? "" : value.toString();
    }
}
