package gitflow;

import org.junit.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GitflowErrorReportTest {

    private static final GitflowErrorReport.Environment ENVIRONMENT = new GitflowErrorReport.Environment(
            "0.9.12", "IntelliJ IDEA 2026.3 (build IU-263.8311.190)", "Windows 11 10.0 (amd64)");

    private static final String TRACE = """
            java.lang.IllegalStateException: Boom
            \tat gitflow.GitflowImpl.finish(GitflowImpl.java:42)
            \tat java.base/java.lang.Thread.run(Thread.java:1583)""";

    @Test
    public void opensANewIssueOnTheRepositoryWithEverythingFilledIn() {
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "I pressed Finish Feature", List.of(TRACE),
                ErrorReportRedaction.NONE);

        String url = report.newIssueUrl();

        assertTrue(url, url.startsWith("https://github.com/fakkio/gitflow4idea-next/issues/new?"));
        Map<String, String> query = queryOf(url);
        assertEquals("java.lang.IllegalStateException: Boom", query.get("title"));
        String body = query.get("body");
        assertTrue(body, body.contains("I pressed Finish Feature"));
        assertTrue(body, body.contains("0.9.12"));
        assertTrue(body, body.contains("IntelliJ IDEA 2026.3 (build IU-263.8311.190)"));
        assertTrue(body, body.contains("Windows 11 10.0 (amd64)"));
        assertTrue(body, body.contains(TRACE));
        assertTrue(body, body.contains("attach"));
    }

    @Test
    public void truncatesAStackTraceTooLongForTheUrlAndSaysSo() {
        StringBuilder trace = new StringBuilder("java.lang.StackOverflowError");
        for (int frame = 0; frame < 2000; frame++) {
            trace.append("\n\tat gitflow.GitflowImpl.recurse$lambda$").append(frame).append("(GitflowImpl.java:42)");
        }
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "", List.of(trace.toString()),
                ErrorReportRedaction.NONE);

        String url = report.newIssueUrl();

        assertTrue(String.valueOf(url.length()), url.length() <= 8000);
        String body = queryOf(url).get("body");
        assertTrue(body, body.contains("java.lang.StackOverflowError\n\tat gitflow.GitflowImpl.recurse$lambda$0("));
        assertTrue(body, body.contains("truncated"));
    }

    @Test
    public void keepsTheStartOfAFirstLineTooLongForTheUrl() {
        String trace = "java.lang.IllegalStateException: git said " + "y".repeat(20_000)
                + "\n\tat gitflow.GitflowImpl.finish(GitflowImpl.java:42)";
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "", List.of(trace),
                ErrorReportRedaction.NONE);

        String url = report.newIssueUrl();

        assertTrue(String.valueOf(url.length()), url.length() <= 8000);
        String body = queryOf(url).get("body");
        assertTrue(body, body.contains("java.lang.IllegalStateException: git said yyyyyyyyyy"));
        assertTrue(body, body.contains("truncated"));
    }

    @Test
    public void truncatesADescriptionTooLongForTheUrlAndSaysSo() {
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "Steps: " + "again and ".repeat(1000),
                List.of(TRACE), ErrorReportRedaction.NONE);

        String url = report.newIssueUrl();

        assertTrue(String.valueOf(url.length()), url.length() <= 8000);
        String body = queryOf(url).get("body");
        assertTrue(body, body.contains("Steps: again and again and "));
        assertTrue(body, body.contains("The description was truncated"));
        assertTrue(body, body.contains("Windows 11 10.0 (amd64)"));
    }

    @Test
    public void truncatesTheDescriptionBetweenCharactersNotInsideOne() {
        String grinningFace = "\uD83D\uDE00";
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, grinningFace.repeat(5000), List.of(TRACE),
                ErrorReportRedaction.NONE);

        String body = queryOf(report.newIssueUrl()).get("body");

        assertTrue(body, body.contains(grinningFace + "\n"));
        assertFalse(body, body.contains("?"));
    }

    @Test
    public void leavesLocalPathsAndProjectNamesOutOfTheStackTrace() {
        String trace = """
                DisposalException: Already disposed: Project(name=acme-shop, componentStore=C:\\Users\\Jane Doe\\work\\acme-shop)
                \tat gitflow.GitflowImpl.finish(GitflowImpl.java:42)
                \tat java.base/java.lang.Thread.run(Thread.java:1583)
                Caused by: java.io.IOException: Cannot run program "git" (in directory "/home/jane/acme-shop"): see https://github.com/fakkio/x
                Caused by: java.nio.file.NoSuchFileException: c:\\users\\jane doe\\.gitconfig
                Caused by: java.io.IOException: D:\\tools\\git\\bin\\git.exe, file:/opt/git/bin/git
                Caused by: java.io.IOException: C:\\Program Files (x86)\\Git\\bin\\git.exe (not found), file:///opt/my tools/git""";
        ErrorReportRedaction redaction = ErrorReportRedaction.of(
                "C:\\Users\\Jane Doe", List.of("C:/Users/Jane Doe/work/acme-shop"), List.of("acme-shop", "gitflow"));

        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "", List.of(trace), redaction);

        assertEquals("DisposalException: Already disposed: Project(name=<project>, componentStore=<project>)",
                report.title());
        String body = queryOf(report.newIssueUrl()).get("body");
        assertTrue(body, body.contains("""
                DisposalException: Already disposed: Project(name=<project>, componentStore=<project>)
                \tat gitflow.GitflowImpl.finish(GitflowImpl.java:42)
                \tat java.base/java.lang.Thread.run(Thread.java:1583)
                Caused by: java.io.IOException: Cannot run program "git" (in directory "<path>"): see https://github.com/fakkio/x
                Caused by: java.nio.file.NoSuchFileException: ~\\.gitconfig
                Caused by: java.io.IOException: <path>, file:<path>
                Caused by: java.io.IOException: <path> (not found), file://<path>"""));
    }

    @Test
    public void shortensATitleLongerThanAHundredCharacters() {
        String message = "java.lang.IllegalStateException: " + "x".repeat(10_000);
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "", List.of(message),
                ErrorReportRedaction.NONE);

        assertEquals("java.lang.IllegalStateException: " + "x".repeat(67) + "…", report.title());
        assertTrue(report.newIssueUrl().length() <= 8000);
    }

    @Test
    public void saysNothingIsTruncatedWhenEverythingFits() {
        GitflowErrorReport report = new GitflowErrorReport(ENVIRONMENT, "", List.of(TRACE),
                ErrorReportRedaction.NONE);

        assertFalse(queryOf(report.newIssueUrl()).get("body").contains("truncated"));
    }

    private static Map<String, String> queryOf(String url) {
        Map<String, String> query = new LinkedHashMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            int equals = pair.indexOf('=');
            query.put(pair.substring(0, equals),
                    URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8));
        }
        return query;
    }
}
