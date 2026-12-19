package Model;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PushbackReader;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;

/** קריאה ושמירה של שאלות בקובץ CSV, ללא תלות ב-Swing. */
public final class QuestionRepository {

    // Several copies of the game (and several threads) may read and edit the same question file.
    // Whoever changes or reads it does that under two locks: this one for the threads of this
    // program, and an operating-system lock on a ".lock" file next to the CSV for the other copies.
    private static final Object THREAD_LOCK = new Object();
    private static final long LOCK_WAIT_MILLIS = 5_000;
    private static int lockDepth;      // how many times the running thread holds the lock (guarded by THREAD_LOCK)

    private static final String[] COLUMNS = {
            "QuestionID", "Difficulty", "Architectural pattern", "Question",
            "Answer 1", "Answer 2", "Answer 3", "Answer 4",
            "Correct answer (1-4)", "Advantages / disadvantages covered", "Source"
    };

    private QuestionRepository() { }

    /**
     * נתיב הקובץ הפעיל - תמיכה גם ב-Eclipse וגם בהרצה מקובץ JAR.
     * כשהקובץ לא קיים, בהרצה מ-JAR הוא ייווצר ליד ה-JAR (כמו קובץ ההיסטוריה),
     * ואחרת בתיקיית העבודה.
     */
    public static Path getProjectCsvPath() {
        Path csvPath = Path.of(System.getProperty("user.dir"),
                "data", "questions_Husky.csv");
        try {
            Path codeLocation = Path.of(QuestionRepository.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI());
            Path baseDirectory = codeLocation.getParent();
            if (baseDirectory != null) {
                Path candidate = baseDirectory.resolve("data")
                        .resolve("questions_Husky.csv");
                if (Files.isRegularFile(candidate) || Files.isRegularFile(codeLocation)) {
                    csvPath = candidate;
                }
            }
        } catch (Exception ignored) {
            // אם לא ניתן לזהות את מיקום ההרצה, משתמשים בתיקיית העבודה.
        }
        return csvPath;
    }

