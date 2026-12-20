package net.trilleo.ring.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.keybind.gui.KeybindActionScreen
import net.trilleo.notebook.NoteIcon
import net.trilleo.ring.RingConfig
import net.trilleo.ring.RingRenderer
import net.trilleo.ring.RingState
import net.trilleo.ring.model.CommandRing
import net.trilleo.ring.model.RingSlice
import net.trilleo.ring.model.SliceKind
import net.trilleo.skyblock.SkyblockLocation
import java.util.*

/**
 * Edits one slice of [ring] on a throwaway [ConfigCategory]. The rows follow the slice's kind: a command slice
 * offers its command steps, a sub-ring slice offers the ring it opens. The footer moves the slice round the
 * ring and deletes it.
 */
class SliceEditScreen(
    private val parent: RingEditScreen,
    private val ring: CommandRing,
    private val slice: RingSlice,
) : Screen(Component.translatable("hex.ring.slice.title")) {

    private var list: ConfigEntryList? = null
    private var earlier: Button? = null
    private var later: Button? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 4 + GAP * 3) / 2
        earlier = addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.slice.earlier")) { move(-1) }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.slice.earlier.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        later = addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.slice.later")) { move(1) }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.slice.later.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.slice.delete")) { delete() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.slice.delete.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        rebuild(preserveScroll = false)
    }

    private fun rebuild(preserveScroll: Boolean = true) {
        val category = buildCategory()
        list?.show(listOf(category.title to category.entries), preserveScroll)
        val index = ring.slices.indexOf(slice)
        earlier?.active = index > 0
        later?.active = index >= 0 && index < ring.slices.size - 1
    }

    private fun buildCategory(): ConfigCategory = ConfigCategory.build("ring_slice") {
        text(
            "label",
            default = "",
            get = { slice.label },
            set = { slice.label = it.trim(); RingConfig.markDirty() },
        )
        text(
            "icon",
            default = "",
            get = { slice.icon },
            set = { slice.icon = it.trim().lowercase(Locale.ROOT); RingConfig.markDirty() },
            validate = { typed ->
                if (NoteIcon.known(typed)) null else Component.translatable("hex.ring.slice.icon.unknown", typed.trim())
            },
            suggestions = { itemIds() },
        )
        enum(
            "kind",
            default = SliceKind.COMMANDS,
            get = { slice.kind },
            set = { slice.kind = it; RingConfig.save(); rebuild() },
        )
        when (slice.kind) {
            SliceKind.COMMANDS -> action(
                Component.translatable(
                    "hex.config.ring_slice.commands",
                    slice.actions.count { it.command.isNotBlank() },
                ),
                Component.translatable("hex.config.ring_slice.commands.tooltip"),
            ) { screen ->
                minecraft.gui.setScreen(
                    KeybindActionScreen(
                        screen,
                        Component.translatable("hex.ring.slice.commands_heading", RingRenderer.nameOf(slice)),
                        slice.actions,
                    ),
                )
            }

            SliceKind.SUB_RING -> text(
                "sub_ring",
                default = "",
                get = { RingConfig.byId(slice.subRing)?.name.orEmpty() },
                set = { typed ->
                    RingConfig.byName(typed)?.let { slice.subRing = it.id }
                    RingConfig.markDirty()
                },
                validate = { typed ->
                    val target = RingConfig.byName(typed)
                    when {
                        target == null -> Component.translatable("hex.ring.slice.sub_ring.unknown", typed.trim())
                        target === ring -> Component.translatable("hex.ring.slice.sub_ring.self")
                        else -> null
                    }
                },
                suggestions = { RingConfig.settings.rings.filter { it !== ring }.map { it.name } },
            )
        }
        // Re-read every frame by the renderer, so chroma animates.
        color(
            "color",
            default = "",
            chroma = true,
            get = { slice.color },
            set = { slice.color = it; RingConfig.save() },
        )
        text(
            "islands",
            default = "",
            get = { slice.islands },
            set = { slice.islands = it; slice.islands = slice.islandList().joinToString(", "); RingConfig.markDirty() },
            suggestions = ::islandSuggestions,
        )
    }

    private fun move(by: Int) {
        val from = ring.slices.indexOf(slice)
        val to = from + by
        if (from < 0 || to !in ring.slices.indices) return
        // The open ring holds its own list of slices; moving one under it would make the pointer pick another.
        RingState.close(minecraft)
        Collections.swap(ring.slices, from, to)
        RingConfig.save()
        rebuild()
    }

    private fun delete() {
        RingState.close(minecraft)
        ring.slices.remove(slice)
        RingConfig.save()
        onClose()
    }

    /** The islands worth offering: where the player is now, then every island another slice already names. */
    private fun islandSuggestions(): List<String> {
        val seen = LinkedHashSet<String>()
        SkyblockLocation.current?.let(seen::add)
        RingConfig.settings.rings.forEach { r -> r.slices.forEach { s -> seen.addAll(s.islandList()) } }
        return seen.toList()
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        RingConfig.save()
    }

    /** Back from the command editor: `init` runs only the first time, so the Commands row's count is refreshed here. */
    override fun added() {
        super.added()
        if (list != null) rebuild()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 40
        const val BUTTON_WIDTH = 80
        const val BUTTON_HEIGHT = 20
        const val GAP = 6

        /** Every item id this client knows, sorted, built once on first use. */
        private val ITEM_IDS: List<String> by lazy {
            BuiltInRegistries.ITEM.keySet().map { it.toString() }.sorted()
        }

        fun itemIds(): List<String> = ITEM_IDS
    }
}
