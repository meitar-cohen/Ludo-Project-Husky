import org.junit.runner.RunWith;
import org.junit.runners.Suite;

/**
 * Runs the JUnit tests of all the team members together (iteration 3).
 * Run from the project root, so the question file in data/ is found.
 */
@RunWith(Suite.class)
@Suite.SuiteClasses({
    QuestionControllerTest.class,
    SurpriseEngineTest.class,
    SurpriseAnimationTest.class,
    TurnControllerTest.class,
    MovementControllerTest.class,
    QuestionFileCreationTest.class,
    TutorialControllerTest.class,
    AcademyPanelTest.class,
    AcademyRulebookTest.class,
    MvcArchitectureTest.class
})
public class AllJUnitTests {
}
