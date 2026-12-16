package net.trilleo.chatshare.gui

import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.trilleo.chatshare.ChatShare
import net.trilleo.chatshare.ChatShareConfig
import net.trilleo.chatshare.ShareChannel
import net.trilleo.chatshare.SharePiece

/**
 * The share-to-chat panel: tick what to include, pick a channel, read the preview, then send it, edit it in
 * the chat box first, or copy it.
 *
 * Every choice is written back to [ChatShareConfig] as it is made, so the panel reopens as it was left.
 *
 * The preview is rebuilt every tick rather than only on a click, because most of what it shows moves on its
 * own — the player's coordinates while they walk with the panel open, the Skyblock clock every few seconds.
 * What the preview shows is therefore always what Send would send at that moment.
 *
 * @param fromInventory whether this was opened from the inventory button; closing then goes back to the
 *   inventory instead of to the game.
 */
class ChatShareScreen(private val fromInventory: Boolean) : Screen(Component.translatable("hex.chat_share.title")) {

    private val selected: MutableSet<SharePiece> = LinkedHashSet(ChatShareConfig.pieces)
    private var channel: ShareChannel = ChatShareConfig.channel

    private val pieceButtons = LinkedHashMap<SharePiece, Button>()

    /** Each piece's last rendered value, so a tooltip is rebuilt only when what it says changed. */
    private val lastValues = HashMap<SharePiece, String?>()

    private lateinit var channelButton: Button
    private lateinit var targetBox: EditBox
    private lateinit var sendButton: Button
    private lateinit var editButton: Button
    private lateinit var copyButton: Button

    /** The message body, without channel. */
    private var body: String = ""

    /** The command that would be sent, or null when Send is not possible yet. */
    private var line: String? = null

    /** Ticks left on the "Copied" label before the copy button reads "Copy" again. */
    private var copiedTicks = 0

    private val left get() = width / 2 - PANEL_WIDTH / 2
    private val top get() = height / 2 - PANEL_HEIGHT / 2

