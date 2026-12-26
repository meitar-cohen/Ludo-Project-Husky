import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Runs automatic checks in separate JVMs and temporary project copies. */
public final class TestRunner {
    private static final int TIMEOUT_SECONDS = 120;

    // Explicit list: update when adding an automatic check.
    // Manual visual checks and the TestPlayers helper are not automatic checks.
    private static final String[] CHECKS = {
        "AdminAuthenticationCheck",
        "AdminNavigationCheck",
        "ArrowPassThroughCheck",
        "BoardArrowGeometryCheck",
        "BoardPathCheck",
        "BoardRouteStructureCheck",
        "BoardVisibilityCheck",
        "CameraAngleCheck",
        "CaptureAndProtectionCheck",
        "CaptureKickCheck",
        "CastleChoiceCheck",
        "CastleCountCheck",
        "CastleRuleAcceptanceCheck",
        "CastleViewAcceptanceCheck",
        "CommandPatternCheck",
        "ConcurrentHistoryCheck",
        "ConcurrentQuestionCsvCheck",
        "DiceAndTurnRulesCheck",
        "DoubleBlockCheck",
        "ExactHomeFinishRulesCheck",
        "ExactHomeFinishViewCheck",
        "GameControllerQuestionCheck",
        "GameControllerQuestionFactoryIntegrationCheck",
        "GameControllerSingletonCheck",
        "GameHistoryCheck",
        "GameQuestionSquarePlacementCheck",
        "HistorySingletonCheck",
        "HomeEntryRuleCheck",
        "HomeEntryScreenCheck",
        "HomeInnerRouteAcceptanceCheck",
        "HomePathCheck",
        "HomePathPositionCheck",
        "HomePathUIFullAcceptanceCheck",
        "HomePathViewCheck",
        "HomePathZeroRollCheck",
        "HomeScreenCheck",
        "HomeScreenCheck pages",
        "HomeScreenCheck sound",
        "HomeScreenCheck turn",
        "HomeScreenCheck simple",
        "InnerPathArrowCheck",
        "Iteration1IntegrationCheck",
        "Iteration1UiRegressionCheck",
        "NoLegalMoveRulesCheck",
        "NoLegalMoveViewCheck",
        "ObserverSyncCheck",
        "PlayerValidationCheck",
        "PodiumCheck",
        "QuestionBank30ValidationCheck",
        "QuestionBankCheck",
        "QuestionControllerUmlCheck",
        "QuestionEditorDialogIntegrationCheck",
        "QuestionEventCreatorCheck",
        "QuestionLandingSelectionCheck",
        "QuestionManagementCrudCheck",
        "QuestionManagementScreenFlowCheck",
        "QuestionMoveTargetCheck",
        "QuestionMovementIntegrationCheck",
        "QuestionRepositoryCheck",
        "QuestionSystemRegressionCheck",
        "QuickRulesDialogCheck",
        "RandomSquaresCheck",
        "ResponseTimeCheck",
        "SpecialSquareActivationCheck",
        "SquareQuestionDifficultyCheck",
        "SquaresCountCheck",
        "StepCalculationCheck",
        "StepZeroAcceptanceCheck",
        "SurpriseBlockCheck",
        "SurpriseBoardSyncCheck",
        "SurpriseBoundaryCasesCheck",
        "SurpriseControllerIntegrationCheck",
        "SurpriseDoubleBlockIntegrationCheck",
        "SurpriseFinalRegressionCheck",
        "SurpriseMovementRuleCheck",
        "SurprisePresentationSmokeCheck",
        "SurpriseProbabilityCheck",
        "SurpriseStage3RegressionCheck",
        "SurpriseStrategyCheck",
        "SurpriseTurnRulesCheck",
        "SurpriseTurnSequenceCheck",
        "ThemeCatalogCheck",
        "TurnFlowAcceptanceCheck",
        "TurnSquareEventCheck",
        "UndoMoveCheck",
        "WorldIntroCheck",
        "GameControllerQuestionCheck ui"
    };

