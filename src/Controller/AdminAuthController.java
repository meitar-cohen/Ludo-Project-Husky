package Controller;

import java.io.IOException;

import Model.AdminCredentials;

/** מתאם בין מסך כניסת המנהל לבין שמירת פרטי האימות ב-Model. */
public final class AdminAuthController {

    private final AdminCredentials store;

    public AdminAuthController() {
        this(new AdminCredentials());
    }

    public AdminAuthController(AdminCredentials store) {
        if (store == null) {
            throw new IllegalArgumentException("Credential store is required");
        }
        this.store = store;
    }

    // אין הרשמה או הגדרת סיסמה מתוך ממשק המשחק.
    public boolean authenticate(String username, char[] password) throws IOException {
        return "admin".equals(username) && store.verify(password);
    }
}
