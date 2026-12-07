# Widget following the Project view selection

The status bar widget shows the gitflow state, branch and root of the repository of the **last active editor**. It does not follow the file selected in the Project view, including when no editor is open.

## Why this is out of scope

The IDE's own Git widgets work the same way, and the plugin's widget extends them. On build 242 the Git branch widget in the status bar reads only the selected editor (`DvcsUtil.getSelectedFile(Project)`). On build 263, even the lookup that reads the data context (`DvcsUtil.getSelectedFile(DataContext)`) goes through `LAST_ACTIVE_FILE_EDITOR`. For the platform, the "current repository" is the one of the last active editor. A Gitflow widget that followed a different file would name a different repository than the Git widget beside it.

The benefit is also narrow. When an editor is open, the editor wins anyway, so the Project view would matter only once every tab is closed. In that case the widget already falls back the way git4idea does: the recent root, which the Git widget sets to the repository of the last file that was open, then the repository holding the project directory.

Following the Project view would also add a second source of events to the widget. It would have to listen to the Project view's selection and recompute on every change, and that recomputation must stay cheap on the EDT and run no git (see #25 and #31). That is ongoing work for a case the platform itself does not cover.

## The popup is different, on purpose

The popup that opens when the widget is clicked is built for the component that has the focus. It looks up the repository from that component's `CommonDataKeys.VIRTUAL_FILE` first, then from its file editor. With the focus on the Project view, it acts on the selected file's repository, which can differ from the one the tooltip names. This was considered during the triage of #33 and kept: the popup acts on what the user is looking at when they click.

## Prior requests

- #33: "Make the widget follow the file selected in the Project view when no editor is open"
