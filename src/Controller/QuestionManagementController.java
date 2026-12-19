package Controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import Model.AdminCredentials;
import Model.Question;
import Model.QuestionRecord;
import Model.QuestionRepository;

/**
 * פעולות הניהול של מאגר השאלות. אין כאן רכיבי ממשק גרפי.
 * כל פעולה נשמרת ל-CSV לפני עדכון המצב בזיכרון.
 */
public final class QuestionManagementController {
    private static final int MIN_QUESTIONS = 30;
    /** תחילת ההודעה כשאי אפשר לקרוא את קובץ השאלות. */
    public static final String DAMAGED_FILE = "The question file is damaged and cannot be opened: ";

    private final Path csvPath;
    private final List<QuestionRecord> records;
    private final boolean fileCreated;
    private final List<String> loadWarnings = new ArrayList<>();

    public QuestionManagementController() throws IOException {
        this(QuestionRepository.getProjectCsvPath());
    }

    public QuestionManagementController(Path csvPath) throws IOException {
        if (csvPath == null) {
            throw new IllegalArgumentException("CSV path is required");
        }
        this.csvPath = csvPath;
        // קובץ חסר נוצר עם שורת הכותרת בלבד, כדי שמסך הניהול ייפתח תמיד ואפשר יהיה להוסיף שאלות
        boolean created;
        try {
            created = QuestionRepository.ensureCsvExists(csvPath);
        } catch (IOException cannotCreate) {
            throw new IOException("The question file cannot be created or opened: " + cannotCreate.getMessage(), cannotCreate);
        }
        this.fileCreated = created;
        this.records = new ArrayList<>(
                QuestionRepository.underLock(csvPath, () -> {
                    try {
                        return QuestionRepository.loadRecordsFromCsv(csvPath, loadWarnings);
                    } catch (IOException damaged) {
                        // SRS 3.2.9.3.5: הודעה ברורה שהבעיה בקובץ השאלות. הקובץ אינו נדרס.
                        throw new IOException(DAMAGED_FILE + damaged.getMessage(), damaged);
                    }
                }));
    }

    // אין הרשמה או הגדרת סיסמה מתוך ממשק המשחק.
    public static boolean authenticateAdmin(AdminCredentials store, String username, char[] password)
            throws IOException {
        return "admin".equals(username) && store.verify(password);
    }

    /** true אם קובץ השאלות היה חסר או ריק ונוצר עכשיו מחדש (עם שורת הכותרת בלבד). */
    public boolean wasFileCreated() {
        return fileCreated;
    }

    public List<QuestionRecord> getQuestions() {
        return List.copyOf(records);
    }

    public List<String> getLoadWarnings() {
        return List.copyOf(loadWarnings);
    }

    // Another copy of the game (or another admin window) may have changed the file since this
    // controller read it. So every change runs under the lock of the file, starts from the
    // newest content of the file and applies only its own change to it: two changes made at the
    // same time are both kept, and nothing is overwritten.

    public int add(Question question, String pattern,
            String coverage, String source) throws IOException {
        return QuestionRepository.underLock(csvPath, () -> {
            reload();
            List<QuestionRecord> updated = new ArrayList<>(records);
            int id = records.stream().mapToInt(QuestionRecord::getId)
                    .max().orElse(0) + 1;
            updated.add(new QuestionRecord(id, question, pattern, coverage, source));
            saveAndApply(updated);
            return id;
        });
    }

    public void update(int id, Question question, String pattern,
            String coverage, String source) throws IOException {
        QuestionRepository.underLock(csvPath, () -> {
            reload();
            List<QuestionRecord> updated = new ArrayList<>(records);
            int index = indexOf(id);
            updated.set(index, new QuestionRecord(id, question, pattern, coverage, source));
            saveAndApply(updated);
            return null;
        });
    }

    public void delete(int id) throws IOException {
        QuestionRepository.underLock(csvPath, () -> {
            reload();
            if (records.size() <= MIN_QUESTIONS) {
                throw new IllegalStateException(
                        "At least 30 questions are required. Add a new question before deleting one.");
            }
            List<QuestionRecord> updated = new ArrayList<>(records);
            updated.remove(indexOf(id));
            saveAndApply(updated);
            return null;
        });
    }

    /** שומר את הרשומות הקיימות לקובץ ה-CSV הפעיל (גם כשלא בוצעה עריכה). */
    public void save() throws IOException {
        QuestionRepository.underLock(csvPath, () -> {
            reload();
            QuestionRepository.saveRecordsToCsv(csvPath, List.copyOf(records));
            return null;
        });
    }

    /** Replaces the records in memory with the newest content of the file (call it under the lock). */
    private void reload() throws IOException {
        if (!loadWarnings.isEmpty()) {
            throw new IOException("Question bank is read-only. Repair the CSV and reopen management.");
        }
        List<QuestionRecord> newest = QuestionRepository.loadRecordsFromCsv(csvPath);
        records.clear();
        records.addAll(newest);
    }

    private int indexOf(int id) {
        for (int i = 0; i < records.size(); i++) {
            if (records.get(i).getId() == id) return i;
        }
        throw new IllegalArgumentException("Question ID not found: " + id);
    }

    private void saveAndApply(List<QuestionRecord> updated) throws IOException {
        Set<String> unique = new HashSet<>();
        for (QuestionRecord record : updated) {
            String normalized = record.getQuestion().getText()
                    .trim().toLowerCase(Locale.ROOT);
            if (!unique.add(normalized)) {
                throw new IllegalArgumentException("A question with this text already exists.");
            }
        }
        // שינוי לא יכול למחוק את השאלה האחרונה ברמה שיש בה שאלות.
        // הוספה למאגר ריק או חלקי מותרת, כדי שאפשר יהיה לבנות מאגר חדש מההתחלה.
        for (String level : new String[]{"easy", "medium", "hard"}) {
            boolean hadLevel = records.stream().anyMatch(r ->
                    level.equalsIgnoreCase(r.getQuestion().getDifficulty()));
            boolean found = updated.stream().anyMatch(r ->
                    level.equalsIgnoreCase(r.getQuestion().getDifficulty()));
            if (hadLevel && !found) {
                throw new IllegalStateException(
                        "At least one question is required at " + level + " difficulty.");
            }
        }
        QuestionRepository.saveRecordsToCsv(csvPath, updated);
        records.clear();
        records.addAll(updated);
    }
}
