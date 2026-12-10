package gitflow;

import com.intellij.execution.ExecutionException;
import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.process.KillableProcessHandler;
import com.intellij.execution.process.OSProcessHandler;
import com.intellij.execution.process.ProcessEvent;
import com.intellij.execution.process.ProcessListener;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.util.io.BaseOutputReader;
import git4idea.commands.GitCommand;
import git4idea.commands.GitLineHandler;
import git4idea.commands.GitLineHandlerListener;
import git4idea.util.GitVcsConsoleWriter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * Runs git flow init, answering its prompts with the options. The output still reaches the line listeners, among
 * them the Version Control console and the result's error output.
 */
public class GitInitLineHandler extends GitLineHandler {
    private static final Logger LOG = Logger.getInstance(GitInitLineHandler.class);

    private final GitVcsConsoleWriter consoleWriter;
    private final List<GitLineHandlerListener> lineListeners = new CopyOnWriteArrayList<>();
    private final GitflowInitOutput output;

    private BufferedWriter writer;

    public GitInitLineHandler(GitflowInitOptions initOptions,
            @NotNull Project project, @NotNull VirtualFile vcsRoot,
            @NotNull GitCommand command) {
        super(project, vcsRoot, command);
        consoleWriter = GitVcsConsoleWriter.getInstance(project);
        output = new GitflowInitOutput(initOptions, new GitflowInitOutput.Receiver() {
            @Override
            public void onLine(String line, Key outputType) {
                for (GitLineHandlerListener listener : lineListeners) {
                    listener.onLineAvailable(line, outputType);
                }
            }

            @Override
            public void onAnswer(String answer) {
                answer(answer);
            }
        });
    }

    @Override
    public void addLineListener(@NotNull GitLineHandlerListener listener) {
        super.addLineListener(listener);
        lineListeners.add(listener);
    }

    @Override
    protected OSProcessHandler createProcess(@NotNull GeneralCommandLine commandLine) throws ExecutionException {
        // Not super.createProcess: that reads output line by line, and the prompts end without a newline, so they
        // would never come. Its reader is also what passes the lines on to the line listeners: output does it here.
        OSProcessHandler process = new KillableProcessHandler(commandLine) {
            @NotNull
            @Override
            protected BaseOutputReader.Options readerOptions() {
                return BaseOutputReader.Options.NON_BLOCKING;
            }
        };
        process.addProcessListener(new ProcessListener() {
            @Override
            public void onTextAvailable(@NotNull ProcessEvent event, @NotNull Key outputType) {
                output.onText(event.getText(), outputType);
            }

            @Override
            public void processTerminated(@NotNull ProcessEvent event) {
                output.onTerminated();
            }
        });
        return process;
    }

    private void answer(String answer) {
        if (!answer.isEmpty()) {
            consoleWriter.showCommandLine(answer);
        }
        try {
            writer.write(answer);
            writer.write("\n");
            writer.flush();
        } catch (IOException e) {
            LOG.warn("Could not answer a git flow init prompt", e);
        }
    }

    @Nullable
    @Override
    protected Process startProcess() throws ExecutionException {
        Process p = super.startProcess();
        writer = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
        return p;
    }
}
