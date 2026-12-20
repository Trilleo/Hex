package net.trilleo.privacy

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readLines

/**
 * Keeps privacy mode honest for features that do not exist yet.
 *
 * [HexNet] is the only place allowed to open a network connection, because it is the place that refuses to while
 * privacy mode is on. A feature that builds its own client would quietly bypass the mode, so this test reads the
 * mod's source and fails on any way out of the computer that does not go through the gate. If it fails for your
 * change: get a client from `HexNet.client { … }` instead.
 */
class NetworkGateTest {

    /** The gate itself, which is the one file allowed to do this. */
    private val allowed = setOf("src/main/kotlin/net/trilleo/privacy/HexNet.kt")

    /** Ways to reach the network from the JVM, or from the libraries a Fabric mod might pull in. */
    private val forbidden = listOf(
        Regex("""HttpClient\s*\.\s*new(Builder|HttpClient)"""),
        Regex("""HttpURLConnection"""),
        Regex("""\.openConnection\s*\("""),
        Regex("""\.openStream\s*\("""),
        Regex("""\.toURL\s*\("""),
        Regex("""\b(Server|Datagram|Multicast|SSL)?Socket\s*\("""),
        Regex("""\bSocketChannel\s*\.\s*open"""),
        Regex("""\bokhttp3\b|\bio\.ktor\b|\borg\.apache\.http\b"""),
    )

    @Test
    fun `nothing reaches the network except through HexNet`() {
        val root = Path.of("src/main")
        assertTrue(Files.isDirectory(root), "run from the project root; no $root here")
        val offences = Files.walk(root).use { paths ->
            paths.filter { it.extension == "kt" || it.extension == "java" }
                .filter { it.invariantSeparatorsPathString !in allowed }
                .toList()
        }.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                val code = line.substringBefore("//").trimStart()
                if (code.startsWith("*") || code.startsWith("/*")) return@mapIndexedNotNull null // KDoc
                forbidden.firstOrNull { it.containsMatchIn(code) }
                    ?.let { "${file.invariantSeparatorsPathString}:${index + 1}: ${line.trim()}" }
            }
        }
        assertTrue(
            offences.isEmpty(),
            "These open a connection without going through HexNet, so privacy mode cannot stop them:\n" +
                offences.joinToString("\n"),
        )
    }
}
