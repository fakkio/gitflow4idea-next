# Build and release

Hand the user a zip only after the version has been bumped. `buildPlugin` enforces this: it fails when `src/` changed after the commit that last set `version`.

## Steps

1. Bump `version` in `build.gradle.kts` by semver: fix = patch, feature = minor, breaking = major. Promote `CHANGELOG.md`'s `[Unreleased]` section to the new version and mirror it into `changeNotes` (`docs/agents/changelog.md`). Commit as `🔖: Release v<version>` (`docs/agents/commits.md`).
2. Build with the JDK bundled in PhpStorm (the default Java here is 8, Gradle needs 17+):

   ```
   JAVA_HOME=C:/Users/Fabio/AppData/Local/Programs/PhpStorm/jbr ./gradlew buildPlugin
   ```

3. Report the full path of the zip in `build/distributions/`.

Done when the zip's filename carries the bumped version and `BUILD SUCCESSFUL` was seen.

## Releasing

1. `git flow release start <version>`, then bump the version, promote the changelog and commit as `🔖: Release v<version>` (step 1 above), and check that `buildPlugin` passes.
2. Finish with the merge messages from `docs/agents/commits.md` ("Merge commits"):

   ```
   git flow release finish --no-ff -m "🔖: Release v<version>" -M "🔀: Merge release/<version> into main" --update-message "🔀: Merge tag v<version> into develop" <version>
   ```

   Done when `main` ends on `🔀: Merge release/<version> into main` and `develop` on `🔀: Merge tag v<version> into develop`.
3. Push `main`, `develop` and the tag: `git push origin main develop v<version>`.
4. The tag triggers `.github/workflows/release.yml`: it checks that the tag matches `version`, builds the zip and creates a **draft** GitHub Release with the zip attached and the notes from `CHANGELOG.md` (`.github/scripts/release-notes.sh`). Check the draft, then publish it with `gh release edit v<version> --draft=false`. Drafts show up only for people with write access, not in `gh release list`.

5. Publishing the draft fires `.github/workflows/publish.yml`, which checks the tag against `version` and runs `./gradlew publishPlugin` with the `PUBLISH_TOKEN` repository secret. JetBrains still reviews every upload before it goes live. To publish by hand instead, run `./gradlew publishPlugin` with `PUBLISH_TOKEN` set in the environment.

## The tasks plugin

The plugin depends on `com.intellij.tasks` (Issue Trackers) optionally: its extension is in `gitflow4idea-next-tasks.xml`, loaded only when that plugin is there. Classes outside the task dialog panels and their provider must not reference `com.intellij.tasks.*`.

PhpStorm and the older IDEs bundle Issue Trackers. IntelliJ IDEA 2026.3 bundles only `com.intellij.platform.tasks` (the API classes), so there `com.intellij.tasks` comes from the Marketplace. `build.gradle.kts` picks between the two by looking at what the requested platform (`-PplatformVersion`, or the default one) bundles. With `-PplatformLocalPath=<IDE dir>` the local IDE is used as it is.

## Running on the oldest supported build (242)

Set `JAVA_HOME` as in step 2 of "Steps", then:

```
./gradlew runIde -PplatformVersion=2024.2.6    # sandbox IDE with the plugin
./gradlew test -PplatformVersion=2024.2.6
```

The first run downloads IntelliJ IDEA Ultimate 2024.2.6 (several gigabytes), which may ask for a license or a trial in the sandbox. With a 242 IDE already on disk (Community needs no license), pass `-PplatformLocalPath=<IDE dir>` instead.

## CI

`.github/workflows/build.yml` runs `buildPlugin test verifyPlugin` on push and pull requests, against the default platform, and verifies on IC-2024.2.6 and PS-2026.3. The version check is skipped there (`CI` is set); locally, `-PskipVersionCheck` skips it.

Each IDE the verifier downloads takes several gigabytes: check free disk before adding one. Verifying on IU-2026.3 offline reports `com.intellij.tasks (optional): Unavailable`, and is still "Compatible".
