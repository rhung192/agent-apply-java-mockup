import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Resume Agent: console client for the human in the loop.
 *   Percepts: user input, job list + profile from the server, LLM reply
 *   Actions:  update the server's profile, show jobs, show profile, ask Gemini for resume suggestions
 *   Environment: CentralServer, User, LLM (GeminiClient)
 *
 * Run:  java ResumeAgent   (CentralServer must already be running)
 */
public class ResumeAgent {
    private final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) throws Exception {
        new ResumeAgent().run();
    }

    public void run() throws Exception {
        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1": uploadResume(); break;
                case "2": showJobs(); break;
                case "3": getSuggestions(); break;
                case "4": showProfile(); break;
                case "5": running = false; break;
                default:  System.out.println("Please enter a number from 1 to 5.");
            }
        }
        scanner.close();
        System.out.println("Goodbye!");
    }

    private void printMenu() {
        System.out.println();
        System.out.println("===== Resume Agent =====");
        System.out.println("1. Upload resume (enter your profile)");
        System.out.println("2. View current job list");
        System.out.println("3. Get resume suggestions from Gemini");
        System.out.println("4. View my current profile (from server)");
        System.out.println("5. Quit");
        System.out.print("Choose an option: ");
    }

    // ---- Option 1: build a UserProfile from user input and send it to the server ----
    private void uploadResume() throws Exception {
        UserProfile profile = new UserProfile();

        System.out.print("Full name: ");
        profile.name = scanner.nextLine().trim();

        System.out.print("Email: ");
        profile.email = scanner.nextLine().trim();

        System.out.print("Short summary about yourself: ");
        profile.summary = scanner.nextLine().trim();

        System.out.print("Education (e.g. B.S. Computer and Information Technology, Purdue): ");
        profile.education = scanner.nextLine().trim();

        System.out.print("Preferred job location (e.g. Chicago, IL): ");
        profile.preferredLocation = scanner.nextLine().trim();

        System.out.print("Remote jobs only? (y/n): ");
        profile.remoteOnly = scanner.nextLine().trim().equalsIgnoreCase("y");

        System.out.print("Desired job titles (comma-separated): ");
        profile.desiredTitles = splitCommas(scanner.nextLine());

        System.out.print("Skills (comma-separated): ");
        profile.skills = splitCommas(scanner.nextLine());

        System.out.println("Experience: enter one entry or bullet per line (e.g. \"Software QA Intern at X - wrote automated tests\").");
        System.out.println("Press Enter on an empty line when you are done.");
        while (true) {
            System.out.print("  > ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                break;
            }
            profile.experience.add(line);
        }

        Object reply = ServerClient.request("update_user_profile", profile).get(0);
        System.out.println("Profile sent to server. Server replied: " + reply);
    }

    // ---- Option 2: show the job list from the server (already sorted by the Matching Agent) ----
    @SuppressWarnings("unchecked")
    private void showJobs() throws Exception {
        List<Job> jobs = (List<Job>) ServerClient.request("get_job_listings", null).get(0);

        if (jobs.isEmpty()) {
            System.out.println("No jobs on the server yet. Run the Job Scouting Agent first.");
            return;
        }

        System.out.println("Current jobs (" + jobs.size() + "), best match first:");
        for (int i = 0; i < jobs.size(); i++) {
            Job job = jobs.get(i);
            System.out.println((i + 1) + ". " + job);
            System.out.println("     " + (job.remote ? "Remote" : "On-site") + " | " + job.employmentType
                    + " | Posted: " + job.postedAt);
            System.out.println("     Apply: " + job.applyLink);
        }
    }

    // ---- Option 4: show the UserProfile currently stored on the server ----
    private void showProfile() throws Exception {
        UserProfile profile = (UserProfile) ServerClient.request("get_user_profile", null).get(0);

        if (profile.name.isEmpty() && profile.skills.isEmpty() && profile.experience.isEmpty()) {
            System.out.println("Your profile is empty. Use option 1 first.");
            return;
        }

        System.out.println();
        System.out.println("===== Current Profile on Server =====");
        System.out.println("Name: " + profile.name);
        System.out.println("Email: " + profile.email);
        System.out.println("Summary: " + profile.summary);
        System.out.println("Education: " + profile.education);
        System.out.println("Preferred location: " + profile.preferredLocation
                + (profile.remoteOnly ? " (remote only)" : ""));
        System.out.println("Desired job titles: " + String.join(", ", profile.desiredTitles));
        System.out.println("Skills: " + String.join(", ", profile.skills));
        System.out.println("Experience:");
        for (String entry : profile.experience) {
            System.out.println("  - " + entry);
        }
    }

    // ---- Option 3: ask Gemini for resume suggestions based on the server's UserProfile ----
    private void getSuggestions() throws Exception {
        UserProfile profile = (UserProfile) ServerClient.request("get_user_profile", null).get(0);

        if (profile.name.isEmpty() && profile.skills.isEmpty() && profile.experience.isEmpty()) {
            System.out.println("Your profile is empty. Use option 1 first.");
            return;
        }

        System.out.println("Asking Gemini for suggestions...");
        String suggestions = GeminiClient.ask(buildPrompt(profile));
        System.out.println();
        System.out.println("===== Suggestions =====");
        System.out.println(suggestions);
    }

    private String buildPrompt(UserProfile p) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are a career coach reviewing a job seeker's resume information.\n");
        sb.append("Give 5 to 8 specific, actionable suggestions to improve their resume for the roles they want.\n");
        sb.append("Do not invent experience or skills they did not list. ");
        sb.append("Reply as a plain numbered list with no markdown formatting.\n\n");

        sb.append("Name: ").append(p.name).append("\n");
        sb.append("Summary: ").append(p.summary).append("\n");
        sb.append("Education: ").append(p.education).append("\n");
        sb.append("Preferred location: ").append(p.preferredLocation)
                .append(p.remoteOnly ? " (remote only)" : "").append("\n");
        sb.append("Desired job titles: ").append(String.join(", ", p.desiredTitles)).append("\n");
        sb.append("Skills: ").append(String.join(", ", p.skills)).append("\n");
        sb.append("Experience:\n");
        for (String entry : p.experience) {
            sb.append("- ").append(entry).append("\n");
        }
        return sb.toString();
    }

    private List<String> splitCommas(String line) {
        List<String> items = new ArrayList<>();
        for (String part : line.split(",")) {
            if (!part.trim().isEmpty()) {
                items.add(part.trim());
            }
        }
        return items;
    }
}