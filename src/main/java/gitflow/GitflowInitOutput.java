package gitflow;

import com.intellij.execution.process.ProcessOutputType;
import com.intellij.execution.process.ProcessOutputTypes;
import com.intellij.openapi.util.Key;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads the output of git flow init, which arrives in chunks of any length: passes it on line by line and answers
 * git-flow's prompts with the options.
 */
public final class GitflowInitOutput {

    /** Receives the lines of the output and the answers sent to the prompts, in the order they happen. */
    public interface Receiver {
        void onLine(String line, Key outputType);

        void onAnswer(String answer);
    }

    private final GitflowInitOptions options;
    private final Receiver receiver;
    /** The text of each stream after its last line break. */
    private final Map<Key, StringBuilder> pending = new LinkedHashMap<>();

    public GitflowInitOutput(GitflowInitOptions options, Receiver receiver) {
        this.options = options;
        this.receiver = receiver;
    }

    public synchronized void onText(String text, Key outputType) {
        if (isSystem(outputType)) {
            return;
        }
        StringBuilder buffer = pending.computeIfAbsent(outputType, type -> new StringBuilder());
        buffer.append(text);
        int lineEnd;
        while ((lineEnd = buffer.indexOf("\n")) >= 0) {
            String line = buffer.substring(0, lineEnd);
            buffer.delete(0, lineEnd + 1);
            receiver.onLine(line, outputType);
        }

        List<String> answers = answersTo(text);
        if (!answers.isEmpty()) {
            // The prompt ends without a line break: pass it on first, so that it shows before its answer.
            passOnPending(outputType);
            for (String answer : answers) {
                receiver.onAnswer(answer);
            }
        }
    }

    /** The answers to the prompts in the text, in the order git-flow asks them. */
    private List<String> answersTo(String text) {
        List<String> answers = new ArrayList<>();
        if (containsAnyIgnoreCase(text, "name for production releases", "trunk branch")) {
            answers.add(options.getProductionBranch());
        }
        if (containsAnyIgnoreCase(text, "name for \"next release\"", "name for development")) {
            answers.add(options.getDevelopmentBranch());
        }
        if (containsAnyIgnoreCase(text, "feature branches", "feature branch prefix", "feature prefix")) {
            answers.add(options.getFeaturePrefix());
        }
        if (containsAnyIgnoreCase(text, "bugfix branches", "bugfix branch prefix", "bugfix prefix")) {
            answers.add(options.getBugfixPrefix());
        }
        if (containsAnyIgnoreCase(text, "release branches", "release branch prefix", "release prefix")) {
            answers.add(options.getReleasePrefix());
        }
        if (containsAnyIgnoreCase(text, "hotfix branches", "hotfix branch prefix", "hotfix prefix")) {
            answers.add(options.getHotfixPrefix());
        }
        if (containsAnyIgnoreCase(text, "support branches", "support branch prefix", "support prefix")) {
            answers.add(options.getSupportPrefix());
        }
        if (containsAnyIgnoreCase(text, "version tag", "tag prefix")) {
            answers.add(options.getVersionPrefix());
        }
        if (text.contains("Hooks and filters")) {
            answers.add("");
        }
        return answers;
    }

    /** The output the IDE adds itself, such as the command line. {@code ProcessOutputType.isSystem(Key)} is not in 242. */
    private static boolean isSystem(Key outputType) {
        return outputType instanceof ProcessOutputType
                && ProcessOutputTypes.SYSTEM.equals(((ProcessOutputType) outputType).getBaseOutputType());
    }

    private static boolean containsAnyIgnoreCase(String source, String... needles) {
        String lowerSource = source.toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (lowerSource.contains(needle.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public synchronized void onTerminated() {
        for (Key outputType : pending.keySet()) {
            passOnPending(outputType);
        }
    }

    /** Passes on the text after the last line break of the stream as a line, if there is any. */
    private void passOnPending(Key outputType) {
        StringBuilder text = pending.get(outputType);
        if (text != null && text.length() > 0) {
            receiver.onLine(text.toString(), outputType);
            text.setLength(0);
        }
    }
}
