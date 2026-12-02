package Tests;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import Controller.AdminAuthController;
import Model.AdminCredentials;

/** בדיקות אימות על קובץ זמני, ללא שינוי חשבון המנהל האמיתי. */
public final class AdminAuthenticationCheck {
    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path folder = Files.createTempDirectory("ludo-admin-auth-");
        Path credentials = folder.resolve("admin-auth.properties");
        char[] good = "LocalAdmin!2026".toCharArray();
        char[] wrong = "WrongPassword123".toCharArray();
        try {
            AdminCredentials store = new AdminCredentials(credentials);
            AdminAuthController auth = new AdminAuthController(store);
            try {
                check(!auth.authenticate("admin", good), "Missing credentials accepted");
            } catch (IOException expected) {
                // קובץ חסר אינו מאפשר כניסה או יצירת חשבון.
            }
            check(!Files.exists(credentials), "Login created credentials");
            System.out.println("PASS - missing credentials do not allow login or setup");

            store.create(good); // הכנה מחוץ לממשק, לצורך הבדיקה בלבד.
            check(!Files.readString(credentials).contains("LocalAdmin!2026"),
                    "Plaintext password was stored");
            System.out.println("PASS - password stored only as salted hash");
            check(auth.authenticate("admin", good), "Correct login rejected");
            check(!auth.authenticate("player", good), "Wrong username accepted");
            check(!auth.authenticate("admin", wrong), "Wrong password accepted");
            check(!auth.authenticate("admin", new char[0]), "Empty password accepted");
            System.out.println("PASS - only correct username and password accepted");

            AdminAuthController restarted = new AdminAuthController(new AdminCredentials(credentials));
            check(restarted.authenticate("admin", good), "Login failed after restart");
            try {
                store.create(wrong);
                throw new AssertionError("Second setup accepted");
            } catch (IllegalStateException expected) { }
            check(restarted.authenticate("admin", good), "Original password changed");
            System.out.println("PASS - duplicate provisioning rejected and restart works");
            try {
                new AdminCredentials().create(wrong);
                throw new AssertionError("Bundled credentials can be overwritten");
            } catch (IllegalStateException expected) { }
            System.out.println("PASS - bundled credentials are read-only");

            Files.writeString(credentials, "version=1\niterations=invalid\n");
            try {
                check(!auth.authenticate("admin", good), "Corrupt credentials accepted");
            } catch (IOException expected) { }
            System.out.println("PASS - corrupt credentials rejected");
            System.out.println("All admin authentication checks passed.");
        } finally {
            Arrays.fill(good, '\0');
            Arrays.fill(wrong, '\0');
            Files.deleteIfExists(credentials);
            Files.deleteIfExists(folder);
        }
    }
}
