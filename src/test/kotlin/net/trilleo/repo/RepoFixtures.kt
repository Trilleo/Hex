package net.trilleo.repo

/**
 * Small hand-made repositories of the same shape as the real ones, for the tests of everything built on them.
 *
 * [RepoParser] takes a list much shorter than the real one for a broken file, so these are padded to pass.
 */
object RepoFixtures {
    const val COMMIT = "0123456789abcdef0123456789abcdef01234567"

    fun json(text: String): ByteArray = text.trimIndent().toByteArray()

    private val moreIslands = (1..12).joinToString("") { """, "PAD_$it": {"name": "Pad ${'a' + it}", "api_name": "pad_$it"}""" }
    private val moreWarps = (1..30).joinToString("") { """, "pad$it"""" }

    val skyhanni = mapOf(
        RepoSource.ISLANDS to json(
            """{"islands": {
              "HUB": {"name": "Hub", "api_name": "hub"},
              "GOLD_MINES": {"name": "Golemforge", "api_name": "mining_1"},
              "DWARVEN_MINES": {"name": "Dwarven Mines", "api_name": "mining_3"},
              "CRYSTAL_HOLLOWS": {"name": "Crystal Hollows", "api_name": "crystal_hollows"},
              "SAFARI": {"name": "Critter Safari", "api_name": "safari"},
              "SPIDER_DEN": {"name": "Spider's Den", "api_name": "combat_1"},
              "GARDEN_GUEST": {"name": "Garden Guest"},
              "NONE": {"name": ""}$moreIslands
            }}""",
        ),
        RepoSource.WARPS to json(
            """{
              "warpCommands": ["hub", "village", "gold", "golemforge", "mines", "forge", "safari", "Nest", "not a warp"$moreWarps],
              "warpLocation": {
                "HUB": {"island": "HUB", "commands": ["hub", "village"]},
                "GOLEMFORGE": {"island": "GOLD_MINES", "commands": ["gold", "golemforge"]},
                "FORGE": {"island": "DWARVEN_MINES", "commands": ["forge", "warpforge"]},
                "NUCLEUS": {"island": "CRYSTAL_HOLLOWS", "commands": ["crystal_nucleus"]}
              }
            }""",
        ),
        "constants/island_graphs/HUB.json" to json("""{"areas": ["Village", "Graveyard", "bad, name"], "small": ["Bank"]}"""),
        "constants/island_graphs/DWARVEN_MINES.json" to json("""{"areas": ["Royal Mines", "The Forge"], "small": []}"""),
        "constants/island_graphs/GLACITE_TUNNELS.json" to json("""{"areas": ["Glacite Tunnels", "Royal Mines"], "small": []}"""),
        "constants/island_graphs/SAFARI.json" to json("not json"),
    )

    private fun item(id: String, name: String, type: String, extra: String = "") =
        "items/$id.json" to json("""{"id": "$id", "name": "$name", "type": "$type"$extra}""")

    val neu = mapOf(
        item("HYPERION", "Hyperion", "LEGENDARY DUNGEON SWORD", """, "wiki": "https://wiki.hypixel.net/Hyperion", "crafted": true"""),
        item("WISE_WITHER_CHESTPLATE", "Storm's Chestplate", "LEGENDARY DUNGEON CHESTPLATE"),
        item("ASPECT_OF_THE_VOID", "Aspect of the Void", "EPIC SWORD", """, "crafted": true"""),
        item("TREECAPITATOR_AXE", "Treecapitator", "EPIC AXE", """, "wiki": "https://example.com/phishing""""),
        item("GOLDEN_DRAGON;4", "[Lvl {LVL}] Golden Dragon", "LEGENDARY PET", """, "crafted": true"""),
        item("ROUGH_RUBY_GEM", " Rough Ruby Gemstone", "COMMON GEMSTONE"),
        item("COAL", "Coal", "COMMON"),
        item("ODD_THING", "Odd Thing", "Right-click to use"),
        item("ZOMBIE_MONSTER", "Bladesoul Fan (Rift NPC)", ""),
        "items/BROKEN.json" to json("{}"),
        "items/WORSE.json" to json("not json"),
        RepoSource.NEU_ISLANDS to json(
            """{
              "area_names": {"hub": "Hub", "mining_3": "Dwarven Mines", "mineshaft": "Glacite Mineshafts",
                "a": "Aa", "b": "Bb", "c": "Cc", "d": "Dd", "e": "Ee", "f": "Ff", "g": "Gg"},
              "island_warps": [
                {"warp": "mines", "aliases": ["dmines"], "mode": "mining_3"},
                {"warp": "hub", "aliases": [], "mode": "hub"}
                ${(1..20).joinToString("") { """, {"warp": "pad$it", "mode": "hub"}""" }}
              ]
            }""",
        ),
        RepoSource.SACKS to json(
            """{"sacks": {
              "Mining": {"item": "MINING_SACK", "contents": ["COAL", "INK_SACK-4", "lower case", "COAL"]},
              "Pad": {"contents": [${(1..120).joinToString { "\"PAD_$it\"" }}]}
            }}""",
        ),
        RepoSource.SHARDS to json(
            """{"attributes": [
              {"bazaarName": "SHARD_SUN_FISH", "displayName": "Sun Fish", "abilityName": "Starborn"},
              {"bazaarName": "SHARD_STARBORN", "displayName": "Starborn", "abilityName": "Echo of Echoes"},
              {"bazaarName": "../../etc", "displayName": "Trick", "abilityName": "Trick"}
              ${(1..60).joinToString("") { """, {"bazaarName": "SHARD_PAD_$it", "displayName": "Pad $it", "abilityName": "Pads $it"}""" }}
            ]}""",
        ),
        RepoSource.BESTIARY to json(
            """{"hub": {"name": "Hub", "mobs": [{"name": "§aCrypt Ghoul"}]},
                "fishing": {"lava": {"mobs": [{"name": "§cLord Jawbus"}, ${(1..60).joinToString { """{"name": "Pad Mob $it"}""" }}]}}}""",
        ),
        RepoSource.CONTACTS to json("""{"Kat": {}, "Queen Mismyla": {"callNames": ["mismyla"]}, "Wool Weaver": {}}"""),
        "mining/blocks/mithril.json" to json(
            """{"name": "§9Mithril", "blocks189": [
              {"itemId": "minecraft:gray_wool", "onlyIn": ["mining_3", "mineshaft"]},
              {"itemId": "minecraft:prismarine", "onlyIn": ["mining_3", "mineshaft", "crystal_hollows"]},
              {"itemId": "../../nonsense", "onlyIn": ["mining_3"]}
            ]}""",
        ),
        "mining/blocks/gemstones/peridot.json" to json(
            """{"name": "§aPeridot Gemstone", "blocks189": [
              {"itemId": "minecraft:green_stained_glass", "onlyIn": ["mining_3"]},
              {"itemId": "minecraft:green_stained_glass_pane", "onlyIn": ["mining_3"]}
            ]}""",
        ),
        "mining/blocks/ores/split.json" to json(
            """{"name": "Split", "blocks189": [
              {"itemId": "minecraft:stone", "onlyIn": ["hub"]},
              {"itemId": "minecraft:dirt", "onlyIn": ["mining_3"]},
              {"itemId": "minecraft:sand", "onlyIn": ["mining_3"]}
            ]}""",
        ),
        "mining/blocks/nowhere.json" to json(
            """{"name": "Nowhere", "blocks189": [{"itemId": "minecraft:stone", "onlyIn": ["unheard_of"]}]}""",
        ),
    )

    fun snapshot(files: Map<String, ByteArray>) = RepoSnapshot(COMMIT, files)

    val both = mapOf(RepoSource.SKYHANNI to snapshot(skyhanni), RepoSource.NEU to snapshot(neu))

    val data: SkyblockData = RepoParser.parse(both)
}
