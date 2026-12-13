import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel

plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

group = "com.github.fakkio"
version = "1.0.0"

// Platform to compile against. Pass -PplatformLocalPath=<IDE install dir> to reuse a
// locally installed IDE instead of downloading one.
val platformVersion = providers.gradleProperty("platformVersion").getOrElse("2026.3")
val platformLocalPath = providers.gradleProperty("platformLocalPath").orNull

// Bytecode level: must not exceed the Java runtime of the oldest supported IDE.
val javaRelease = providers.gradleProperty("javaRelease").getOrElse("21").toInt()

tasks.withType<JavaCompile>().configureEach {
    options.release = javaRelease
}

// Ship the license inside the plugin jar (Apache 2.0, section 4a), from the single copy at the repo root.
tasks.processResources {
    from("LICENSE.txt") { into("META-INF") }
}

// Always instrument from scratch. An incremental run goes over classes it has already instrumented and
// adds another $$$getFont$$$ to AbstractBranchStartDialog, which then fails to load (ClassFormatError).
tasks.instrumentCode {
    outputs.upToDateWhen { false }
}

// Fails buildPlugin when src/ changed after the commit that last set `version`, so a rebuilt
// zip never carries an already-released version number. Skipped on CI, or with -PskipVersionCheck.
val checkVersionBump by tasks.registering {
    val root = layout.projectDirectory.asFile
    val skip = System.getenv("CI") != null || providers.gradleProperty("skipVersionCheck").isPresent
    onlyIf { !skip }
    doLast {
        fun git(vararg args: String): String {
            val process = ProcessBuilder("git", *args).directory(root).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            return output
        }
        val bumpCommit = git("log", "-1", "--format=%H", "-G", "^version = \"", "--", "build.gradle.kts")
        if (bumpCommit.isNotEmpty()) {
            val sourceChanged = git("log", "$bumpCommit..HEAD", "--oneline", "--", "src").isNotEmpty() ||
                git("status", "--porcelain", "--", "src").isNotEmpty()
            if (sourceChanged) {
                throw GradleException(
                    "src/ changed since version ${project.version} was set (commit ${bumpCommit.take(7)}). " +
                        "Bump `version` in build.gradle.kts by semver and commit it before building."
                )
            }
        }
    }
}

tasks.named("buildPlugin") { dependsOn(checkVersionBump) }

dependencies {
    testImplementation("junit:junit:4.13.2")

    intellijPlatform {
        if (platformLocalPath != null) {
            local(platformLocalPath)
        } else {
            intellijIdea(platformVersion)
        }
        bundledPlugins("Git4Idea")
        // com.intellij.tasks is bundled with PhpStorm and the older IDEs. IntelliJ IDEA 2026.3
        // bundles only com.intellij.platform.tasks (the API classes), so there the issue-tracker
        // plugin comes from the Marketplace. A local IDE is used as it is.
        if (platformLocalPath != null) {
            bundledPlugins("com.intellij.tasks")
        } else {
            // Providers: what the platform bundles is known only once it has been resolved.
            val bundlesTasks = provider {
                "com.intellij.tasks" in project.intellijPlatform.productInfo.bundledPlugins
            }
            bundledPlugins(bundlesTasks.map { listOf(if (it) "com.intellij.tasks" else "com.intellij.platform.tasks") })
            compatiblePlugins(bundlesTasks.map { if (it) emptyList() else listOf("com.intellij.tasks") })
        }
        testFramework(TestFrameworkType.Platform)
        pluginVerifier()
    }
}

