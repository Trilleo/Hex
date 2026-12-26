package net.trilleo.suggest.context

import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.tree.CommandNode
import com.mojang.brigadier.tree.LiteralCommandNode
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.Minecraft
import net.trilleo.suggest.correct.Outline

/**
 * What the game itself knows about commands: those the server has announced, and those other mods have added.
 *
 * The announced ones are only ever evidence *for* a command. Hypixel leaves plenty out, so a command missing from the
 * tree may still be real, and only the server's answer settles it. A mod's own commands are different: they run here, so
 * whether a line is one can be known before it is sent.
 */
object CommandTree : Outline {

    /** What this client will do with a line. */
    enum class Verdict {
        /** A mod's command, and a complete one. The server never sees it. */
        HANDLED,

        /** A mod's command with something wrong in it. The server never sees this either. */
        MISTYPED,

        /** Not a mod's command, or not enough of one to run. It goes to the server, which will have its own answer. */
        SENT,
    }

    /**
     * Follows what Fabric does with the line, including the odd part: a mod's command that stops short of anything that
     * can run counts as *unknown*, and unknown commands go on to the server.
     */
    fun verdict(line: String): Verdict {
        val dispatcher = ClientCommands.getActiveDispatcher() ?: return Verdict.SENT
        val source = Minecraft.getInstance().connection?.suggestionsProvider as? FabricClientCommandSource
            ?: return Verdict.SENT
        val parsed = dispatcher.parse(line, source)
        if (parsed.context.nodes.isEmpty()) return Verdict.SENT
        if (parsed.reader.canRead()) {
            val problem = parsed.exceptions.values.singleOrNull()?.type
            val passedOn = CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherParseException()
            return if (problem === passedOn) Verdict.SENT else Verdict.MISTYPED
        }
        return if (parsed.context.lastChild.command != null) Verdict.HANDLED else Verdict.SENT
    }

    /** Whether [name] is a mod's command. */
    fun isClient(name: String): Boolean = ClientCommands.getActiveDispatcher()?.root?.getChild(name) != null

    /** Whether anyone, the server or a mod, says there is a command called [name]. */
    override fun knows(name: String): Boolean = isClient(name) || serverRoot()?.getChild(name) != null

    /** The name of every command the server or a mod has announced. */
    override fun names(): List<String> =
        (serverRoot()?.children.orEmpty() + ClientCommands.getActiveDispatcher()?.root?.children.orEmpty())
            .map { it.name }

    /** How many of the words after the command are fixed words of it. See [net.trilleo.suggest.model.CommandParser.literals]. */
    fun literals(tokens: List<String>): Int =
        maxOf(depth(ClientCommands.getActiveDispatcher()?.root, tokens), depth(serverRoot(), tokens))

    override fun choices(path: List<String>): Collection<String>? {
        val name = path.firstOrNull() ?: return null
        var node: CommandNode<*> = (if (isClient(name)) ClientCommands.getActiveDispatcher()?.root else serverRoot()) ?: return null
        path.forEach { word ->
            node = node.getChild(word)?.takeIf { it is LiteralCommandNode<*> } ?: return null
            node = node.redirect ?: node
        }
        return node.children.takeIf { children -> children.isNotEmpty() && children.all { it is LiteralCommandNode<*> } }
            ?.map { it.name }
    }

    private fun depth(root: CommandNode<*>?, tokens: List<String>): Int {
        var node = root ?: return 0
        tokens.forEachIndexed { i, token ->
            val word = if (i == 0) token.removePrefix("/") else token
            node = node.getChild(word)?.takeIf { it is LiteralCommandNode<*> } ?: return (i - 1).coerceAtLeast(0)
        }
        return tokens.size - 1
    }

    private fun serverRoot(): CommandNode<*>? = Minecraft.getInstance().connection?.commands?.root
}
