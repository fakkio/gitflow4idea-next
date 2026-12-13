# Changelog

All notable changes to Git Flow Integration Next are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.10.1] - 2026-12-13

### Fixed
- After resolving the merge conflicts of a release being finished, finish it in its own repository rather than the current file's one, in projects with several repositories, and without asking to confirm again (#6).
- Open the merge tool when finishing a feature, bugfix, release or hotfix stops on a merge conflict with git-flow-next, instead of reporting it as an error, and finish the branch once the merge is completed (#34).
- Open the merge tool when finishing a hotfix stops on a merge conflict, as finishing a release already did, and finish the hotfix once the merge is completed, with the same tag message and without asking for it again (#34).
- Ask whether the merge was completed, and finish the branch, once the merge tool closes after a conflict while finishing a branch, in recent IDEs such as IntelliJ IDEA 2026.3, instead of stopping with an IDE internal error and leaving the merge uncommitted. When committing the merge fails, the branch is no longer finished on top of the uncommitted merge (#34).
- Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2 when finishing a feature, bugfix, release or hotfix stops on a merge conflict, and open the merge tool once the IDE lists the conflicts, instead of after fixed waits that froze the IDE meanwhile (#35).

## [0.10.0] - 2026-12-10

### Added
- Report the plugin's errors from the IDE Internal Errors dialog: its report button now opens a new GitHub issue in the browser, with the plugin version, the IDE build, the operating system, your description and the stack trace filled in, for you to review and submit. Local paths and project names are left out, and nothing is sent from the IDE. When no browser can be opened, the issue text is copied to the clipboard and a notification says so (#19).

### Changed
- Show "Gitflow" or "No Gitflow" in the status bar widget sooner after a repository change where starting a process is slow, by reading the repository's Gitflow configuration with a single git process instead of about a dozen (#18).

### Fixed
- Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2, when the Open Task dialog is opened (#4).
- Stop reporting an IDE internal error when the Open Task or Close Task dialog is opened in a project without a Git repository (#4).
- Stop reporting an IDE internal error from the status bar widget when a project is closed, or another one is opened in the same window (#30).
- Update the status bar widget's tooltip when switching to a file in another Git repository of the project, instead of keeping the branch and root of the previous one (#31).
- Stop keeping closed projects in memory until the IDE exits, and keep what the plugin knows of a Git repository's Gitflow branches separate in each open project that holds it (#32).
- Offer only existing branches, local or on `origin`, as the development branch when initializing a repository with a custom configuration and another local branch remains besides the chosen production branch, so that git-flow no longer fails with "Local branch does not exist"; a branch only on `origin` is shown as `<name> (origin)` and created locally from it. When no other local branch remains, any name can still be typed, with `develop` suggested. The choice follows every change of the production branch (#14).
- Initialize or re-initialize a repository with the default configuration using exactly the base branches and prefixes the dialog shows, instead of letting git-flow pick its own, which failed with "Local branch does not exist" on repositories such as one with `trunk` and `staging`. The default configuration now shows the base branches the custom one preselects, `origin`-only ones included, and both configurations prefill the prefixes git-flow would suggest from the system or global git config (`gitflow.prefix.*`), falling back to `feature/`, `bugfix/`, `release/`, `hotfix/`, `support/` and an empty version tag prefix (#16).
- Show git-flow's error, such as `Fatal: Local branch 'prod' does not exist.`, in the notification when initializing or re-initializing a repository fails, instead of only "The Git process exited with the code 1", and show git-flow's output and prompts in the Version Control console, not only the answers the plugin sent (#15).

## [0.9.10] - 2026-12-06

### Fixed
- Offer only existing branches, local or on `origin`, as the production branch when initializing a repository that has branches with a custom configuration, so that git-flow no longer fails with "Local branch does not exist"; a branch only on `origin` is shown as `<name> (origin)` and created locally from it. In a repository with no branches yet, any name can still be typed (#13).
- Say "Git Flow Not Found" in the status bar widget when git-flow cannot be run, and explain it in the dialog its click opens, instead of reporting an IDE internal error every time the repository changes (#29).
- Stop the IDE from doing more work on every switch between editor tabs the longer it runs: each opening of the Gitflow menu or popup left a listener behind (#27).
- Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2, when the status bar widget refreshes or is clicked (#25).

## [0.9.9] - 2026-12-04

### Fixed
- Load the plugin in IDEs without the Issue Trackers plugin, such as IntelliJ IDEA, Rider and CLion 2026.3: only the Gitflow options in the Open Task and Close Task dialogs need it, and it may have to be installed separately (#21).
- Require a branch name to start a feature, hotfix or bugfix from the Open Task dialog, and suggest one from the task name when the task comes from no issue tracker.
- Stop logging the `ActionUpdateThread.OLD_EDT` deprecation error in older IDEs such as IntelliJ IDEA 2024.2, when the actions to initialize a repository are shown (#12).
- Offer no Gitflow option in the Close Task dialog when the branch linked to the task no longer exists locally, instead of a finish that fails (#22).
- Use the name of the linked hotfix branch in the tag message prefilled in the Close Task dialog, instead of a name suggested from the task, which could be empty (#23).
- Keep the links between tasks and Gitflow branches separate in each project, so that linking a task no longer affects a task with the same id in another project. Links made by earlier versions are still used where a project has none of its own (#28).
- Separate the git-flow error from the text that follows it in the error notifications.
- Open the Gitflow popup again with the "Gitflow Operations Popup..." action, which did nothing; with git-flow missing or not supported it shows the same dialog as a click on the status bar widget, and in a project without a Git repository it warns that the Gitflow actions need one (#24).
- Open this plugin's page on the supported git-flow versions from the "More information" button of the "Unsupported Git Flow version" dialog, instead of the page of the plugin it was forked from.

## [0.9.8] - 2026-11-25

### Fixed
- Stop the IDE from freezing when the Gitflow status bar widget refreshes: the git config is now read in the background, and once instead of twice (#17).
- Name the base branch in the notification shown after finishing a bugfix, instead of "null" (#20).

## [0.9.6] - 2026-11-24

### Changed
- Build the status bar popup with the public `JBPopupFactory` API instead of an internal class scheduled for removal (#10).
- Answer the `git flow init` prompts through the public process API instead of `GitTextHandler` internals scheduled for removal, and stop using the deprecated `ProcessAdapter` (#11, #9).

## [0.9.5] - 2026-11-17

### Changed
- Include the Apache 2.0 license in the plugin.

## [0.9.4] - 2026-11-17

### Fixed
- Stop logging the "No display name specified" error when opening Settings (#1).

## [0.9.3] - 2026-11-16

### Changed
- Correct the plugin description.

## [0.9.2] - 2026-11-16

### Added
- Give the plugin its own icon.

### Changed
- Expand the plugin description.

## [0.9.1] - 2026-11-16

### Changed
- Support all IDE builds from 2024.2 to 2026.3, instead of 2026.3 only.

## [0.9.0] - 2026-11-16

### Added
- Support the 2026.3 IDE build.
- Include the git-flow-next and gitflow-cjs support that was only in the unreleased 0.8.1 betas.

### Changed
- Fork Git Flow Integration Plus and rename it to Git Flow Integration Next.
- Replace the internal and removed platform APIs the plugin was using.

[Unreleased]: https://github.com/fakkio/gitflow4idea-next/compare/v0.10.1...HEAD
[0.10.1]: https://github.com/fakkio/gitflow4idea-next/compare/v0.10.0...v0.10.1
[0.10.0]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.10...v0.10.0
[0.9.10]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.9...v0.9.10
[0.9.9]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.8...v0.9.9
[0.9.8]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.6...v0.9.8
[0.9.6]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.5...v0.9.6
[0.9.5]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.4...v0.9.5
[0.9.4]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.3...v0.9.4
[0.9.3]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.2...v0.9.3
[0.9.2]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.1...v0.9.2
[0.9.1]: https://github.com/fakkio/gitflow4idea-next/compare/v0.9.0...v0.9.1
[0.9.0]: https://github.com/fakkio/gitflow4idea-next/releases/tag/v0.9.0
