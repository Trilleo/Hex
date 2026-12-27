package net.trilleo.repo

/**
 * One way to get an item from other things.
 *
 * @property output the id of what comes out, as [LiveItem.id] spells it.
 * @property count how many come out at once.
 * @property slots what goes in, slot by slot. Nine of them for [Kind.CRAFT], null where the grid stays empty.
 * @property seconds how long it takes, or 0 for at once.
 * @property seller who sells it, for [Kind.SHOP].
 * @property menu the id `/viewrecipe` opens this recipe by, or null when it has none.
 */
class LiveRecipe(
    val kind: Kind,
    val output: String,
    val count: Long,
    val slots: List<Ingredient?>,
    val seconds: Long = 0,
    val seller: String = "",
    val menu: String? = null,
) {
    /** The order is the one they are offered in. */
    enum class Kind(val id: String) {
        CRAFT("craft"), FORGE("forge"), KAT("kat"), TRADE("trade"), SHOP("shop");

        /** Whether it makes the item, rather than being a place to buy it. */
        val makes: Boolean get() = this == CRAFT || this == FORGE || this == KAT

        companion object {
            fun of(id: String): Kind? = entries.firstOrNull { it.id == id }
        }
    }

    /** What goes in, the same item in several slots counted together. */
    val inputs: List<Ingredient> by lazy {
        slots.filterNotNull().groupBy { it.id }.map { (id, same) -> Ingredient(id, same.sumOf { it.amount }) }
    }
}

/** [amount] of the item with this [id], as [LiveItem.id] spells it. */
data class Ingredient(val id: String, val amount: Long) {

    /** Coins, bits and the like, which are paid rather than held as an item. Hex does not know how many there are. */
    val isCurrency: Boolean get() = isCurrency(id)

    companion object {
        const val COINS: String = "SKYBLOCK_COIN"

        private val AMOUNT = Regex("^(.+):(\\d+(?:\\.\\d+)?)$")

        fun isCurrency(id: String): Boolean = id.startsWith("SKYBLOCK_") || id.startsWith("ESSENCE_")

        /** Reads `COAL:32`, `COAL:32.0` and plain `COAL`, or returns null for an empty slot. */
        fun parse(text: String): Ingredient? {
            if (text.isBlank()) return null
            val match = AMOUNT.matchEntire(text) ?: return Ingredient(text, 1)
            val amount = kotlin.math.ceil(match.groupValues[2].toDouble()).toLong()
            return if (amount > 0) Ingredient(match.groupValues[1], amount) else null
        }
    }
}

/** Every recipe there is, by what it makes. */
class RecipeBook(recipes: Collection<LiveRecipe>) {
    private val byOutput: Map<String, List<LiveRecipe>> =
        recipes.groupBy { it.output }.mapValues { (_, same) -> same.sortedBy { it.kind } }

    val size: Int = recipes.size

    /** The ids of everything that comes out of a recipe. */
    val outputs: Set<String> get() = byOutput.keys

    /** The ways to get [id], the ones that make it first. */
    fun of(id: String): List<LiveRecipe> = byOutput[id].orEmpty()

    /**
     * Whether [recipe] takes a storage block apart: a block of coal into coal, out of which blocks of coal are made. That
     * is only worth doing with a block that is already there.
     */
    fun unpacks(recipe: LiveRecipe): Boolean {
        val block = recipe.inputs.singleOrNull() ?: return false
        return block.amount < recipe.count && of(block.id).any { back -> back.inputs.singleOrNull()?.id == recipe.output }
    }

    companion object {
        val EMPTY = RecipeBook(emptyList())
    }
}
