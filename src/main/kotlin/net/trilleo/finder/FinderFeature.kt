package net.trilleo.finder

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.BlockHitResult
import net.trilleo.Hex
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.config.gui.ConfirmActionScreen
import net.trilleo.feature.Feature
import net.trilleo.finder.gui.CraftScreen
import net.trilleo.finder.gui.ItemFinderScreen
import net.trilleo.finder.model.FinderIndex
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.PlaceGroup
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.SackText
import net.trilleo.finder.model.StoredPlace
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.ProfileText
import net.trilleo.skyblock.Sidebar
import net.trilleo.util.Notify
import net.trilleo.util.TextClean
import java.util.*
import java.util.concurrent.CompletableFuture

/**
 * Remembers what is in every container the player opens, and finds it again.
 *
 * This is the doors in and the wiring. [MenuReader] reads the menus, [IslandWatch] tells the chests of the island apart,
 * [ItemStore] keeps it all, [Guide] leads the player to what was found, and [SackWithdrawal] fetches from the sacks.
 *
 * [enabled] stays true and [FinderSettings.enabled] decides instead, because the settings tab of a disabled feature is
 * hidden and there would be no way to switch it back on.
 */
object FinderFeature : Feature {
    override val id: String = "find"

    private lateinit var openKey: KeyMapping
    private val on: Boolean get() = FinderConfig.settings.enabled

