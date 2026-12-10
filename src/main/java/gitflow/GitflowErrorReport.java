package gitflow;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.IntFunction;

/**
 * The GitHub issue an IDE internal error of the plugin is reported as: its title, its body and the URL of the
 * new-issue page that opens with both filled in.
 */
public final class GitflowErrorReport {

    static final String NEW_ISSUE_URL = "https://github.com/fakkio/gitflow4idea-next/issues/new";

    /** The longest new-issue URL GitHub accepts, with some margin. */
    static final int MAX_URL_LENGTH = 8000;

    /** The start of the stack trace kept even when the description has to be truncated to make room. */
    private static final int MIN_TRACE_LENGTH = 1000;

    private static final int MAX_TITLE_LENGTH = 100;

    /** What the issue says about the plugin and where it runs. */
    public record Environment(String pluginVersion, String ide, String os) {
    }

    private final Environment environment;
    private final String description;
    private final String stackTrace;

    public GitflowErrorReport(Environment environment, String description, List<String> stackTraces,
                              ErrorReportRedaction redaction) {
        this.environment = environment;
        this.description = description == null ? "" : description.strip();
        this.stackTrace = String.join("\n\n", stackTraces.stream().map(redaction::apply).toList()).strip();
    }

    /** The first line of the stack trace, which names the exception, cut after {@link #MAX_TITLE_LENGTH}. */
    public String title() {
        String title = stackTrace.lines().findFirst().orElse("").strip();
        return title.length() > MAX_TITLE_LENGTH ? prefix(title, MAX_TITLE_LENGTH) + "…" : title;
    }

    /**
     * The new-issue page with the title and body filled in, within {@link #MAX_URL_LENGTH}. A description too long
     * for it is truncated first, leaving room for the stack trace's first {@link #MIN_TRACE_LENGTH} characters; the
     * stack trace then keeps as many of its first lines as fit, or the start of its first line when not even that
     * fits. The body says what was truncated.
     */
    public String newIssueUrl() {
        int minTraceLength = Math.min(MIN_TRACE_LENGTH, stackTrace.length());
        int descriptionLength = largestFitting(description.length(), length -> url(length, minTraceLength));
        int traceLength = largestFitting(stackTrace.length(), length -> url(descriptionLength, length));
        int lastLineEnd = stackTrace.lastIndexOf('\n', traceLength);
        if (traceLength < stackTrace.length() && lastLineEnd > 0) {
            traceLength = lastLineEnd;
        }
        return url(descriptionLength, traceLength);
    }

    /** The title and the whole body, nothing truncated, to paste into a new issue by hand. */
    public String text() {
        return title() + "\n\n" + body(description.length(), stackTrace.length());
    }

    /** The largest {@code n <= max} whose URL fits, or 0 when none does. */
    private static int largestFitting(int max, IntFunction<String> urlFor) {
        int low = 0;
        int high = max;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (urlFor.apply(middle).length() <= MAX_URL_LENGTH) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    private String url(int descriptionLength, int traceLength) {
        return NEW_ISSUE_URL + "?title=" + encode(title()) + "&body=" + encode(body(descriptionLength, traceLength));
    }

    private String body(int descriptionLength, int traceLength) {
        StringBuilder body = new StringBuilder();
        body.append("### Description\n\n").append(prefix(description, descriptionLength)).append("\n\n");
        if (descriptionLength < description.length()) {
            body.append("_The description was truncated to fit in the URL._\n\n");
        }
        body.append("### Environment\n\n")
                .append("- Plugin version: ").append(environment.pluginVersion()).append('\n')
                .append("- IDE: ").append(environment.ide()).append('\n')
                .append("- OS: ").append(environment.os()).append("\n\n");
        body.append("### Stack trace\n\n");
        body.append("```\n").append(prefix(stackTrace, traceLength)).append("\n```\n\n");
        if (traceLength < stackTrace.length()) {
            body.append("_The stack trace was truncated to fit in the URL._\n\n");
        }
        body.append("_Please attach any diagnostic files the error dialog lists, such as freeze thread dumps, "
                + "by hand: they cannot be filled in here._\n");
        return body.toString();
    }

    /** The first {@code length} characters of the text, one fewer rather than half of a surrogate pair. */
    private static String prefix(String text, int length) {
        if (length > 0 && length < text.length() && Character.isHighSurrogate(text.charAt(length - 1))) {
            length--;
        }
        return text.substring(0, length);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
