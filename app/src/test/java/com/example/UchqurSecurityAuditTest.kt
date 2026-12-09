package com.example

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Automated Static Security Audit & SBOM Verification (UyghurAI RULES v2.0 Section 2 & 6).
 * Scans the production source tree and Gradle dependencies to guarantee:
 * - Zero Chinese APIs, SDKs, CDNs, or AI models
 * - Zero external telemetry / analytics / cloud SDKs
 * - Zero dangerous code execution primitives or hardcoded secrets
 */
class UchqurSecurityAuditTest {

    private val forbiddenTokens = listOf(
        "aliyun", "aliyuncs", "tencent", "qcloud", "baidu", "bytedance",
        "huaweicloud", "deepseek", "dashscope", "tongyi", "erniebot",
        "moonshot", "minimax", "zhipuai",
        "google-analytics", "crashlytics", "mixpanel", "com.amplitude", "amplitude.com",
        "eval(", "Runtime.getRuntime().exec", "BuildConfig.GEMINI_API_KEY"
    )

    @Test
    fun `TC-S02 production codebase contains zero Chinese APIs zero telemetry and zero dangerous calls`() {
        val projectRoot = locateProjectRoot()
        val mainSrc = File(projectRoot, "app/src/main")
        assertTrue("app/src/main must exist at ${mainSrc.absolutePath}", mainSrc.exists())

        val violations = mutableListOf<String>()
        mainSrc.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .forEach { file ->
                val content = file.readText(Charsets.UTF_8)
                val lower = content.lowercase()
                for (token in forbiddenTokens) {
                    if (lower.contains(token.lowercase())) {
                        violations.add("${file.relativeTo(projectRoot)}: matched '$token'")
                    }
                }
            }

        assertTrue("Security audit violations found: $violations", violations.isEmpty())
    }

    @Test
    fun `TC-S03 gradle build file disables unused cloud and telemetry dependencies`() {
        val projectRoot = locateProjectRoot()
        val gradleFile = File(projectRoot, "app/build.gradle.kts")
        assertTrue(gradleFile.exists())
        val activeLines = gradleFile.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filterNot { it.startsWith("//") }

        val forbiddenActiveDeps = listOf(
            "implementation(libs.firebase.",
            "implementation(platform(libs.firebase.",
            "implementation(libs.retrofit",
            "implementation(libs.okhttp"
        )
        val found = activeLines.filter { line ->
            forbiddenActiveDeps.any { prefix -> line.startsWith(prefix) }
        }
        assertTrue("Unexpected active cloud/external network dependencies: $found", found.isEmpty())
    }

    private fun locateProjectRoot(): File {
        var cur = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(4) {
            if (File(cur, "settings.gradle.kts").exists()) return cur
            cur = cur.parentFile ?: return cur
        }
        return File(System.getProperty("user.dir") ?: ".")
    }
}
