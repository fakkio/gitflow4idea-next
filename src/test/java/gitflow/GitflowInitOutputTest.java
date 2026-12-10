package gitflow;

import com.intellij.execution.process.ProcessOutputTypes;
import com.intellij.openapi.util.Key;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class GitflowInitOutputTest {

    private final List<String> received = new ArrayList<>();

    private final GitflowInitOutput output = new GitflowInitOutput(options(), new GitflowInitOutput.Receiver() {
        @Override
        public void onLine(String line, Key outputType) {
            received.add((ProcessOutputTypes.STDERR.equals(outputType) ? "stderr: " : "stdout: ") + line);
        }

        @Override
        public void onAnswer(String answer) {
            received.add("answer: " + answer);
        }
    });

    @Test
    public void passesOnALineOnceItIsComplete() {
        output.onText("Fatal: Local branch 'pr", ProcessOutputTypes.STDERR);
        output.onText("od' does not exist.\nNext", ProcessOutputTypes.STDERR);

        assertEquals(List.of("stderr: Fatal: Local branch 'prod' does not exist."), received);
    }

    @Test
    public void passesOnTheTextAfterTheLastLineBreakOfEachStreamWhenTheProcessEnds() {
        output.onText("Initialized", ProcessOutputTypes.STDOUT);
        output.onText("Fatal: Not a git repo", ProcessOutputTypes.STDERR);

        output.onTerminated();

        assertEquals(List.of("stdout: Initialized", "stderr: Fatal: Not a git repo"), received);
    }

    @Test
    public void answersAPromptAfterPassingItOnAsALine() {
        output.onText("Which branch should be used for bringing forth production releases?\n   - main\n"
                + "Branch name for production releases: [main] ", ProcessOutputTypes.STDOUT);

        assertEquals(List.of(
                "stdout: Which branch should be used for bringing forth production releases?",
                "stdout:    - main",
                "stdout: Branch name for production releases: [main] ",
                "answer: prod"), received);
    }

    @Test
    public void ignoresTheSystemTextOfTheProcessHandler() {
        output.onText("git flow init -f\n", ProcessOutputTypes.SYSTEM);
        output.onTerminated();

        assertEquals(List.of(), received);
    }

    private static GitflowInitOptions options() {
        GitflowInitOptions options = new GitflowInitOptions();
        options.setProductionBranch("prod");
        options.setDevelopmentBranch("dev");
        options.setFeaturePrefix("feat/");
        options.setBugfixPrefix("fix/");
        options.setReleasePrefix("rel/");
        options.setHotfixPrefix("hot/");
        options.setSupportPrefix("sup/");
        options.setVersionPrefix("v");
        return options;
    }
}
