# README

A JetBrains IDE plugin that puts [git-flow](https://nvie.com/posts/a-successful-git-branching-model/) one click away: start, publish, track and finish features, releases, hotfixes and bugfixes without leaving the IDE.

Get it from the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/36217-git-flow-integration-next).

It is a maintained fork of [Git Flow Integration Plus](https://github.com/RubinCarter/gitflow4idea-plus), which stopped loading in recent IDE versions.

**Built to keep working:**

- **No more waiting for an update after every IDE release.** Every build is checked with the JetBrains Plugin Verifier on each IDE version from 2024.2 to 2026.3 and uses no deprecated or internal API, and the plugin sets no upper version limit, so it installs on a new IDE release the day it ships.
- **No frozen IDE.** Git runs in the background: finishing a branch, resolving its merge conflicts and switching projects do not lock up the IDE or raise IDE internal errors.
- **Clear messages.** When git-flow is missing or its version is not supported, the status bar says so and explains how to fix it, instead of reporting an IDE error.
- **Maintained.** Problems reported from the IDE's error dialog open a prefilled issue on GitHub, where they are tracked and fixed in the open.

<img src="docs/screenshots/status-bar-menu-feature.png" alt="The Gitflow popup in the status bar" width="260">

## Compatibility

| | Supported |
|---|---|
| IDEs | Any IntelliJ-based IDE with the bundled Git plugin (IntelliJ IDEA, PhpStorm, WebStorm, Rider, CLion, Android Studio, …) |
| IDE versions | 2024.2 to 2026.3, each checked with the JetBrains Plugin Verifier |
| git-flow | [git-flow-next](https://github.com/gittower/git-flow-next), [git-flow AVH Edition](https://github.com/petervanderdoes/gitflow-avh), gitflow-cjs |

The original `nvie/gitflow` (version `0.4.1`) is not supported.

## Requirements

git-flow must be installed and available as `git flow`. Check with:

```
git flow version
```

- **git-flow-next** is the actively maintained implementation and the recommended one. Install it with `winget install GitTower.GitFlowNext`, `scoop install git-flow-next` or `brew install git-flow-next`.
- **git-flow AVH Edition** ships with Git for Windows, but its repository is archived and no longer receives fixes.

See [GITFLOW_VERSION.md](GITFLOW_VERSION.md) if the plugin reports an unsupported or missing git-flow.

## Installation

1. Uninstall *Git Flow Integration Plus* (or the original *Git Flow Integration*) if you have it. The plugins register the same actions and cannot be installed side by side.
2. In the IDE open **Settings > Plugins > Marketplace**, search for *Git Flow Integration Next* and click **Install**. It is the same plugin as on its [Marketplace page](https://plugins.jetbrains.com/plugin/36217-git-flow-integration-next).
3. Restart the IDE if asked.

To install a version by hand instead, download `gitflow4idea-next-<version>.zip` from the [releases page](https://github.com/fakkio/gitflow4idea-next/releases), without unpacking it, then pick it in **Settings > Plugins > ⚙ > Install Plugin from Disk…**.

Your keymap and the plugin's options carry over from the previous plugin.

## Usage

Open a project that is a Git repository. A **Gitflow** widget appears in the status bar; it reads **No Gitflow** until the repository is initialised.

- **Status bar widget**: click it for the list of actions that apply to the current branch.
- **Menu**: the same actions live under **Git > Gitflow**.

  <img src="docs/screenshots/git-gitflow-menu-feature.png" alt="The Git > Gitflow menu" width="520">

- **Shortcut**: assign a key to *Gitflow Operations Popup…* in **Settings > Keymap**.

| Branch type | Actions |
|---|---|
| Repository | Initialize, Re-initialize |
| Feature | Start, Finish, Publish, Track |
| Release | Start, Finish, Publish, Track |
| Hotfix | Start, Finish, Publish |
| Bugfix | Start, Finish, Publish, Track |

If a finish stops on a merge conflict, the plugin opens the IDE's merge tool and retries the finish once the conflicts are resolved.

With the JetBrains *Issue Trackers* plugin (*Task Management* in older IDEs), the **Open Task** and **Close Task** dialogs gain Gitflow options to start a feature, hotfix or bugfix for the task and to finish it on close. Some IDEs bundle that plugin; in others, such as IntelliJ IDEA, Rider and CLion 2026.3, install it separately from the JetBrains Marketplace. The rest of this plugin works without it.

### Options

**Settings > Gitflow** holds the per-project defaults for each branch type:

<img src="docs/screenshots/settings.png" alt="The Gitflow settings page" width="640">

For example:

- fetch from origin before starting or finishing
- keep the local or remote branch after finishing
- always create a merge commit (`--no-ff`)
- push on finish
- skip the tag on release or hotfix, or use a custom tag message (`%name%` expands to the branch name)

## Building from source

You need JDK 25; the JetBrains Runtime bundled with any 2026.3 IDE works (point `JAVA_HOME` at its `jbr` folder).

```
./gradlew buildPlugin                                  # downloads IntelliJ IDEA 2026.3
./gradlew buildPlugin -PplatformLocalPath=<IDE dir>    # or reuse an installed IDE
./gradlew runIde                                       # start a sandbox IDE with the plugin
./gradlew verifyPlugin -PverifyIdes=IC-2024.2.6,IU-2026.1.5.1
```

The zip is written to `build/distributions`.

The plugin is compiled against 2026.3 but emitted as Java 21 bytecode, so that it also loads in older IDEs (`since-build` 242). After touching platform APIs, re-run `verifyPlugin` against the oldest supported version. Each IDE the verifier downloads takes several gigabytes of disk.

## Reporting problems

Open an issue on this repository's [issue tracker](https://github.com/fakkio/gitflow4idea-next/issues), with the IDE version, the output of `git flow version` and the steps to reproduce. Please do not report problems with this fork to the upstream projects.

## Credits

- [Opher Vishnia](https://github.com/OpherV) wrote the original [gitflow4idea](https://github.com/OpherV/gitflow4idea).
- [Rubin Carter](https://github.com/RubinCarter) maintained [Git Flow Integration Plus](https://github.com/RubinCarter/gitflow4idea-plus) and added the git-flow-next and gitflow-cjs support.
- [Kirill Likhodedov](https://github.com/klikh) wrote much of the git4idea plugin this one builds on.

## License

[Apache License 2.0](LICENSE.txt).

Copyright 2013-2026 Opher Vishnia, Rubin Carter, Fabio Lazzaroni and contributors.

This is a modified version of [Git Flow Integration Plus](https://github.com/RubinCarter/gitflow4idea-plus), itself derived from [gitflow4idea](https://github.com/OpherV/gitflow4idea), both released under the Apache License 2.0. The changes made to the original files are recorded in the git history; those since 0.9.0 are by Fabio Lazzaroni.
