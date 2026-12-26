package net.trilleo.suggest.context

import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.trilleo.chat.ChatChannels
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.TabList
import net.trilleo.suggest.model.People
import net.trilleo.util.TextClean

/**
 * The names and the made-up words a correction has to keep its hands off, read off the running game.
 *
 * Skyblock adds items faster than any list could follow, but what the player is likely to write about is mostly what
 * they carry, what the scoreboard says and what the server has just announced, and all of that arrives spelled right.
 * Nothing here is written anywhere.
 */
object Surroundings {

    /** Who has said something lately. In a guild or a party that is rarely anybody standing nearby. */
    private val speakers = LinkedHashSet<String>()

    /** The name and lore of everything the player carries or wears, the scoreboard and the player list. */
    fun writing(client: Minecraft): List<String> {
        val lines = ArrayList<String>()
        client.player?.let { player ->
            (player.inventory.nonEquipmentItems + EquipmentSlot.entries.map(player::getItemBySlot))
                .filterNot { it.isEmpty }.distinctBy { it.hoverName.string }.forEach { describe(it, lines) }
        }
        lines += Sidebar.lines
        lines += TabList.lines
        return lines
    }

    private fun describe(stack: ItemStack, into: MutableList<String>) {
        into += TextClean.strip(stack.hoverName.string)
        stack.get(DataComponents.LORE)?.lines()?.mapTo(into) { TextClean.strip(it.string) }
    }

    /** Everyone around, everyone who has spoken, and everyone the player deals with. */
    fun people(client: Minecraft): List<String> =
        OnlinePlayers.names(client) + speakers + People.all(System.currentTimeMillis()).values.map { it.name }

    /** Notes who said [line], if anybody did. Returns whether it was somebody talking, rather than the server. */
    fun spoke(line: String): Boolean {
        // The second is how every server but Hypixel writes it.
        if (ChatChannels.of(line) == null && !line.startsWith("<")) return false
        val name = NAME.findAll(line.substringBefore(": ").substringBefore('>').replace(BRACKETS, " ")).lastOrNull()?.value ?: return true
        speakers.remove(name)
        speakers += name
        if (speakers.size > MOST) speakers.remove(speakers.first())
        return true
    }

    /** A rank before the name, and a guild tag after it. */
    private val BRACKETS = Regex("\\[[^\\[\\]]*]")
    private val NAME = Regex("[A-Za-z0-9_]{2,16}")
    private const val MOST = 300
}
