import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Static MVC architecture checks across production sources in {@code src/}.
 * Ensures layer boundaries remain intact across refactors and new features.
 */
public class MvcArchitectureTest {

    private static final Path SRC_ROOT = Path.of("src");

    private static final Pattern IMPORT_MODEL =
            Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?Model\\.");
    private static final Pattern QUALIFIED_MODEL =
            Pattern.compile("\\bModel\\.[A-Z]\\w*");

    private static final Pattern IMPORT_VIEW_OR_CONTROLLER =
            Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?(?:View|Controller)\\.");
    private static final Pattern QUALIFIED_VIEW_OR_CONTROLLER =
            Pattern.compile("\\b(?:View|Controller)\\.[A-Z]\\w*");

    private static final Pattern IMPORT_SWING =
            Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?javax\\.swing\\.");
    private static final Pattern QUALIFIED_SWING =
            Pattern.compile("\\bjavax\\.swing\\.[A-Za-z_]\\w*");

    private static final Pattern IMPORT_MVC_LAYERS =
            Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?(?:Model|View|Controller)\\.");
    private static final Pattern QUALIFIED_MVC_LAYERS =
            Pattern.compile("\\b(?:Model|View|Controller)\\.[A-Z]\\w*");

    @Test
    public void viewDoesNotDependOnModel() throws IOException {
        List<String> violations = findViolations(
                SRC_ROOT.resolve("View"),
                "View must not depend on Model",
                IMPORT_MODEL,
                QUALIFIED_MODEL);
        assertNoViolations(violations);
    }

    @Test
    public void modelDoesNotDependOnViewOrController() throws IOException {
        List<String> violations = findViolations(
                SRC_ROOT.resolve("Model"),
                "Model must not depend on View or Controller",
                IMPORT_VIEW_OR_CONTROLLER,
                QUALIFIED_VIEW_OR_CONTROLLER);
        assertNoViolations(violations);
    }

    @Test
    public void modelDoesNotDependOnSwing() throws IOException {
        List<String> violations = findViolations(
                SRC_ROOT.resolve("Model"),
                "Model must not depend on Swing UI classes",
                IMPORT_SWING,
                QUALIFIED_SWING);
        assertNoViolations(violations);
    }

    @Test
    public void enumsDoNotDependOnMvcLayers() throws IOException {
        List<String> violations = findViolations(
                SRC_ROOT.resolve("Enums"),
                "Enums must remain independent of Model, View, and Controller",
                IMPORT_MVC_LAYERS,
                QUALIFIED_MVC_LAYERS);
        assertNoViolations(violations);
    }

    @Test
    public void productionSourcesDeclareMatchingPackage() throws IOException {
        List<String> violations = new ArrayList<>();
        for (String layer : List.of("Model", "View", "Controller", "Enums")) {
            Pattern expectedPackage = Pattern.compile("(?m)^\\s*package\\s+" + layer + "\\s*;");
            for (Path file : javaFilesIn(SRC_ROOT.resolve(layer))) {
                String code = stripCommentsAndLiterals(Files.readString(file, StandardCharsets.UTF_8));
                if (!expectedPackage.matcher(code).find()) {
                    violations.add(file + ": missing 'package " + layer + ";'");
                }
            }
        }
        assertNoViolations(violations);
    }

    @Test
    public void scannerIgnoresCommentsAndStringsButCatchesRealImports() {
        String safeSample =
                "package View;\n"
                + "// Previously used Model.Board here\n"
                + "/* import Model.Game; */\n"
                + "class Sample { String note = \"import Model.Player; Model.Piece\"; }\n";
        String cleanedSafe = stripCommentsAndLiterals(safeSample);
        assertFalse(IMPORT_MODEL.matcher(cleanedSafe).find());
        assertFalse(QUALIFIED_MODEL.matcher(cleanedSafe).find());

        String violatingImport = "package View;\nimport Model.Board;\nclass Bad {}\n";
        assertTrue(IMPORT_MODEL.matcher(stripCommentsAndLiterals(violatingImport)).find());

        String violatingQualified = "package View;\nclass Bad { Object x = Model.Board.class; }\n";
        assertTrue(QUALIFIED_MODEL.matcher(stripCommentsAndLiterals(violatingQualified)).find());
    }

    private static List<String> findViolations(
            Path directory,
            String rule,
            Pattern... forbiddenPatterns) throws IOException {
        List<Path> files = javaFilesIn(directory);
        assertFalse("Expected Java source files under " + directory, files.isEmpty());

        List<String> violations = new ArrayList<>();
        for (Path file : files) {
            String code = stripCommentsAndLiterals(Files.readString(file, StandardCharsets.UTF_8));
            for (Pattern pattern : forbiddenPatterns) {
                Matcher matcher = pattern.matcher(code);
                if (matcher.find()) {
                    violations.add(file + ": " + rule + " (found '" + matcher.group().trim() + "')");
                    break;
                }
            }
        }
        return violations;
    }

    private static List<Path> javaFilesIn(Path directory) throws IOException {
        assertTrue("Expected directory to exist: " + directory, Files.isDirectory(directory));
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".java"))
                    .sorted(Comparator.naturalOrder())
                    .toList();
        }
    }

    private static void assertNoViolations(List<String> violations) {
        assertTrue("MVC architecture violations found:\n" + String.join("\n", violations),
                violations.isEmpty());
    }

    /**
     * Replaces Java comments, string literals, and char literals with spaces while
     * preserving newlines so regex checks only inspect executable source code.
     */
    static String stripCommentsAndLiterals(String source) {
        StringBuilder out = new StringBuilder(source.length());
        int n = source.length();
        int i = 0;
        while (i < n) {
            char c = source.charAt(i);
            char next = (i + 1 < n) ? source.charAt(i + 1) : '\0';

            if (c == '/' && next == '/') {
                i += 2;
                while (i < n && source.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (c == '/' && next == '*') {
                i += 2;
                while (i < n) {
                    if (source.charAt(i) == '\n') {
                        out.append('\n');
                    }
                    if (source.charAt(i) == '*' && i + 1 < n && source.charAt(i + 1) == '/') {
                        i += 2;
                        break;
                    }
                    i++;
                }
                continue;
            }
            if (c == '"' && next == '"' && i + 2 < n && source.charAt(i + 2) == '"') {
                i += 3;
                while (i < n) {
                    if (source.charAt(i) == '\n') {
                        out.append('\n');
                    }
                    if (source.charAt(i) == '"' && i + 2 < n
                            && source.charAt(i + 1) == '"' && source.charAt(i + 2) == '"') {
                        i += 3;
                        break;
                    }
                    i++;
                }
                out.append(' ');
                continue;
            }
            if (c == '"' || c == '\'') {
                char quote = c;
                i++;
                while (i < n) {
                    char ch = source.charAt(i);
                    if (ch == '\\' && i + 1 < n) {
                        i += 2;
                        continue;
                    }
                    if (ch == quote) {
                        i++;
                        break;
                    }
                    if (ch == '\n') {
                        out.append('\n');
                    }
                    i++;
                }
                out.append(' ');
                continue;
            }

            out.append(c);
            i++;
        }
        return out.toString();
    }
}
