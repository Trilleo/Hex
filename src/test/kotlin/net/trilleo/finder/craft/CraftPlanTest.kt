package net.trilleo.finder.craft

import net.trilleo.finder.craft.CraftNode.State
import net.trilleo.finder.model.*
import net.trilleo.repo.Ingredient
import net.trilleo.repo.LiveRecipe
import net.trilleo.repo.RecipeBook
import net.trilleo.skyblock.item.Upgrades
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What a craft takes, given what is in which chest. */
class CraftPlanTest {
    private val inventory = PlaceKey(PlaceKind.INVENTORY)
    private val sack = PlaceKey(PlaceKind.SACK, name = "Mining Sack")
    private val chest = PlaceKey(PlaceKind.CHEST, pos = BlockSpot(1, 70, 1))

    private fun recipe(output: String, vararg inputs: Pair<String, Long>, count: Long = 1, kind: LiveRecipe.Kind = LiveRecipe.Kind.CRAFT) =
        LiveRecipe(kind, output, count, inputs.map { (id, amount) -> Ingredient(id, amount) })

    private val book = RecipeBook(
        listOf(
            recipe("SWORD", "PLATE" to 2, "HANDLE" to 1),
            recipe("PLATE", "INGOT" to 160, "SKYBLOCK_COIN" to 1000, kind = LiveRecipe.Kind.FORGE),
            recipe("HANDLE", "INGOT" to 5, "STICK" to 2),
            recipe("STICK", "PLANK" to 2, count = 4),
            recipe("INGOT", "BLOCK" to 1, count = 9),
            recipe("BLOCK", "INGOT" to 9),
            recipe("BLADE", "SWORD" to 1, "STICK" to 1),
            recipe("COAL_LUMP", "COAL" to 160),
            recipe("COAL_LUMP", "COAL_BLOCK" to 160, count = 9),
            recipe("COAL", "SKYBLOCK_COIN" to 4, kind = LiveRecipe.Kind.SHOP),
            recipe("BEE;1", "BEE;0" to 1, "SKYBLOCK_COIN" to 100, kind = LiveRecipe.Kind.KAT),
        ),
    )

    private class Thing(val place: PlaceKey, val id: String, val count: Int, val upgrades: Upgrades = Upgrades.NONE)

    private fun stock(vararg things: Thing): Stock {
        val places = things.groupBy { it.place }.map { (place, there) ->
            StoredPlace(place, there.mapIndexed { i, it -> StoredItem(ItemFace(it.id, it.id, upgrades = it.upgrades), i, it.count) }, 0)
        }
        return Stock(FinderIndex(places, emptySet()) { "" }.byType)
    }

    private fun plan(type: String, amount: Long, vararg things: Thing, choices: Map<String, Int> = emptyMap()) =
        CraftPlan(book, stock(*things), type, amount, choices)

    private fun CraftPlan.part(path: String): CraftNode = nodes.single { it.path == path }

    private fun List<Lack>.amounts(): Map<String, Long> = associate { it.type to it.amount }

    @Test
    fun `without anything it comes down to the raw materials`() {
        val plan = plan("SWORD", 1)
        assertEquals(mapOf("INGOT" to 325L, "PLANK" to 2L), plan.missing.amounts())
        assertEquals(mapOf("SKYBLOCK_COIN" to 2000L), plan.costs.amounts())
        assertEquals(State.MISSING, plan.part("SWORD>PLATE").state)
        assertFalse(plan.ready)
    }

    @Test
    fun `what is there is used, and used once`() {
        val plan = plan("SWORD", 1, Thing(sack, "INGOT", 200), Thing(chest, "PLATE", 1), Thing(inventory, "STICK", 1))
        // One plate is there, the other takes 160 ingots, and the handle the remaining 5.
        assertEquals(State.HELD, plan.part("SWORD>HANDLE>INGOT").state)
        assertEquals(160, plan.part("SWORD>PLATE>INGOT").have)
        assertEquals(mapOf("PLANK" to 2L), plan.missing.amounts())
        assertEquals(mapOf("PLATE" to 1L, "INGOT" to 165L, "STICK" to 1L), plan.gathered.associate { it.type to it.count })

        val short = plan("SWORD", 1, Thing(sack, "INGOT", 163))
        assertEquals(mapOf("INGOT" to 162L, "PLANK" to 2L), short.missing.amounts())
    }

    @Test
    fun `what one craft leaves over serves the next`() {
        // Four sticks come out at once. The handle takes two and the blade one.
        val plan = plan("BLADE", 1, Thing(chest, "PLANK", 2), Thing(chest, "PLATE", 2), Thing(chest, "INGOT", 5))
        assertEquals(emptyMap<String, Long>(), plan.missing.amounts())
        assertEquals(2, plan.part("BLADE>SWORD>HANDLE>STICK").spare)
        assertEquals(State.HELD, plan.part("BLADE>SWORD>HANDLE>STICK").state)
        assertEquals(State.CRAFTABLE, plan.part("BLADE>STICK").state)
    }