    override fun init() {
        pieceButtons.clear()
        lastValues.clear()

        SharePiece.entries.forEachIndexed { index, piece ->
            val x = left + (index % 2) * (COLUMN_WIDTH + GAP)
            val y = top + PIECES_Y + (index / 2) * ROW_HEIGHT
            pieceButtons[piece] = addRenderableWidget(
                Button.builder(pieceLabel(piece, available = true)) { toggle(piece) }
                    .bounds(x, y, COLUMN_WIDTH, BUTTON_HEIGHT)
                    .build(),
            )
        }

        channelButton = addRenderableWidget(
            Button.builder(channelLabel()) { cycleChannel() }
                .bounds(left, top + CHANNEL_Y, COLUMN_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.chat_share.channel.tooltip")))
                .build(),
        )

        targetBox = EditBox(
            font,
            left + COLUMN_WIDTH + GAP + 1,
            top + CHANNEL_Y + 1,
            COLUMN_WIDTH - 2,
            BUTTON_HEIGHT - 2,
            Component.translatable("hex.chat_share.target"),
        )
        targetBox.setMaxLength(MAX_NAME_LENGTH)
        targetBox.setHint(Component.translatable("hex.chat_share.target").withStyle(ChatFormatting.DARK_GRAY))
        targetBox.setValue(ChatShareConfig.settings.target)
        targetBox.setResponder {
            ChatShareConfig.settings.target = it.trim()
            ChatShareConfig.markDirty()
            refresh()
        }
        addRenderableWidget(targetBox)

        val buttonY = top + BUTTONS_Y
        var x = left
        sendButton = addRenderableWidget(
            Button.builder(Component.translatable("hex.chat_share.send")) { send() }
                .bounds(x, buttonY, ACTION_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.chat_share.send.tooltip")))
                .build(),
        )
        x += ACTION_WIDTH + GAP
        editButton = addRenderableWidget(
            Button.builder(Component.translatable("hex.chat_share.edit")) { editInChat() }
                .bounds(x, buttonY, ACTION_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.chat_share.edit.tooltip")))
                .build(),
        )
        x += ACTION_WIDTH + GAP
        copyButton = addRenderableWidget(
            Button.builder(Component.translatable("hex.chat_share.copy")) { copy() }
                .bounds(x, buttonY, ACTION_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.chat_share.copy.tooltip")))
                .build(),
        )
        x += ACTION_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.chat_share.cancel")) { onClose() }
                .bounds(x, buttonY, ACTION_WIDTH, BUTTON_HEIGHT)
                .build(),
        )

        refresh()
    }

    override fun tick() {
        super.tick()
        if (copiedTicks > 0 && --copiedTicks == 0) {
            copyButton.message = Component.translatable("hex.chat_share.copy")
        }
        refresh()
    }

    /** Rebuilds the preview and everything that depends on it: labels, tooltips, which actions are possible. */
    private fun refresh() {
        val client = minecraft
        SharePiece.entries.forEach { piece ->
            val value = piece.render(client)
            val button = pieceButtons[piece] ?: return@forEach
            button.message = pieceLabel(piece, available = value != null)
            if (!lastValues.containsKey(piece) || lastValues[piece] != value) {
                lastValues[piece] = value
                button.setTooltip(
                    Tooltip.create(
                        if (value == null) {
                            Component.translatable("hex.chat_share.unavailable")
                        } else {
                            Component.literal(value)
                        },
                    ),
                )
            }
        }

        targetBox.visible = channel == ShareChannel.PRIVATE
        body = ChatShare.compose(client, selected)
        line = ChatShare.commandLine(channel, ChatShareConfig.settings.target, body)

        sendButton.active = line != null
        editButton.active = line != null
        copyButton.active = body.isNotEmpty()
    }

    private fun toggle(piece: SharePiece) {
        if (!selected.remove(piece)) selected += piece
        // Stored in panel order whatever order they were ticked in, so the message reads the same way each time.
        ChatShareConfig.settings.pieces = SharePiece.entries.filter { it in selected }.mapTo(mutableListOf()) { it.id }
        ChatShareConfig.markDirty()
        refresh()
    }

    private fun cycleChannel() {
        channel = channel.next()
        ChatShareConfig.settings.channel = channel.id
        ChatShareConfig.markDirty()
        channelButton.message = channelLabel()
        refresh()
        if (channel == ShareChannel.PRIVATE) setFocused(targetBox)
    }

    private fun send() {
        val command = line ?: return
        // Close first, so the line lands in a chat the player can see rather than behind the panel.
        minecraft.gui.setScreen(null)
        ChatShare.send(minecraft, command)
    }

    /** Opens the chat box with the whole command typed in, for the player to adjust and send themselves. */
    private fun editInChat() {
        val command = line ?: return
        minecraft.gui.setScreen(ChatScreen("/$command", false))
    }

    /** Copies the message alone, without the channel command — it is going somewhere else, like Discord. */
    private fun copy() {
        if (body.isEmpty()) return
        minecraft.keyboardHandler.setClipboard(body)
        copyButton.message = Component.translatable("hex.chat_share.copied")
        copiedTicks = COPIED_TICKS
    }

    private fun pieceLabel(piece: SharePiece, available: Boolean): Component {
        val on = piece in selected
        val mark = Component.literal(if (on) "✔ " else "✘ ")
            .withStyle(if (on) ChatFormatting.GREEN else ChatFormatting.RED)
        return mark.append(piece.label.copy().withStyle(if (available) ChatFormatting.WHITE else ChatFormatting.GRAY))
    }

    private fun channelLabel(): Component =
        Component.translatable("hex.chat_share.channel", channel.label.copy().withStyle(ChatFormatting.AQUA))

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.fill(left - PADDING, top - PADDING, left + PANEL_WIDTH + PADDING, top + PANEL_HEIGHT + PADDING, PANEL_COLOR)

        extractor.centeredText(font, title, width / 2, top, TITLE_COLOR)
        extractor.text(font, Component.translatable("hex.chat_share.include"), left, top + INCLUDE_LABEL_Y, MUTED_COLOR)
        extractor.text(font, Component.translatable("hex.chat_share.send_to"), left, top + CHANNEL_LABEL_Y, MUTED_COLOR)
        extractor.text(font, Component.translatable("hex.chat_share.preview"), left, top + PREVIEW_LABEL_Y, MUTED_COLOR)

        val preview: Component = when {
            body.isEmpty() -> Component.translatable("hex.chat_share.preview.empty").withStyle(ChatFormatting.GRAY)
            line == null -> Component.translatable("hex.chat_share.preview.no_target").withStyle(ChatFormatting.GRAY)
            else -> Component.literal("/$line")
        }
        var y = top + PREVIEW_Y
        font.split(preview, PANEL_WIDTH).take(PREVIEW_LINES).forEach { row ->
            extractor.text(font, row, left, y, TITLE_COLOR)
            y += font.lineHeight + 1
        }

        // The slash counts towards Hypixel's limit too.
        val length = Component.translatable("hex.chat_share.length", line?.let { it.length + 1 } ?: 0, ChatShare.MAX_LINE)
        extractor.text(font, length, left + PANEL_WIDTH - font.width(length), top + PREVIEW_LABEL_Y, MUTED_COLOR)
    }

    override fun isPauseScreen(): Boolean = false

    /** Back to the inventory it was opened from, or to the game. */
    override fun onClose() {
        val player = minecraft.player
        minecraft.gui.setScreen(if (fromInventory && player != null) InventoryScreen(player) else null)
    }

    private companion object {
        const val PANEL_WIDTH = 260
        const val PANEL_HEIGHT = 210
        const val PADDING = 8
        const val GAP = 6
        const val COLUMN_WIDTH = (PANEL_WIDTH - GAP) / 2
        const val ACTION_WIDTH = (PANEL_WIDTH - GAP * 3) / 4
        const val BUTTON_HEIGHT = 20
        const val ROW_HEIGHT = 22

        const val INCLUDE_LABEL_Y = 16
        const val PIECES_Y = 28
        const val CHANNEL_LABEL_Y = 98
        const val CHANNEL_Y = 110
        const val PREVIEW_LABEL_Y = 138
        const val PREVIEW_Y = 150
        const val PREVIEW_LINES = 3
        const val BUTTONS_Y = 190

        const val MAX_NAME_LENGTH = 16
        const val COPIED_TICKS = 40

        const val PANEL_COLOR = 0xC0101010.toInt()
        const val TITLE_COLOR = 0xFFFFFFFF.toInt()
        const val MUTED_COLOR = 0xFFA0A0A0.toInt()
    }
}
