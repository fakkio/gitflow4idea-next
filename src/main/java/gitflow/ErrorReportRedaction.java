package gitflow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Takes local details out of the stack traces of an error report before they go into a GitHub issue: the open
 * projects' directories and names become {@code <project>}, the user's home directory {@code ~}, and any other
 * absolute path {@code <path>}.
 */
public final class ErrorReportRedaction {

    /** Leaves the text as it is. */
    public static final ErrorReportRedaction NONE = new ErrorReportRedaction(List.of());

    /** What may follow a path: the end of a path is not known, so its last name stops at these. */
    private static final String NOT_IN_PATH = "\\s\"'<>|*?,;()\\[\\]";
    /** A directory name, followed by a separator: it may hold spaces and brackets, as in "Program Files (x86)". */
    private static final String DIRECTORY = "[^\\\\/:\"'<>|*?\\s][^\\\\/:\"'<>|*?\\r\\n]*[\\\\/]";
    private static final String LAST_NAME = "[^\\\\/:" + NOT_IN_PATH + "]*";
    private static final Pattern WINDOWS_PATH =
            Pattern.compile("(?<![A-Za-z])[A-Za-z]:[\\\\/](?:" + DIRECTORY + ")*" + LAST_NAME);
    /**
     * At least two names, not preceded by what would make it part of a module path ({@code java.base/java.lang}) or
     * the host of a URL ({@code https://github.com/...}), but taken out of a {@code file:///} URL.
     */
    private static final Pattern UNIX_PATH =
            Pattern.compile("(?<![\\w.\\\\-])(?<!:/)/(?:" + DIRECTORY + ")+" + LAST_NAME);

    private record Replacement(Pattern pattern, String replacement) {
        String apply(String text) {
            return pattern.matcher(text).replaceAll(Matcher.quoteReplacement(replacement));
        }
    }

    private final List<Replacement> replacements;

    private ErrorReportRedaction(List<Replacement> replacements) {
        this.replacements = replacements;
    }

    public static ErrorReportRedaction of(String userHome, List<String> projectPaths, List<String> projectNames) {
        List<Replacement> replacements = new ArrayList<>();
        // Longest first, so that a project directory inside the home directory is not left as ~/...
        projectPaths.stream().filter(path -> !path.isBlank())
                .sorted(Comparator.comparingInt(String::length).reversed())
                .forEach(path -> replacements.add(new Replacement(pathPattern(path), "<project>")));
        if (!userHome.isBlank()) {
            replacements.add(new Replacement(pathPattern(userHome), "~"));
        }
        replacements.add(new Replacement(WINDOWS_PATH, "<path>"));
        replacements.add(new Replacement(UNIX_PATH, "<path>"));
        projectNames.stream().filter(name -> !name.isBlank())
                .forEach(name -> replacements.add(new Replacement(namePattern(name), "<project>")));
        return new ErrorReportRedaction(replacements);
    }

    /** The path with either separator, in any case, as a whole: not followed by more of a file name. */
    private static Pattern pathPattern(String path) {
        String separated = Arrays.stream(path.split("[\\\\/]+", -1))
                .map(Pattern::quote)
                .collect(Collectors.joining("[\\\\/]+"));
        return Pattern.compile(separated + "(?![^\\\\/:" + NOT_IN_PATH + "])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** The name as a whole word, but not as a part of a dotted name such as the package {@code gitflow.ui}. */
    private static Pattern namePattern(String name) {
        return Pattern.compile("(?<![\\w$-]|\\w\\.)" + Pattern.quote(name) + "(?![\\w$-]|\\.\\w)");
    }

    public String apply(String text) {
        for (Replacement replacement : replacements) {
            text = replacement.apply(text);
        }
        return text;
    }
}
