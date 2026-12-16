import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import Controller.QuestionManagementController;
import Model.Question;
import Model.QuestionRecord;
import Model.QuestionRepository;

/**
 * Several admin windows and several copies of the game may edit the question file at the same
 * moment. Every change must be kept, nothing may be overwritten, no two questions may get the same
 * id, the file must always be a whole valid CSV, and a file that stays busy must give an error
 * message, not a hang. Everything runs on a temporary copy of the question file.
 *
 * <p>The same class is also the child process: {@code child <csv> <questions> <tag>} adds questions,
 * {@code hold <csv> <millis>} holds the lock of the question file.
 */
public final class ConcurrentQuestionCsvCheck {
    private ConcurrentQuestionCsvCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Question question(String text) {
        return new Question(text, new String[]{"One", "Two", "Three", "Four"}, 1, "Easy");
    }

    private static void add(QuestionManagementController controller, String text) throws IOException {
        controller.add(question(text), "Concurrency", "added by a test", "test");
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) {
            runChild(Path.of(args[1]), Integer.parseInt(args[2]), args[3]);
            return;
        }
        if (args.length > 0 && args[0].equals("hold")) {
            runHolder(Path.of(args[1]), Long.parseLong(args[2]));
            return;
        }

        Path folder = Files.createTempDirectory("ludo-concurrent-questions-");
        try {
            Path csv = folder.resolve("questions_Husky.csv");
            Files.copy(QuestionRepository.getProjectCsvPath(), csv, StandardCopyOption.REPLACE_EXISTING);
            int original = QuestionRepository.loadRecordsFromCsv(csv).size();

            staleWindow(csv);
            threads(csv);
            processes(csv);
            busyFile(csv);
            check(QuestionRepository.loadRecordsFromCsv(csv).size() >= original, "the file is still a valid CSV");
        } finally {
            try (var files = Files.list(folder)) {
                files.forEach(file -> file.toFile().delete());
            }
            Files.deleteIfExists(folder);
        }
        System.out.println("All concurrent question file checks passed.");
        System.exit(0);
    }

    // ------------------------------------------------------------------ two windows, one stale

    private static void staleWindow(Path csv) throws Exception {
        QuestionManagementController first = new QuestionManagementController(csv);
        QuestionManagementController second = new QuestionManagementController(csv);   // both loaded the same content
        int before = first.getQuestions().size();
        add(first, "Added by the first window");
        add(second, "Added by the second window, which had not seen the first change");
        List<QuestionRecord> records = QuestionRepository.loadRecordsFromCsv(csv);
        check(records.size() == before + 2, "both questions are in the file, not only the last one");
        Set<Integer> ids = new HashSet<>();
        for (QuestionRecord record : records) ids.add(record.getId());
        check(ids.size() == records.size(), "the two new questions have different ids");
        check(second.getQuestions().size() == before + 2, "the second window now shows the first change too");

        // the first window deletes a question that the second window already deleted: a normal message
        int victim = records.get(records.size() - 1).getId();
        first.delete(victim);
        boolean refused = false;
        try {
            second.delete(victim);
        } catch (IllegalArgumentException expected) {
            refused = true;
        }
        check(refused, "deleting a question that is already gone is refused with a message");
        check(QuestionRepository.loadRecordsFromCsv(csv).size() == before + 1, "nothing else was changed");
        System.out.println("PASS - a window that is not up to date never overwrites the changes of another");
    }

    // ------------------------------------------------------------------ threads of one program

    private static void threads(Path csv) throws Exception {
        int before = QuestionRepository.loadRecordsFromCsv(csv).size();
        int threads = 6, each = 5;
        List<String> errors = new ArrayList<>();
        CountDownLatch go = new CountDownLatch(1), done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            int id = t;
            new Thread(() -> {
                try {
                    QuestionManagementController controller = new QuestionManagementController(csv);
                    go.await();
                    for (int q = 0; q < each; q++) {
                        add(controller, "Thread " + id + " question " + q);
                    }
                } catch (Exception e) {
                    synchronized (errors) {
                        errors.add(e.toString());
                    }
                } finally {
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        check(errors.isEmpty(), "no thread got an error: " + errors);
        verify(csv, before + threads * each, "Thread ", threads * each);
        System.out.println("PASS - " + threads + " threads adding questions at once: all " + threads * each + " kept");
    }

    // ------------------------------------------------------------------ separate copies of the game

    private static void processes(Path csv) throws Exception {
        int before = QuestionRepository.loadRecordsFromCsv(csv).size();
        int copies = 4, each = 5;
        List<Process> running = new ArrayList<>();
        for (int c = 0; c < copies; c++) {
            running.add(new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
                    "ConcurrentQuestionCsvCheck", "child", csv.toString(), String.valueOf(each), "Copy" + c)
                    .redirectErrorStream(true).start());
        }
        for (Process process : running) {
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            check(process.waitFor() == 0, "a copy of the game failed: " + output);
        }
        verify(csv, before + copies * each, "Copy", copies * each);
        System.out.println("PASS - " + copies + " copies of the game adding questions at once: all " + copies * each + " kept");
    }

    // ------------------------------------------------------------------ a file that stays busy

    private static void busyFile(Path csv) throws Exception {
        QuestionManagementController controller = new QuestionManagementController(csv);
        int before = QuestionRepository.loadRecordsFromCsv(csv).size();
        Process holder = new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
                "ConcurrentQuestionCsvCheck", "hold", csv.toString(), "9000").redirectErrorStream(true).start();
        var out = new java.io.BufferedReader(new java.io.InputStreamReader(holder.getInputStream(), StandardCharsets.UTF_8));
        check(waitForLocked(out), "another copy holds the question file");
        long start = System.nanoTime();
        boolean refused = false;
        try {
            add(controller, "Added while the file is busy");
        } catch (IOException expected) {
            refused = expected.getMessage().contains("another copy");
        }
        double seconds = (System.nanoTime() - start) / 1e9;
        check(refused, "a busy file gives an error message");
        check(seconds < 12, "the wait is limited, not a hang: " + seconds);
        check(QuestionRepository.loadRecordsFromCsv(csv).size() == before, "nothing was written while the file was busy");
        holder.destroy();
        holder.waitFor();
        add(controller, "Added after the file was free");
        check(QuestionRepository.loadRecordsFromCsv(csv).size() == before + 1, "works again when the file is free");
        System.out.println("PASS - a busy file gives an error message after a short wait, and works again when free");
    }

    // ------------------------------------------------------------------ the file after the storm

    private static void verify(Path csv, int expectedTotal, String prefix, int expectedNew) throws Exception {
        List<QuestionRecord> records = QuestionRepository.loadRecordsFromCsv(csv);    // throws if the CSV is broken
        check(records.size() == expectedTotal, "no question lost: " + records.size() + " of " + expectedTotal);
        Set<Integer> ids = new HashSet<>();
        Set<String> texts = new HashSet<>();
        int mine = 0;
        for (QuestionRecord record : records) {
            ids.add(record.getId());
            texts.add(record.getQuestion().getText());
            if (record.getQuestion().getText().startsWith(prefix)) mine++;
        }
        check(ids.size() == records.size(), "no two questions share an id");
        check(texts.size() == records.size(), "no question appears twice");
        check(mine == expectedNew, "every new question is there: " + mine + " of " + expectedNew);
        try (var files = Files.list(csv.getParent())) {
            check(files.noneMatch(file -> file.getFileName().toString().endsWith(".tmp")), "no temporary file is left behind");
        }
    }

    // ------------------------------------------------------------------ the child processes

    private static void runChild(Path csv, int count, String tag) throws Exception {
        QuestionManagementController controller = new QuestionManagementController(csv);
        for (int q = 0; q < count; q++) {
            add(controller, tag + " question " + q);
        }
        System.exit(0);
    }

    private static void runHolder(Path csv, long millis) throws Exception {
        // holds the file with the real locking code of the program
        QuestionRepository.underLock(csv, () -> {
            System.out.println("LOCKED");
            System.out.flush();
            Thread.sleep(millis);
            return null;
        });
        System.exit(0);
    }

    private static String java() {
        return System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
    }

    /**
     * Waits for the "LOCKED" line of the holding copy. The JVM can print notes before it (for
     * example "Picked up JAVA_TOOL_OPTIONS" when that variable is set on the computer), and the
     * holder's error output is merged into its output, so those lines are skipped.
     */
    private static boolean waitForLocked(java.io.BufferedReader out) throws IOException {
        String line;
        while ((line = out.readLine()) != null) {
            if (line.trim().equals("LOCKED")) {
                return true;
            }
        }
        return false;
    }
}