intellijPlatform {
    pluginVerification {
        failureLevel = listOf(
            FailureLevel.COMPATIBILITY_PROBLEMS,
            FailureLevel.INTERNAL_API_USAGES,
            FailureLevel.MISSING_DEPENDENCIES,
            FailureLevel.INVALID_PLUGIN,
        )
        // -PverifyIdes=IU-2025.1.7.2,IU-2024.3.7.1   IDEs to download and verify against
        // -PverifyLocalIdes=<dir>;<dir>              installed IDEs to verify against
        ides {
            val remote = providers.gradleProperty("verifyIdes").orNull
            val locals = providers.gradleProperty("verifyLocalIdes").orNull ?: platformLocalPath
            remote?.split(',')?.filter { it.isNotBlank() }?.forEach { notation ->
                create {
                    type = IntelliJPlatformType.fromCode(notation.trim().substringBefore('-'))
                    version = notation.trim().substringAfter('-')
                }
            }
            locals?.split(';')?.filter { it.isNotBlank() }?.forEach { local(it.trim()) }
            if (remote == null && locals == null) {
                recommended()
            }
        }
    }

    // Marketplace upload: set PUBLISH_TOKEN in the environment.
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }

    pluginConfiguration {
        id = "com.github.fakkio.gitflow4idea-next"
        version = project.version.toString()
        ideaVersion {
            sinceBuild = providers.gradleProperty("sinceBuild").getOrElse("242")
            untilBuild = provider { null }
        }
        description = """
            <p>Run <a href="https://nvie.com/posts/a-successful-git-branching-model/">git-flow</a> from the IDE: start, publish, track and finish features, releases, hotfixes and bugfixes from the status bar or the Git menu, without typing <code>git flow</code> commands.</p>

            <p><b>Built to keep working</b></p>
            <ul>
              <li><b>No more waiting for an update after every IDE release.</b> Every build is checked with the JetBrains Plugin Verifier on each IDE version from 2024.2 to 2026.3 and uses no deprecated or internal API, and the plugin sets no upper version limit, so it installs on a new IDE release the day it ships.</li>
              <li><b>No frozen IDE.</b> Git runs in the background: finishing a branch, resolving its merge conflicts and switching projects do not lock up the IDE or raise IDE internal errors.</li>
              <li><b>Clear messages.</b> When git-flow is missing or its version is not supported, the status bar says so and explains how to fix it, instead of reporting an IDE error.</li>
              <li><b>Maintained.</b> Problems reported from the IDE's error dialog open a prefilled issue on GitHub, where they are tracked and fixed in the open.</li>
            </ul>

            <p><b>What you get</b></p>
            <ul>
              <li>A <b>Gitflow</b> status bar widget listing the actions that apply to the current branch</li>
              <li>The same actions under <b>Git | Gitflow</b>, each assignable to a shortcut</li>
              <li>Initialize or re-initialize git-flow in a repository, with your own branch names and prefixes</li>
              <li>Per-project defaults for every branch type: fetch before start, keep the branch after finish, <code>--no-ff</code>, push on finish, tag message and more</li>
              <li>Merge conflicts during a finish open the IDE merge tool, then the finish is retried</li>
              <li>Open Task and Close Task dialogs can start and finish a git-flow branch for the task (needs the JetBrains <b>Issue Trackers</b> plugin, which some IDEs do not bundle: install it separately there)</li>
            </ul>

            <p><b>Requirements</b></p>
            <p>git-flow must be installed and available as <code>git flow</code>. Supported implementations: <a href="https://github.com/gittower/git-flow-next">git-flow-next</a> (recommended, actively maintained), git-flow AVH Edition and gitflow-cjs. The original nvie/gitflow 0.4.1 is not supported.</p>

            <p><b>Why another Git Flow plugin</b></p>
            <p>This is a maintained continuation of <a href="https://github.com/RubinCarter/gitflow4idea-plus">Git Flow Integration Plus</a> by Rubin Carter, itself based on <a href="https://github.com/OpherV/gitflow4idea">gitflow4idea</a> by Opher Vishnia. The released version of Git Flow Integration Plus is flagged as incompatible by IDE versions from 2024.2 onwards; this one works on all of them and ships the git-flow-next support that was only available in unreleased betas. Uninstall the older plugin before installing this one: they register the same actions.</p>

            <p>Source code and issue tracker: <a href="https://github.com/fakkio/gitflow4idea-next">github.com/fakkio/gitflow4idea-next</a></p>
        """
        changeNotes = """
            <H2>Changelog for 1.0.0</H2>
            <ul>
              <li>After resolving the merge conflicts of a release being finished, finish it in its own repository rather than the current file's one, in projects with several repositories, and without asking to confirm again #6</li>
              <li>Open the merge tool when finishing a feature, bugfix, release or hotfix stops on a merge conflict with git-flow-next, instead of reporting it as an error, and finish the branch once the merge is completed #34</li>
              <li>Open the merge tool when finishing a hotfix stops on a merge conflict, as finishing a release already did, and finish the hotfix once the merge is completed, with the same tag message and without asking for it again #34</li>
              <li>Ask whether the merge was completed, and finish the branch, once the merge tool closes after a conflict while finishing a branch, in recent IDEs such as IntelliJ IDEA 2026.3, instead of stopping with an IDE internal error and leaving the merge uncommitted. When committing the merge fails, the branch is no longer finished on top of the uncommitted merge #34</li>
              <li>Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2 when finishing a feature, bugfix, release or hotfix stops on a merge conflict, and open the merge tool once the IDE lists the conflicts, instead of after fixed waits that froze the IDE meanwhile #35</li>
            </ul>
            <H2>Changelog for 0.10.0</H2>
            <ul>
              <li>Report the plugin's errors from the IDE Internal Errors dialog: its report button now opens a new GitHub issue in the browser, with the plugin version, the IDE build, the operating system, your description and the stack trace filled in, for you to review and submit. Local paths and project names are left out, and nothing is sent from the IDE. When no browser can be opened, the issue text is copied to the clipboard and a notification says so #19</li>
              <li>Show "Gitflow" or "No Gitflow" in the status bar widget sooner after a repository change where starting a process is slow, by reading the repository's Gitflow configuration with a single git process instead of about a dozen #18</li>
              <li>Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2, when the Open Task dialog is opened #4</li>
              <li>Stop reporting an IDE internal error when the Open Task or Close Task dialog is opened in a project without a Git repository #4</li>
              <li>Stop reporting an IDE internal error from the status bar widget when a project is closed, or another one is opened in the same window #30</li>
              <li>Update the status bar widget's tooltip when switching to a file in another Git repository of the project, instead of keeping the branch and root of the previous one #31</li>
              <li>Stop keeping closed projects in memory until the IDE exits, and keep what the plugin knows of a Git repository's Gitflow branches separate in each open project that holds it #32</li>
              <li>Offer only existing branches, local or on <code>origin</code>, as the development branch when initializing a repository with a custom configuration and another local branch remains besides the chosen production branch, so that git-flow no longer fails with "Local branch does not exist"; a branch only on <code>origin</code> is shown as <code>&lt;name&gt; (origin)</code> and created locally from it. When no other local branch remains, any name can still be typed, with <code>develop</code> suggested. The choice follows every change of the production branch #14</li>
              <li>Initialize or re-initialize a repository with the default configuration using exactly the base branches and prefixes the dialog shows, instead of letting git-flow pick its own, which failed with "Local branch does not exist" on repositories such as one with <code>trunk</code> and <code>staging</code>. The default configuration now shows the base branches the custom one preselects, <code>origin</code>-only ones included, and both configurations prefill the prefixes git-flow would suggest from the system or global git config (<code>gitflow.prefix.*</code>), falling back to <code>feature/</code>, <code>bugfix/</code>, <code>release/</code>, <code>hotfix/</code>, <code>support/</code> and an empty version tag prefix #16</li>
              <li>Show git-flow's error, such as <code>Fatal: Local branch 'prod' does not exist.</code>, in the notification when initializing or re-initializing a repository fails, instead of only "The Git process exited with the code 1", and show git-flow's output and prompts in the Version Control console, not only the answers the plugin sent #15</li>
            </ul>
            <H2>Changelog for 0.9.10</H2>
            <ul>
              <li>Offer only existing branches, local or on <code>origin</code>, as the production branch when initializing a repository that has branches with a custom configuration, so that git-flow no longer fails with "Local branch does not exist"; a branch only on <code>origin</code> is shown as <code>&lt;name&gt; (origin)</code> and created locally from it. In a repository with no branches yet, any name can still be typed #13</li>
              <li>Say "Git Flow Not Found" in the status bar widget when git-flow cannot be run, and explain it in the dialog its click opens, instead of reporting an IDE internal error every time the repository changes #29</li>
              <li>Stop the IDE from doing more work on every switch between editor tabs the longer it runs: each opening of the Gitflow menu or popup left a listener behind #27</li>
              <li>Stop logging "Slow operations are prohibited on EDT" in older IDEs such as IntelliJ IDEA 2024.2, when the status bar widget refreshes or is clicked #25</li>
            </ul>
            <H2>Changelog for 0.9.9</H2>
            <ul>
              <li>Load the plugin in IDEs without the Issue Trackers plugin, such as IntelliJ IDEA, Rider and CLion 2026.3: only the Gitflow options in the Open Task and Close Task dialogs need it, and it may have to be installed separately #21</li>
              <li>Require a branch name to start a feature, hotfix or bugfix from the Open Task dialog, and suggest one from the task name when the task comes from no issue tracker</li>
              <li>Stop logging the ActionUpdateThread.OLD_EDT deprecation error in older IDEs such as IntelliJ IDEA 2024.2, when the actions to initialize a repository are shown #12</li>
              <li>Offer no Gitflow option in the Close Task dialog when the branch linked to the task no longer exists locally, instead of a finish that fails #22</li>
              <li>Use the name of the linked hotfix branch in the tag message prefilled in the Close Task dialog, instead of a name suggested from the task, which could be empty #23</li>
              <li>Keep the links between tasks and Gitflow branches separate in each project, so that linking a task no longer affects a task with the same id in another project. Links made by earlier versions are still used where a project has none of its own #28</li>
              <li>Separate the git-flow error from the text that follows it in the error notifications</li>
              <li>Open the Gitflow popup again with the "Gitflow Operations Popup..." action, which did nothing; with git-flow missing or not supported it shows the same dialog as a click on the status bar widget, and in a project without a Git repository it warns that the Gitflow actions need one #24</li>
              <li>Open this plugin's page on the supported git-flow versions from the "More information" button of the "Unsupported Git Flow version" dialog, instead of the page of the plugin it was forked from</li>
            </ul>

            <H2>Changelog for 0.9.8</H2>
            <ul>
              <li>Stop the IDE from freezing when the Gitflow status bar widget refreshes: the git config is now read in the background, and once instead of twice #17</li>
              <li>Name the base branch in the notification shown after finishing a bugfix, instead of "null" #20</li>
            </ul>

            <H2>Changelog for 0.9.6</H2>
            <ul>
              <li>Build the status bar popup with the public JBPopupFactory API instead of an internal class scheduled for removal #10</li>
              <li>Answer the git flow init prompts through the public process API instead of GitTextHandler internals scheduled for removal, and stop using the deprecated ProcessAdapter #11 #9</li>
            </ul>

            <H2>Changelog for 0.9.5</H2>
            <ul>
              <li>Include the Apache 2.0 license in the plugin</li>
            </ul>

            <H2>Changelog for 0.9.4</H2>
            <ul>
              <li>Fix the "No display name specified" PluginException logged when opening Settings #1</li>
            </ul>

            <H2>Changelog for 0.9.3</H2>
            <ul>
              <li>Corrected the plugin description</li>
            </ul>

            <H2>Changelog for 0.9.2</H2>
            <ul>
              <li>New plugin icon</li>
              <li>Expanded plugin description</li>
            </ul>

            <H2>Changelog for 0.9.1</H2>
            <ul>
              <li>Compatible with all IDE builds from 2024.2 to 2026.3 (was 2026.3 only)</li>
            </ul>

            <H2>Changelog for 0.9.0</H2>
            <ul>
              <li>Forked from Git Flow Integration Plus and renamed to Git Flow Integration Next</li>
              <li>Support for 2026.3 build</li>
              <li>Includes the git-flow-next / gitflow-cjs support from the unreleased 0.8.1 betas</li>
              <li>Replaced internal and removed platform API usages</li>
              <li>Build migrated to IntelliJ Platform Gradle Plugin 2.x</li>
            </ul>

            <H2>Changelog for 0.8.1-beta.2</H2>
            <ul>
              <li>Support git-flow-next implementation #45</li>
              <li>Support gitflow-cjs implementation #34</li>
              <li>Fix "Could not determine git flow version" for Windows users (Git 2.51.1+) #44</li>
              <li>Add git-flow-next config compatibility layer (from PR #46)</li>
              <li>Smart branch detection for init dialog (prioritize main over master)</li>
              <li>Improve init prompt matching for different git-flow implementations</li>
              <li>Improve unsupported version error message with installation guidance</li>
            </ul>

            <H2>Changelog for 0.7.13</H2>
            <ul>
              <li>Fix "(class com.intellij.openapi.project.impl.ProjectImpl) has already been disposed" #29 </li>
            </ul>
            
            <H2>Changelog for 0.7.11</H2>
            <ul>
              <li>Fix "Access is allowed from event dispatch thread only" #17 #21 #19 </li>
            </ul>
            
            <H2>Changelog for 0.7.10</H2>
            <ul>
              <li>Fix "Error during startup" #4</li>
            </ul>
        
            <H2>Changelog for 0.7.9</H2>
            <ul>
              <li>Support for 2022.1 build</li>
            </ul>
        
            <H2>Changelog for 0.7.8</H2>
            <ul>
              <li>Support for 2021.3 build</li>
            </ul>
        
            <H2>Changelog for 0.7.7</H2>
            <ul>
              <li>Fix issue with "Unsupported gitflow version" message presented at startup #328 #329</li>
              <li>Support for 2021.2 build</li>
            </ul>
        
            <H2>Changelog for 0.7.6</H2>
            <ul>
              <li>Fix "Error using shortcuts" #322</li>
              <li>fix Finishing BugFix throws stacktrace #320</li>
              <li>Support for 2021.1 build</li>
            </ul>
        
            <H2>Changelog for 0.7.5</H2>
            <ul>
              <li>PluginException: Icon cannot be found in 'AllIcons.Vcs.CheckOut' #314 (@tumb1er)</li>
              <li>Support for 2020.3 build</li>
            </ul>
        
            <H2>Changelog for 0.7.4</H2>
            <ul>
              <li>Fix deprecations #298 (@fabmars)</li>
              <li>Support for 2020.2 build</li>
            </ul>
        
            <H2>Changelog for 0.7.3</H2>
            <ul>
              <li>Implemented sorting and filtering of track branch dialog #290 (@mmopitz)</li>
              <li>Fix Version 0.7.2 causes that Active Tool Windows only is showed in one project if you have several open #301 (@tumb1er)</li>
              <li>Fix Unsupported Git Flow version Fix #302 (@opherv)</li>
              <li>Fix init settings shown in UI are misleading (do not match default) #283 (@opherv)</li>
            </ul>
        
            <H2>Changelog for 0.7.2</H2>
            <ul>
              <li>Support for Idea build 200 #276 (@fabmars, @tumb1er )</li>
              <li>Fix Icon cannot be found in 'AllIcons.Vcs.' #286 (@fabmars)</li>
              <li>Fix finish release error (Mac OS) #273 (@opherv)</li>
              <li>Breaking 'Search Everywhere' dialog window for projects without git #265 (@opherv)</li>
            </ul>
        
            <H2>Changelog for 0.7.1</H2>
            <ul>
              <li>Support for Idea build 193 #259 (@opherv)</li>
              <li>Check that the user has AVH version of git flow installed, show dialog otherwise #253 (@opherv)</li>
              <li>Add safety which should help fix #249 - Init repo failed #259 (@opherv)</li>
              <li>Fix Memory leak of ProjectImpl and GitRepositoryImpl after projet is closed #255 (@opherv)</li>
              <li>Add icons to actions #232 (@opherv)</li>
            </ul>
        
            <H2>Changelog for 0.7.0</H2>
            <ul>
              <li>Fix NPE when clicking Gitflow menu #245 (@opherv)</li>
              <li>Fix "Init gitflow" doesn't update widget #247 (@opherv)</li>
              <li>Fix Wrong message when finishing a feature #144 (@opherv)</li>
              <li>Feature: Re-init gitflow (access from VCS>Git>Gitflow>Advanced menu) #50 (@bmwsedee/@opherv)</li>
              <li>"Feature": Don't show branch select combo on new Hotfix (@opherv)</li>
            </ul>
        
            <H2>Changelog for 0.6.9</H2>
            <ul>
              <li>Support for Idea build 192 #241 (@opherv)</li>
              <li>Feature: No Fast-forward option is not working #225 (@opherv)</li>
              <li>Hotfix: option -k to keep branch after performing finish #199 (@opherv)</li>
              <li>Exceptions #243 #235 #323 #223 (@bmwsedee)</li>
            </ul>
        
            <H2>Changelog for 0.6.8</H2>
            <ul>
              <li>Support for Idea build 191 #221 (@ottnorml)</li>
              <li>Fix performance issues in plugin #195 (@bmwsedee)</li>
            </ul>
        
            <p>Note - if you see 'no gitflow' in the status bar you will need to re-init using <code>git flow init -f</code></p>
        """
    }
}