    // These checks get the pictures of the igloo; all the others work with the simple menu.
    private static final List<String> CHECKS_IN_IGLOO = List.of("HomeScreenCheck", "HomeScreenCheck pages",
            "HomeScreenCheck sound", "HomeScreenCheck turn", "AdminNavigationCheck");

    private TestRunner() { }

    public static void main(String[] args) throws Exception {
        Path project = Path.of("").toAbsolutePath().normalize();
        Path production = project.resolve("bin");
        Path tests = project.resolve("bin-test");
        if (!Files.isDirectory(production) || !Files.isDirectory(tests)) {
            throw new IllegalStateException("Build the project in Eclipse before running TestRunner.");
        }
        if (!Files.isRegularFile(project.resolve("data/questions_Husky.csv"))) {
            throw new IllegalStateException("Run TestRunner from the project root with the question CSV present.");
        }
        // Separate JVMs isolate Singleton state; temporary copies isolate persistent files.
        List<String> failed = new ArrayList<>();
        int passed = 0;
        for (String check : CHECKS) {
            System.out.println("\n=== " + check + " ===");
            Path isolated = Files.createTempDirectory("ludo-test-");
            try {
                copyTree(production, isolated.resolve("bin"));
                copyTree(tests, isolated.resolve("bin-test"));
                copyTree(project.resolve("data"), isolated.resolve("data"));
                Files.createDirectories(isolated.resolve("resources"));
                for (String resource : new String[]{"app-icon.png", "admin-auth.properties"}) {
                    Path sourceResource = project.resolve("resources").resolve(resource);
                    if (Files.isRegularFile(sourceResource)) {
                        Files.copy(sourceResource, isolated.resolve("resources").resolve(resource));
                    }
                }
                if (CHECKS_IN_IGLOO.contains(check)) {
                    copyTree(project.resolve("resources/igloo"), isolated.resolve("resources/igloo"));
                }
                Path home = Files.createDirectory(isolated.resolve("home"));
                String javaExecutable = Path.of(System.getProperty("java.home"), "bin",
                        File.separatorChar == '\\' ? "java.exe" : "java").toString();
                String classpath = isolated.resolve("bin") + File.pathSeparator
                        + isolated.resolve("bin-test");
                String[] parts = check.split(" ");
                List<String> command = new ArrayList<>(List.of(javaExecutable, "-Duser.home=" + home,
                        "-cp", classpath, parts[0]));
                for (int i = 1; i < parts.length; i++) command.add(parts[i]);
                Process process = new ProcessBuilder(command).directory(isolated.toFile())
                        .inheritIO().start();
                if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    process.descendants().forEach(ProcessHandle::destroyForcibly);
                    process.destroyForcibly();
                    process.waitFor();
                    failed.add(check + " (timeout)");
                    System.out.println("FAIL - timeout after " + TIMEOUT_SECONDS + " seconds");
                } else if (process.exitValue() != 0) {
                    failed.add(check + " (exit " + process.exitValue() + ")");
                    System.out.println("FAIL - exit code " + process.exitValue());
                } else {
                    passed++;
                    System.out.println("PASS - " + check);
                }
            } catch (IOException e) {
                failed.add(check + " (I/O error: " + e.getMessage() + ")");
                System.out.println("FAIL - " + e);
            } finally {
                try {
                    deleteTree(isolated);
                } catch (IOException e) {
                    System.err.println("WARNING - could not remove temporary test directory: " + isolated);
                }
            }
        }
        System.out.println("\n=== FINAL SUMMARY ===");
        System.out.println("Total: " + CHECKS.length);
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed.size());
        for (String failure : failed) System.out.println("FAIL - " + failure);
        System.out.println("Manual (not run): QuestionDialogManualTest, QuestionManagementViewPreview");
        if (!failed.isEmpty()) System.exit(1);
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path source : walk.toList()) {
                Path target = to.resolve(from.relativize(source));
                if (Files.isDirectory(source)) Files.createDirectories(target);
                else Files.copy(source, target);
            }
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