    @Test
    fun `a block is only taken apart when there is one`() {
        assertEquals(mapOf("INGOT" to 9L), plan("BLOCK", 1).missing.amounts())
        val handle = plan("HANDLE", 1, Thing(chest, "BLOCK", 1), Thing(chest, "STICK", 2))
        assertEquals(State.CRAFTABLE, handle.part("HANDLE>INGOT").state)
        assertEquals(emptyMap<String, Long>(), handle.missing.amounts())
        val plate = plan("PLATE", 1, Thing(chest, "BLOCK", 2))
        assertEquals(mapOf("INGOT" to 142L), plate.missing.amounts())
        assertEquals(2, plate.part("PLATE>INGOT").crafts)
        assertEquals(listOf("INGOT"), listOf("STICK", "INGOT", "BLOCK", "COAL_LUMP").filter { type -> book.of(type).any(book::unpacks) })
    }

    @Test
    fun `the recipe the player has everything for goes first, and the one they picked before that`() {
        val blocks = Thing(chest, "COAL_BLOCK", 160)
        val below = RecipeBook(listOf(recipe("FUEL", "COAL_LUMP" to 2)) + book.of("COAL_LUMP"))
        fun used(choices: Map<String, Int> = emptyMap(), vararg things: Thing) =
            CraftPlan(below, stock(*things), "FUEL", 1, choices).part("FUEL>COAL_LUMP").recipe!!.inputs.single().id
        assertEquals("COAL", used())
        assertEquals("COAL_BLOCK", used(emptyMap(), blocks))
        assertEquals("COAL", used(mapOf("COAL_LUMP" to 0), blocks))
        assertEquals("COAL_BLOCK", plan("COAL_LUMP", 1, choices = mapOf("COAL_LUMP" to 1)).root.recipe!!.inputs.single().id)
    }

    @Test
    fun `the item itself is not used to make another`() {
        val plan = plan("STICK", 8, Thing(inventory, "STICK", 64), Thing(inventory, "PLANK", 4))
        assertEquals(2, plan.root.crafts)
        assertTrue(plan.ready)
        assertTrue(plan.inReach)
        assertEquals(setOf("PLANK"), plan.gathered.map { it.type }.toSet())
        assertFalse(plan("STICK", 8, Thing(chest, "PLANK", 4)).inReach, "Supercraft doesn't look into chests")
    }

    @Test
    fun `an item is bought only when nothing makes it`() {
        assertEquals(mapOf("COAL" to 160L), plan("COAL_LUMP", 1).missing.amounts())
        assertEquals(LiveRecipe.Kind.SHOP, plan("COAL", 1).root.recipe!!.kind)
        assertEquals(mapOf("SKYBLOCK_COIN" to 4L), plan("COAL", 1).costs.amounts())
        val unknown = plan("NOTHING", 3)
        assertNull(unknown.root.recipe)
        assertTrue(unknown.nodes.isEmpty())
        assertFalse(unknown.ready)
    }

    @Test
    fun `the plainest copy is used up first`() {
        val starred = Thing(inventory, "SWORD", 1, Upgrades("heroic", stars = 5))
        val plain = Thing(chest, "SWORD", 1)
        val stick = Thing(inventory, "STICK", 1)

        val both = plan("BLADE", 1, starred, plain, stick).part("BLADE>SWORD")
        assertEquals(chest, both.shares.single().found.place.key)
        assertEquals(CraftNode.Caution.RANDOM, both.caution)

        val one = plan("BLADE", 1, starred, stick)
        assertEquals(CraftNode.Caution.UPGRADED, one.part("BLADE>SWORD").caution)
        assertTrue(one.ready, "it is still a sword")
        assertEquals(CraftNode.Caution.NONE, plan("BLADE", 1, plain, stick).part("BLADE>SWORD").caution)
        assertEquals(CraftNode.Caution.NONE, plan("BEE;1", 1, Thing(inventory, "BEE;0", 1, Upgrades(trained = true))).part("BEE;1>BEE;0").caution)
    }

    @Test
    fun `a stack is taken from where it is easiest to get`() {
        val plan = plan("COAL_LUMP", 1, Thing(chest, "COAL", 100), Thing(sack, "COAL", 100), Thing(inventory, "COAL", 10))
        assertEquals(listOf(inventory to 10L, sack to 100L, chest to 50L), plan.nodes.single().shares.map { it.found.place.key to it.count })
    }

    @Test
    fun `recipes that go in circles or never end are cut off`() {
        val circle = RecipeBook(listOf(recipe("A", "B" to 1), recipe("B", "C" to 1), recipe("C", "A" to 1)))
        assertEquals(mapOf("C" to 1L), CraftPlan(circle, stock(), "A", 1).missing.amounts())
        val wide = RecipeBook((0 until 12).map { i -> recipe("L$i", *(0 until 3).map { "L${i + 1}" to 1L }.toTypedArray(), "X$i" to 1) } +
                (0 until 12).map { i -> LiveRecipe(LiveRecipe.Kind.CRAFT, "W$i", 1, (0 until 9).map { Ingredient("W${i + 1}", 1) }) })
        assertTrue(CraftPlan(wide, stock(), "L0", 1).missing.isNotEmpty())
    }

    @Test
    fun `amounts are written short enough for a slot`() {
        assertEquals(listOf("1", "999", "1k", "1.2k", "25k", "400M", "1.5B"), listOf(1L, 999, 1000, 1280, 25_600, 400_000_000, 1_500_000_000).map(CraftNames::brief))
    }
}
