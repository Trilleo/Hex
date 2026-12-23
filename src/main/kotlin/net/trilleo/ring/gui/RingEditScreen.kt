package net.trilleo.ring.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigEntry
import net.trilleo.config.KeyCombo
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.ring.RingConfig
import net.trilleo.ring.RingRenderer
import net.trilleo.ring.RingState
import net.trilleo.ring.model.CommandRing
import net.trilleo.ring.model.RingSlice

/**
 * Edits one ring: its name, key and switch on a throwaway [ConfigCategory] — the pattern every rule editor in
 * the mod uses — and below them one row per slice, clockwise from the top, each opening [SliceEditScreen].
 */
class RingEditScreen(
    private val parent: RingsScreen?,
    private val ring: CommandRing,
) : Screen(Component.translatable("hex.ring.edit.title")) {

    private var list: ConfigEntryList? = null
    private var addButton: Button? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 2 + GAP) / 2
        addButton = addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.edit.add_slice")) { addSlice() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.edit.add_slice.tooltip", RingConfig.SLICES_MAX)))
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
        list?.show(
            listOf(
                category.title to category.entries,
                Component.translatable("hex.ring.edit.slices", ring.slices.size, RingConfig.SLICES_MAX) to sliceRows(),
            ),
            preserveScroll,
        )
        addButton?.active = ring.slices.size < RingConfig.SLICES_MAX
    }

    private fun buildCategory(): ConfigCategory = ConfigCategory.build("ring_edit") {
        toggle(
            "enabled",
            default = true,
            get = { ring.enabled },
            set = { ring.enabled = it; RingConfig.save() },
        )
        text(
            "name",
            default = "",
            get = { ring.name },
            set = { ring.name = RingConfig.uniqueName(it, except = ring); RingConfig.markDirty() },
            validate = { typed ->
                if (typed.isBlank()) Component.translatable("hex.ring.edit.name.blank") else null
            },
        )
        keybind(
            "key",
            default = KeyCombo(InputConstants.UNKNOWN.value),
            get = { KeyCombo(ring.scancode, ring.ctrl, ring.shift, ring.alt) },
            set = { combo ->
                // A ring is only ever opened by a press, so changing its key mid-hold could strand it open.
                RingState.close(minecraft)
                ring.scancode = combo.scancode
                ring.ctrl = combo.ctrl
                ring.shift = combo.shift
                ring.alt = combo.alt
                RingConfig.save()
            },
        )
    }

    /** One button row per slice, labelled with where it sits and what it is called. */
    private fun sliceRows(): List<ConfigEntry> = ConfigCategory.build("ring_edit") {
        ring.slices.forEachIndexed { i, slice ->
            action(
                Component.translatable("hex.ring.edit.slice", i + 1, RingRenderer.nameOf(slice)),
                Component.translatable("hex.ring.edit.slice.tooltip"),
            ) { _ -> minecraft.gui.setScreen(SliceEditScreen(this@RingEditScreen, ring, slice)) }
        }
    }.entries

    private fun addSlice() {
        if (ring.slices.size >= RingConfig.SLICES_MAX) return
        val slice: RingSlice = RingConfig.newSlice()
        ring.slices.add(slice)
        RingConfig.normalizeNow()
        RingConfig.save()
        minecraft.gui.setScreen(SliceEditScreen(this, ring, slice))
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        RingConfig.save()
        parent?.refreshRows()
    }

    /** Back from a slice editor: `init` runs only the first time, so the slice rows are refreshed here. */
    override fun added() {
        super.added()
        if (list != null) rebuild()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 40
        const val BUTTON_WIDTH = 100
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
    }
}
