/**
 * TEMPORARY helper until the Resume Agent exists: puts a hard-coded profile on the server.
 * Edit the values below to match you, then run:  java SeedProfile
 */
public class SeedProfile {
    public static void main(String[] args) throws Exception {
        UserProfile profile = new UserProfile();
        profile.name = "Your Name";
        profile.preferredLocation = "Chicago, IL";
        profile.remoteOnly = false;

        profile.desiredTitles.add("Software Engineer Intern");

        profile.skills.add("Java");
        profile.skills.add("Python");
        profile.skills.add("SQL");
        profile.skills.add("Git");
        profile.skills.add("Android");

        Object reply = ServerClient.request("update_user_profile", profile).get(0);
        System.out.println("Server replied: " + reply);
    }
}