    override fun onInit() {
        FinderConfig.load()
        openKey = KeyMapping("key.hex.find.open", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
        KeyMappingHelper.registerKeyMapping(openKey)
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is AbstractContainerScreen<*>) return@register
            ScreenEvents.afterExtract(screen).register { target, extractor, _, _, _ -> GuideRenderer.drawSlots(target, extractor) }
        }
    }

    override fun onClientTick(client: Minecraft) {
        // Whether it is on or not, so that what was read before it was switched off is still saved.
        ItemStore.tick(client)
        while (openKey.consumeClick()) open(client, null, "")
        if (!on) return
        MenuReader.tick(client)
        IslandWatch.tick(client)
        SackWithdrawal.tick(client)
        Guide.tick(client)
        GuideRenderer.tick(client)
    }

    override fun onWorldJoin(client: Minecraft) {
        MenuReader.reset()
        IslandWatch.reset()
    }

    override fun onWorldLeave(client: Minecraft) {
        MenuReader.reset()
        IslandWatch.reset()
        SackWithdrawal.reset()
        ItemStore.flush()
        index = null
    }

    override fun onUseBlock(client: Minecraft, hit: BlockHitResult): Boolean {
        if (on) IslandWatch.onUseBlock(client, hit)
        return true
    }

    override fun onUseEntity(client: Minecraft, entity: Entity) {
        if (on) IslandWatch.onUseEntity(entity)
    }

    override fun onChatReceive(message: Component): Boolean {
        val line = TextClean.strip(message.string)
        if (ProfileText.profileId(line) != null) IslandWatch.onProfileNamed()
        if (Sidebar.onSkyblock && FinderConfig.covers(PlaceGroup.SACKS)) readSacks(message, line)
        return true
    }

    private fun readSacks(message: Component, line: String) {
        val now = System.currentTimeMillis()
        SackText.moved(line)?.let { (amount, name) ->
            SackWithdrawal.onMoved(name, amount)
            return ItemStore.edit { it.withdrew(name, amount, now) }
        }
        SackText.noneLeft(line)?.let { name ->
            SackWithdrawal.onNoneLeft(name)
            return ItemStore.edit { it.noneLeft(name, now) }
        }
        if (!SackText.isMessage(line)) return
        val read = SackText.message(line, hovers(message))
        ItemStore.edit { ledger -> ledger.sackMessage(read, now, ::idOf) }
    }

    /** The texts shown when hovering any part of [message], each line without its decoration. */
    private fun hovers(message: Component): List<String> = message.toFlatList().mapNotNull { part ->
        (part.style.hoverEvent as? HoverEvent.ShowText)?.value()?.string
            ?.split('\n')?.joinToString("\n") { TextClean.strip(it) }
    }.distinct()

    /** The id of the item called exactly [name], if the live data has it. */
    private fun idOf(name: String): String? =
        SkyblockRepo.data.items.search(name, 1).firstOrNull()?.takeIf { it.name.equals(name, ignoreCase = true) }?.id

    override fun onShutdown() = ItemStore.shutdown()

    // ---- searching -------------------------------------------------------------------------------------

    fun open(client: Minecraft, parent: Screen?, query: String) = client.gui.setScreen(ItemFinderScreen(parent, query))

    /** What an index was built from. As long as none of it changes, neither does the index. */
    private data class Basis(val ledger: ItemLedger, val revision: Int, val inventory: Int, val data: SkyblockData, val covered: List<PlaceGroup>)

    private var basis: Basis? = null
    private var index: FinderIndex? = null

    /**
     * Everything there is to search, as of now. Kept until something changes, because a command asks for it on every
     * letter that is typed.
     */
    fun index(client: Minecraft): FinderIndex {
        val now = Basis(
            ItemStore.ledger, ItemStore.ledger.revision, client.player?.inventory?.timesChanged ?: -1, SkyblockRepo.data,
            PlaceGroup.entries.filter(FinderConfig::covers),
        )
        index?.let { if (basis == now) return it }
        val carried = Carried.place(client)
        val places = stored() + listOfNotNull(carried?.takeIf { FinderConfig.covers(it.key.kind.group) })
        val words = FinderIndex.Words(::typeOf, { SkyblockRepo.data.items[it]?.name }) { UpgradeNames.of(it).string }
        val built = FinderIndex(places, carried?.items?.mapNotNullTo(HashSet()) { it.uuid }.orEmpty(), words) { PlaceNames.of(it).string }
        // The tooltips are what takes long to prepare, and most of what is typed never gets as far as them.
        CompletableFuture.runAsync(built::warm)
        index = built
        basis = now
        return built
    }

    private fun stored(): List<StoredPlace> = ItemStore.ledger.all().filter { FinderConfig.covers(it.key.kind.group) }

    /**
     * What the player owns, for choosing from: what they carry, and what is remembered of the rest. What is in their hands
     * needs no remembering, so that part is there with this feature switched off, too.
     */
    fun owned(client: Minecraft): List<StoredPlace> = listOfNotNull(Carried.place(client)) + stored()

    /**
     * Exactly which item [face] is. What a sack message or an older Hex recorded is known by its name only, which will do
     * where no other item is called the same.
     */
    fun typeOf(face: ItemFace): String? =
        face.type ?: SkyblockRepo.data.items.named(face.detail.ifEmpty { face.name })?.id

    // ---- commands --------------------------------------------------------------------------------------

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        registerCraft(hex)
        hex.then(
            Commands.literal("find")
                // Bare, it opens the search: that is what the command is for.
                .executes { ctx -> openLater(ctx.source.client, "") }
                .then(Commands.literal("stop").executes { ctx ->
                    Guide.clear()
                    Commands.feedback(ctx.source, Component.translatable("hex.find.stopped"))
                    1
                })
                .then(Commands.literal("status").executes { ctx -> status(ctx.source) })
                .then(Commands.literal("forget").executes { ctx ->
                    val client = ctx.source.client
                    client.execute { confirmForget(client, null) }
                    1
                })
                .then(
                    Commands.literal("label")
                        .executes { ctx -> label(ctx.source, "") }
                        .then(
                            Commands.argument("name", StringArgumentType.greedyString())
                                .executes { ctx -> label(ctx.source, StringArgumentType.getString(ctx, "name")) },
                        ),
                )
                .then(
                    Commands.argument("item", StringArgumentType.greedyString())
                        .suggests { ctx, builder ->
                            val owned = index(ctx.source.client).search(builder.remaining).asSequence().map { it.face.name }
                            val others = SkyblockRepo.data.items.search(builder.remaining, MOST_SUGGESTED).asSequence().map { it.name }
                            (owned + others).distinct().take(MOST_SUGGESTED).forEach(builder::suggest)
                            builder.buildFuture()
                        }
                        .executes { ctx -> openLater(ctx.source.client, StringArgumentType.getString(ctx, "item")) },
                ),
        )
    }

    private fun registerCraft(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("craft")
                .executes { ctx ->
                    val last = CraftScreen.last
                    if (last == null) {
                        Commands.error(ctx.source, Component.translatable("hex.craft.none_yet"))
                        return@executes 0
                    }
                    craftLater(ctx.source.client, last.type, last.amount)
                }
                .then(
                    Commands.argument("item", StringArgumentType.greedyString())
                        .suggests { _, builder ->
                            val data = SkyblockRepo.data
                            data.items.search(builder.remaining, MOST_ITEMS).asSequence().filter { data.book.of(it.id).isNotEmpty() }
                                .map { it.name }.distinct().take(MOST_SUGGESTED).forEach(builder::suggest)
                            builder.buildFuture()
                        }
                        .executes { ctx -> craft(ctx.source, StringArgumentType.getString(ctx, "item")) },
                ),
        )
    }

    /** Opens the crafting helper for the item [typed] means best: one with a recipe, if there is one among them. */
    private fun craft(source: FabricClientCommandSource, typed: String): Int {
        val data = SkyblockRepo.data
        if (data.items.size == 0) {
            Commands.error(source, Component.translatable("hex.repo.item.no_data"))
            return 0
        }
        val found = data.items.search(typed, MOST_ITEMS)
        val item = found.firstOrNull { data.book.of(it.id).isNotEmpty() } ?: found.firstOrNull()
        if (item == null) {
            Commands.error(source, Component.translatable("hex.repo.item.none", typed))
            return 0
        }
        return craftLater(source.client, item.id, 1)
    }

    private fun craftLater(client: Minecraft, type: String, amount: Long): Int {
        client.execute { client.gui.setScreen(CraftScreen(null, type, amount)) }
        return 1
    }

    /** Deferred: a screen opened by a command is closed again along with the chat it was typed in. */
    private fun openLater(client: Minecraft, query: String): Int {
        client.execute { open(client, null, query) }
        return 1
    }

    private fun status(source: FabricClientCommandSource): Int {
        if (!ItemStore.ready) {
            Commands.feedback(source, Component.translatable("hex.find.empty.no_profile"))
            return 1
        }
        val places = ItemStore.ledger.all()
        Commands.feedback(source, Component.translatable("hex.find.status", places.size, places.sumOf { it.items.size }))
        places.groupBy { it.key.kind.group }.toSortedMap().forEach { (group, all) ->
            val age = PlaceNames.age(System.currentTimeMillis() - all.maxOf { it.knownAt })
            Commands.feedback(source, Component.translatable("hex.find.status.group", PlaceNames.group(group), all.size, age))
        }
        return 1
    }

    /** Names the chest the player is looking at. */
    private fun label(source: FabricClientCommandSource, name: String): Int {
        val client = source.client
        val hit = client.hitResult as? BlockHitResult
        val click = if (IslandWatch.onOwnIsland && hit != null) IslandWatch.clickAt(client.level!!, hit.blockPos) else null
        if (click == null || !ItemStore.ready) {
            Commands.error(source, Component.translatable("hex.find.label.no_chest"))
            return 0
        }
        val label = name.trim().take(MOST_LABEL)
        val ledger = ItemStore.ledger
        val known = ledger.at(click.spot)
        if (known == null && label.isNotEmpty()) {
            ledger.put(StoredPlace(PlaceKey(PlaceKind.CHEST, pos = click.spot), emptyList(), 0, title = click.block, other = click.other))
        }
        ledger.at(click.spot)?.let { ledger.rename(it.key, label) }
        Commands.feedback(
            source,
            if (label.isEmpty()) Component.translatable("hex.find.label.removed")
            else Component.translatable(if (known == null) "hex.find.label.done_unopened" else "hex.find.label.done", label),
        )
        return 1
    }

    private fun confirmForget(client: Minecraft, parent: Screen?) {
        client.gui.setScreen(
            ConfirmActionScreen(
                parent = parent,
                title = Component.translatable("hex.find.forget.title"),
                message = Component.translatable("hex.find.forget.message"),
                detail = Component.translatable("hex.find.forget.detail"),
                choices = listOf(
                    ConfirmActionScreen.Choice(Component.translatable("hex.find.forget.confirm")) {
                        Guide.clear()
                        ItemStore.ledger.clear()
                        Notify.chat(client, Component.translatable("hex.find.forget.done"))
                    },
                    ConfirmActionScreen.Choice(Component.translatable("gui.cancel"), null),
                ),
            ),
        )
    }

    // ---- settings --------------------------------------------------------------------------------------

    private val defaults = FinderSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("item_finder", ConfigGroup.ITEMS) {
        fun switch(key: String, default: Boolean, get: () -> Boolean, set: (Boolean) -> Unit) =
            toggle(key, default, get) { set(it); FinderConfig.markDirty() }

        switch("enabled", defaults.enabled, { FinderConfig.settings.enabled }) {
            FinderConfig.settings.enabled = it
            if (!it) Guide.clear()
        }
        action("open") { screen -> open(Minecraft.getInstance(), screen, "") }
        switch("warp_home", defaults.warpHome, { FinderConfig.settings.warpHome }) { FinderConfig.settings.warpHome = it }
        color(
            "color",
            default = defaults.color,
            chroma = true,
            get = { FinderConfig.settings.color },
            set = { FinderConfig.settings.color = it; FinderConfig.markDirty() },
        )
        slider(
            "highlight_seconds",
            min = FinderConfig.SECONDS_MIN,
            max = FinderConfig.SECONDS_MAX,
            step = 10.0,
            default = defaults.highlightSeconds,
            get = { FinderConfig.settings.highlightSeconds },
            set = { FinderConfig.settings.highlightSeconds = it; FinderConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0fs", it) },
        )
        switch("show_line", defaults.showLine, { FinderConfig.settings.showLine }) { FinderConfig.settings.showLine = it }
        switch("highlight_slots", defaults.highlightSlots, { FinderConfig.settings.highlightSlots }) { FinderConfig.settings.highlightSlots = it }
        switch("island", defaults.island, { FinderConfig.settings.island }) { FinderConfig.settings.island = it }
        switch("minions", defaults.minions, { FinderConfig.settings.minions }) { FinderConfig.settings.minions = it }
        switch("storage", defaults.storage, { FinderConfig.settings.storage }) { FinderConfig.settings.storage = it }
        switch("sacks", defaults.sacks, { FinderConfig.settings.sacks }) { FinderConfig.settings.sacks = it }
        switch("vault", defaults.vault, { FinderConfig.settings.vault }) { FinderConfig.settings.vault = it }
        switch("wardrobe", defaults.wardrobe, { FinderConfig.settings.wardrobe }) { FinderConfig.settings.wardrobe = it }
        switch("bags", defaults.bags, { FinderConfig.settings.bags }) { FinderConfig.settings.bags = it }
        switch("carried", defaults.carried, { FinderConfig.settings.carried }) { FinderConfig.settings.carried = it }
        action("forget") { screen -> confirmForget(Minecraft.getInstance(), screen) }
        resetsTo(FinderConfig.handle)
    }

    const val MOST_LABEL: Int = 32
    private const val MOST_SUGGESTED = 20

    /** How many matches to look through for one with a recipe. */
    private const val MOST_ITEMS = 100
}
