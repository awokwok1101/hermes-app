package com.m57.hermescontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the ktlint Gradle tasks against reverting to a whole-project file glob.
 *
 * Regression: `ktlint "app/src/**/*.kt"` made ktlint walk the entire repository tree
 * (including `app/build/`) to resolve the glob, so it stat'ed files that `dexBuilderDebug`
 * was concurrently deleting and threw `java.nio.file.NoSuchFileException: .../BuildConfig.dex`.
 * The tasks must scope file discovery to `app/src` only so the build output tree is never touched.
 */
class KtlintTaskScopeTest {
    @Test
    fun `ktlint tasks scope file discovery to app src`() {
        val buildScript = File(repoRoot(), "app/build.gradle.kts").readText()
        val checkBlock = taskBlock(buildScript, "ktlintCheck")
        val formatBlock = taskBlock(buildScript, "ktlintFormat")

        // The buggy glob that forced a whole-repo walk.
        assertFalse(
            "ktlintCheck must not use the whole-tree glob",
            checkBlock.contains("app/src/**/*.kt"),
        )
        assertFalse(
            "ktlintFormat must not use the whole-tree glob",
            formatBlock.contains("app/src/**/*.kt"),
        )

        // Discovery must be pinned to app/src so app/build is never walked.
        assertTrue(
            "ktlintCheck must scope discovery to app/src",
            checkBlock.contains("find app/src"),
        )
        assertTrue(
            "ktlintFormat must scope discovery to app/src",
            formatBlock.contains("find app/src"),
        )
    }

    private fun taskBlock(
        script: String,
        name: String,
    ): String =
        script
            .substringAfter("tasks.register<Exec>(\"$name\")")
            .substringBefore("tasks.register<Exec>(")

    private fun repoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir"))
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        throw IllegalStateException("Could not locate repository root from ${System.getProperty("user.dir")}")
    }
}