    /**
     * יוצר את קובץ השאלות עם שורת הכותרת בלבד אם הוא חסר או ריק: 0 בתים, או רק רווחים,
     * שורות ריקות ו-BOM (כך נשמר קובץ שמחקו ממנו הכול, למשל בפנקס רשימות).
     * קובץ שיש בו תוכן אחר לעולם אינו נדרס, גם אם הוא פגום.
     * היצירה מתבצעת תחת הנעילה של הקובץ, כך ששני עותקים של המשחק לא יוצרים אותו יחד.
     *
     * @return true אם הקובץ נוצר עכשיו
     */
    public static boolean ensureCsvExists(Path file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("CSV path is required");
        }
        return underLock(file, () -> {
            Path absolute = file.toAbsolutePath();
            if (Files.exists(absolute) && !Files.isRegularFile(absolute)) {
                throw new IOException("The question file path is not a file: " + absolute);
            }
            if (Files.isRegularFile(absolute) && !isBlank(absolute)) {
                return false;
            }
            Files.createDirectories(absolute.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(absolute, StandardCharsets.UTF_8)) {
                // BOM כמו בשמירה הרגילה, כדי ש-Excel יפתח את הקובץ כ-UTF-8.
                writer.write('\uFEFF');
                writeCsvRow(writer, List.of(COLUMNS));
            }
            return true;
        });
    }

    /** true אם בקובץ אין שום תו חוץ מ-BOM, רווחים ושורות ריקות. */
    private static boolean isBlank(Path file) throws IOException {
        if (Files.size(file) > 4096) {
            return false;   // קובץ גדול תמיד מכיל תוכן; לא קוראים אותו כאן
        }
        String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return content.replace("\uFEFF", "").isBlank();
    }

    /** יוצר את קובץ השאלות של המשחק אם הוא חסר. */
    public static boolean ensureProjectCsvExists() throws IOException {
        return ensureCsvExists(getProjectCsvPath());
    }

    public static List<Question> loadProjectQuestions() throws IOException {
        Path file = getProjectCsvPath();
        return withLock(file, false, () -> loadFromCsv(file));
    }

    /** טעינת שאלות המשחק תוך איסוף דיווחים על רשומות פגומות. */
    public static List<Question> loadProjectQuestions(List<String> warnings) throws IOException {
        Path file = getProjectCsvPath();
        // מנגנון הנעילה הקיים נשמר ללא שינוי.
        return withLock(file, false, () -> loadFromCsv(file, warnings));
    }

    /**
     * Runs the action while no other thread or copy of the game reads or changes the question file
     * (a thread that already holds the lock may ask again). If another copy keeps the file for too
     * long, the action is not run and an IOException says so.
     */
    public static <T> T underLock(Path file, Callable<T> action) throws IOException {
        return withLock(file, true, action);
    }

    private static <T> T withLock(Path file, boolean required, Callable<T> action) throws IOException {
        synchronized (THREAD_LOCK) {
            FileChannel channel = null;
            FileLock lock = null;
            boolean held = lockDepth > 0;
            try {
                if (!held) {
                    try {
                        Path lockFile = lockFileFor(file);
                        Files.createDirectories(lockFile.getParent());
                        channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                        lock = acquire(channel);
                    } catch (IOException cannotLock) {
                        if (required || channel != null) {
                            throw cannotLock;
                        }
                    }
                }
                lockDepth++;
                try {
                    return action.call();
                } finally {
                    lockDepth--;
                }
            } catch (IOException | RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException(e);
            } finally {
                if (lock != null) {
                    lock.release();
                }
                if (channel != null) {
                    channel.close();
                }
            }
        }
    }

    /**
     * The lock file lives in the temporary folder of the computer, not next to the question file:
     * nothing is left in the project, and it also works when the game runs from a folder that
     * cannot be written. Every copy of the game works out the same name from the path of the file.
     */
    private static Path lockFileFor(Path file) {
        String key = file.toAbsolutePath().normalize().toString();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            key = key.toLowerCase(Locale.ROOT);
        }
        return Path.of(System.getProperty("java.io.tmpdir"), "ludo-locks",
                "questions-" + (key.hashCode() & 0xffffffffL) + ".lock");
    }

    private static FileLock acquire(FileChannel channel) throws IOException {
        long deadline = System.nanoTime() + LOCK_WAIT_MILLIS * 1_000_000L;
        while (true) {
            FileLock lock = channel.tryLock();
            if (lock != null) {
                return lock;
            }
            if (System.nanoTime() > deadline) {
                throw new IOException("The question file is being used by another copy of the game");
            }
            try {
                Thread.sleep(15);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("Waiting for the question file was interrupted");
            }
        }
    }

    /** השיטה המקורית נשארת זמינה לכל מחלקות המשחק והבדיקות. */
    public static List<Question> loadFromCsv(Path file) throws IOException {
        List<String> warnings = new ArrayList<>();
        List<Question> questions = loadFromCsv(file, warnings);
        if (!warnings.isEmpty()) {
            throw new IOException(warnings.get(0));
        }
        return questions;
    }

    /** מדלגת על רשומות פגומות ומחזירה את פרטי השגיאות למי שקורא למתודה. */
    public static List<Question> loadFromCsv(Path file, List<String> warnings)
            throws IOException {
        // שני מסלולי הטעינה משתמשים באותה ולידציה של הרשומה המלאה.
        // המשחק מקבל רק את ישות השאלה, ללא שדות הניהול.
        List<Question> questions = new ArrayList<>();
        for (QuestionRecord record : loadRecordsFromCsv(file, warnings)) {
            questions.add(record.getQuestion());
        }
        return questions;
    }

    /** קריאת כל 11 העמודות לצורך עריכה ללא איבוד שדות נוספים. */
    public static List<QuestionRecord> loadRecordsFromCsv(Path file)
            throws IOException {
        List<String> warnings = new ArrayList<>();
        List<QuestionRecord> records = loadRecordsFromCsv(file, warnings);
        if (!warnings.isEmpty()) throw new IOException(warnings.get(0));
        return records;
    }

    /** Loads valid management rows and reports malformed rows without changing the file. */
    public static List<QuestionRecord> loadRecordsFromCsv(Path file, List<String> warnings)
            throws IOException {
        List<List<String>> rows = readRows(file);
        List<String> header = rows.get(0);
        requireColumns(header, COLUMNS);
        List<QuestionRecord> records = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            try {
                checkRowSize(row, header, i + 1);
                int id = Integer.parseInt(get(row, header, "QuestionID"));
                QuestionRecord record = new QuestionRecord(id, toQuestion(row, header, i + 1),
                        get(row, header, "Architectural pattern"),
                        get(row, header, "Advantages / disadvantages covered"),
                        get(row, header, "Source"));
                if (!ids.add(id)) throw new IllegalArgumentException("Duplicate QuestionID: " + id);
                records.add(record);
            } catch (IOException | IllegalArgumentException ex) {
                warnings.add("Invalid CSV record " + (i + 1) + ": " + ex.getMessage());
            }
        }
        return records;
    }

    /**
     * שמירה בטוחה: כתיבה לקובץ זמני והחלפת הקובץ המקורי רק בסיום.
     * כך כישלון בכתיבה לא משאיר CSV שנכתב חלקית.
     */
    public static void saveRecordsToCsv(Path file, List<QuestionRecord> records)
            throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("File and non-empty question list are required");
        }
        underLock(file, () -> {
            saveRecordsToCsvLocked(file, records);
            return null;
        });
    }

    private static void saveRecordsToCsvLocked(Path file, List<QuestionRecord> records)
            throws IOException {
        if (file == null || records == null || records.isEmpty()) {
            throw new IllegalArgumentException("File and non-empty question list are required");
        }
        Set<Integer> ids = new HashSet<>();
        Set<String> texts = new HashSet<>();
        for (QuestionRecord record : records) {
            if (record == null || !ids.add(record.getId())) {
                throw new IllegalArgumentException("Invalid or duplicate question ID");
            }
            String normalized = record.getQuestion().getText()
                    .trim().toLowerCase(Locale.ROOT);
            if (!texts.add(normalized)) {
                throw new IllegalArgumentException("Duplicate question text");
            }
        }

        Path absolute = file.toAbsolutePath();
        Path directory = absolute.getParent();
        if (directory == null || !Files.isDirectory(directory)) {
            throw new IOException("Question data directory does not exist");
        }
        Path temporary = Files.createTempFile(directory, "questions_", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(
                    temporary, StandardCharsets.UTF_8)) {
                // BOM תומך גם בפתיחת UTF-8 בעברית באמצעות Excel.
                writer.write('\uFEFF');
                writeCsvRow(writer, List.of(COLUMNS));
                for (QuestionRecord record : records) {
                    Question q = record.getQuestion();
                    String[] answers = q.getOptions();
                    writeCsvRow(writer, List.of(
                            Integer.toString(record.getId()),
                            q.getDifficulty(), record.getArchitecturalPattern(),
                            q.getText(), answers[0], answers[1],
                            answers[2], answers[3],
                            Integer.toString(q.getCorrectIndex() + 1),
                            record.getCoverage(), record.getSource()));
                }
            }
            // בדיקת קריאה מחדש לפני החלפת קובץ השאלות.
            if (loadRecordsFromCsv(temporary).size() != records.size()) {
                throw new IOException("Question CSV verification failed");
            }
            try {
                Files.move(temporary, absolute,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, absolute,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void writeCsvRow(BufferedWriter writer, List<String> fields)
            throws IOException {
        for (int i = 0; i < fields.size(); i++) {
            if (i != 0) writer.write(',');
            String value = fields.get(i) == null ? "" : fields.get(i);
            if (value.contains(",") || value.contains("\"")
                    || value.contains("\n") || value.contains("\r")) {
                writer.write('"');
                writer.write(value.replace("\"", "\"\""));
                writer.write('"');
            } else {
                writer.write(value);
            }
        }
        writer.newLine();
    }

    private static List<List<String>> readRows(Path file) throws IOException {
        List<List<String>> rows;
        try (PushbackReader reader = new PushbackReader(
                Files.newBufferedReader(file, StandardCharsets.UTF_8), 1)) {
            rows = parseCsv(reader);
        }
        if (rows.isEmpty()) {
            throw new IOException("Question CSV is empty: " + file);
        }
        List<String> header = rows.get(0);
        if (!header.isEmpty()) {
            header.set(0, header.get(0).replace("\uFEFF", ""));
        }
        return rows;
    }

    private static void requireColumns(List<String> header, String... required)
            throws IOException {
        for (String column : required) {
            if (!header.contains(column)) {
                throw new IOException("Missing required CSV column: " + column);
            }
        }
    }

    private static void checkRowSize(List<String> row, List<String> header,
            int recordNumber) throws IOException {
        if (row.size() != header.size()) {
            throw new IOException("Invalid number of columns at CSV record "
                    + recordNumber);
        }
    }

    private static Question toQuestion(List<String> row, List<String> header,
            int recordNumber) throws IOException {
        try {
            String[] options = {
                    get(row, header, "Answer 1"), get(row, header, "Answer 2"),
                    get(row, header, "Answer 3"), get(row, header, "Answer 4")
            };
            int answer = Integer.parseInt(
                    get(row, header, "Correct answer (1-4)"));
            if (answer < 1 || answer > 4) {
                throw new IllegalArgumentException("Answer must be 1-4");
            }
            return new Question(get(row, header, "Question"), options,
                    answer - 1, get(row, header, "Difficulty"));
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid question in CSV record "
                    + recordNumber, ex);
        }
    }

    private static String get(List<String> row, List<String> header,
            String column) {
        return row.get(header.indexOf(column)).trim();
    }

    /** מפענח CSV כולל פסיקים, מירכאות וירידות שורה בתוך שדה. */
    private static List<List<String>> parseCsv(PushbackReader reader)
            throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean insideQuotes = false;
        boolean hasData = false;
        int c;
        while ((c = reader.read()) != -1) {
            hasData = true;
            if (c == '"') {
                if (insideQuotes) {
                    int next = reader.read();
                    if (next == '"') {
                        cell.append('"');
                    } else {
                        insideQuotes = false;
                        if (next != -1) reader.unread(next);
                    }
                } else if (cell.length() == 0) {
                    insideQuotes = true;
                } else {
                    throw new IOException("Unexpected quote in CSV field");
                }
            } else if (c == ',' && !insideQuotes) {
                currentRow.add(cell.toString());
                cell.setLength(0);
            } else if ((c == '\n' || c == '\r') && !insideQuotes) {
                if (c == '\r') {
                    int next = reader.read();
                    if (next != '\n' && next != -1) reader.unread(next);
                }
                currentRow.add(cell.toString());
                rows.add(currentRow);
                currentRow = new ArrayList<>();
                cell.setLength(0);
                hasData = false;
            } else {
                cell.append((char) c);
            }
        }
        if (insideQuotes) throw new IOException("Unclosed quoted field in CSV");
        if (hasData) {
            currentRow.add(cell.toString());
            rows.add(currentRow);
        }
        return rows;
    }
}
