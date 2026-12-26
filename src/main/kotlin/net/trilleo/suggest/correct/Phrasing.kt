package net.trilleo.suggest.correct

import net.trilleo.suggest.correct.Phrasing.CASUAL

/**
 * Finds the wrong word where every word is spelled right: `your welcome`, `could of`, `more then that`.
 *
 * Each rule looks at a word and its neighbours and fires only where the words around it leave one reading. That is why
 * they are lists of neighbours rather than anything cleverer: `their` before `is` is always wrong, `your` before
 * `island` never is, and `your` before `right` could be either, so no rule mentions it. A mistake missed costs nothing,
 * and a right word called wrong costs the player's trust in every other correction.
 *
 * Neighbours never reach across punctuation; see [Sentence.at].
 */
internal object Phrasing {

    /**
     * @param speller tells which words are real, for the rules about sounds rather than about particular words.
     * @param casual whether to put in the apostrophes and capitals people leave out on purpose as well. See [CASUAL].
     * @param upTo how many words are finished.
     * @param settled whether the player has stopped typing. Until then a rule that turns on what comes next waits for
     *   it, or `their is` would be a mistake for as long as it takes to finish typing `their island`.
     */
    fun check(sentence: Sentence, speller: Speller, casual: Boolean, upTo: Int, settled: Boolean): List<Edit> {
        val edits = ArrayList<Edit>()
        for (i in 0 until upTo) {
            if (!sentence.words[i].plain) continue
            val at = Place(sentence, i, if (settled) Int.MAX_VALUE else upTo)
            val edit = at.doubled() ?: at.wrongWord() ?: at.article(speller) ?: if (casual) at.casual() else null
            if (edit != null && !at.early) edits += edit
        }
        return edits
    }

    /** Word [i] of a sentence, and what is around it, of which everything from [unwritten] on is still to come. */
    private class Place(private val sentence: Sentence, private val i: Int, private val unwritten: Int) {
        val word = sentence.at(i, i)

        /** Whether something was asked of this place that only the rest of the sentence can answer. */
        var early = false
            private set

        fun at(by: Int): String {
            if (i + by >= unwritten && sentence.reaches(i + by, i)) early = true
            return sentence.at(i + by, i)
        }

        /** Replaces this word, or this one and the [more] after it. */
        fun put(text: String, more: Int = 0): Edit {
            val first = sentence.words[i]
            return Edit(first.start, sentence.words[i + more].end, Speller.capitals(first.text, text), Mistake.GRAMMAR)
        }

        /** Whether the word starts a sentence, or a new thought in one. */
        fun opens(): Boolean = at(-1).isEmpty() || at(-1) in JOINERS

        // ---- the same word twice -----------------------------------------------------------------------

        fun doubled(): Edit? {
            if (word !in NEVER_TWICE || at(-1) != word) return null
            val before = sentence.words[i - 1]
            return Edit(before.end, sentence.words[i].end, "", Mistake.GRAMMAR)
        }

        // ---- one word for another ----------------------------------------------------------------------

        fun wrongWord(): Edit? = when (word) {
            "of" -> put("have").takeIf { at(-1) in MODALS && at(-2) != "the" && at(1) != "course" && at(1) != "the" }

            "your" -> when {
                at(1) == "very" && at(2) == "own" -> null
                at(1) == "welcome" && at(2) in AFTER_WELCOME && at(-1) != "for" -> put("you're")
                at(1) in NOT_OWNED -> put("you're")
                (at(1) == "supposed" || at(1) == "allowed") && at(2) == "to" -> put("you're")
                else -> null
            }

            "you're" -> put("your").takeIf { at(1) in OWNED }

            "it's" -> put("its").takeIf { at(1) == "own" }

            "their" -> when {
                at(1) in THERE_IS -> put("there")
                at(-1) == "over" && at(1).isEmpty() -> put("there")
                at(1) == "gonna" || at(1) == "going" && at(2) == "to" -> put("they're")
                else -> null
            }

            "there" -> when {
                at(1) == "own" -> put("their")
                at(-1) in GOING_THERE || at(3) == "be" -> null
                at(1) == "gonna" || at(1) == "going" && at(2) == "to" -> put("they're")
                else -> null
            }

            "they're" -> when {
                at(1) == "own" -> put("their")
                at(1) in THERE_IS -> put("there")
                else -> null
            }

            // "2 more then the boss" and "it gets slower then the boss dies" are both right, so a thing to compare with
            // has to be the end of it, and more of something has to be more than something else.
            "then" -> put("than").takeIf {
                at(-1) == "rather" || at(-1) == "other" && at(-2) !in EACH && at(1).isNotEmpty() ||
                        at(-1) in COMPARED && !(at(-1) in AMOUNTS && counted(at(-2))) && when (at(1)) {
                    in COMPARED_WITH -> true
                    in COMPARED_ALONE if at(2).isEmpty() -> true
                    in COMPARED_THING -> at(2).isNotEmpty() && at(2) !in HAPPENS && at(3).isEmpty()
                    else -> false
                }
            }

            "to" -> when {
                at(1) in TOO_MUCH && at(-1) in BEFORE_TOO -> put("too")
                at(1) in TOO_WHAT && at(-1) in BEFORE_TOO && at(2) in AFTER_TOO -> put("too")
                at(-1) == "me" && at(-2).isEmpty() && at(1).isEmpty() -> put("too")
                else -> null
            }

            "loose" -> put("lose").takeIf { at(-1) in BEFORE_VERB && (at(1).isEmpty() || at(1) in OBJECTS) }

            "where" -> put("were").takeIf {
                at(-1) in PLURALS && at(1) !in ASKED && at(-2).let { it.isEmpty() || it in JOINERS }
            }

            "were" -> put("where").takeIf { opens() && (at(1) in ASKED || at(1) == "to") && at(-1) !in CONDITIONS }

            "hear" -> put("here").takeIf { at(-1) in BEFORE_HERE && at(1).isEmpty() }

            "by" -> when {
                at(-1) == "to" && at(-2) in WANTING && at(1) in OBJECTS -> put("buy")
                at(-1) == "i" && at(-2) in setOf("can", "should", "do") && at(1) in OBJECTS -> put("buy")
                else -> null
            }

            "no" -> put("know").takeIf { at(-1) in DO_NOT && at(1).let { it.isEmpty() || it in QUESTIONS } }

            "know" -> put("now").takeIf { at(-1) == "right" && at(-2) !in setOf("you", "the", "they") && at(1).isEmpty() }

            "brake" -> put("break").takeIf { at(-1) in BEFORE_VERB && at(1) in OBJECTS }

            "sell" -> put("sale").takeIf { at(-1) == "for" && at(1).isEmpty() }

            "advise" -> put("advice").takeIf { at(-1) in setOf("any", "good", "bad", "need", "for") }

            // A question word before it turns the sentence round: "what do i use to farm" is right.
            "use" -> put("used").takeIf { at(1) == "to" && at(-1) in SUBJECTS && at(-2).isEmpty() }

            "suppose" -> put("supposed").takeIf { at(1) == "to" && at(-1) in BEING }

            "have" -> put("has").takeIf {
                at(-1) in setOf("he", "she") && at(-2).let { it.isEmpty() || it in JOINERS }
            }

            in PLAIN_FORMS if at(-1) == "didn't" || at(-1) == "didnt" -> put(PLAIN_FORMS.getValue(word))

            "went" -> put("gone").takeIf { at(-1) in setOf("have", "has", "haven't", "hasn't", "i've", "you've") }

            else -> null
        }

        /** Whether [before] makes `more` a number of something: `one more`, `2 more`, `a few more`. */
        private fun counted(before: String): Boolean = before in COUNTS || before.any { it.isDigit() }

        // ---- a and an ----------------------------------------------------------------------------------

        /** Goes by the sound of the next word, so only for words that are surely words. */
        fun article(speller: Speller): Edit? {
            if (word != "a" && word != "an") return null
            val next = at(1)
            if (next.length < 3 || sentence.words[i + 1].let { !it.plain || it.styled }) return null
            if ((speller.level(next) ?: return null) >= WordList.NEVER_OFFERED) return null
            // "An historic" is somebody's idea of right.
            if (word == "an" && next[0] == 'h') return null
            val vowel = when {
                SILENT_H.any { next.startsWith(it) } || NOT_UNI.any { next.startsWith(it) } -> true
                SOUNDS_LIKE_YOU.any { next.startsWith(it) } || next.startsWith("one") || next.startsWith("once") -> false
                else -> next[0] in "aeiou"
            }
            return when {
                // "A" can be a grade, and "an" short for "and". What follows an article is never one of the little words.
                next in LITTLE -> null
                word == "a" && vowel -> put("an")
                word == "an" && !vowel -> put("a")
                else -> null
            }
        }

        // ---- what people leave out on purpose ----------------------------------------------------------

        fun casual(): Edit? = when {
            word == "i" && sentence.words[i].text == "i" -> Edit(sentence.words[i].start, sentence.words[i].end, "I", Mistake.GRAMMAR)
            word.startsWith("i'") && sentence.words[i].text.startsWith("i") -> put(word.replaceFirstChar { 'I' })
            word == "its" && at(1) in NOT_OWNED -> put("it's")
            word == "lets" && at(1) in setOf("go", "do", "get", "see", "play", "try", "start", "not") && opens() -> put("let's")
            else -> CASUAL[word]?.let { put(it) }
        }
    }

    private fun words(text: String): Set<String> = text.trim().split(Regex("\\s+")).toHashSet()

    /**
     * Words that never follow themselves, not even with the punctuation left out: `i got it it was easy` and `log in in
     * a minute` are fine, so neither is here.
     */
    private val NEVER_TWICE = words("the a an my your to of and with if")

    private val JOINERS = words("and but because bc cuz coz if when so or that while since then")

    private val MODALS = words(
        "could should would must might couldn't shouldn't wouldn't couldnt shouldnt wouldnt",
    )

    /** What follows `you're` and never `your`. */
    private val NOT_OWNED = words(
        "a an the not so too very gonna already just really always never still probably also going trying getting " +
                "kidding joking lying",
    )

    private val AFTER_WELCOME = setOf("", "to", "for", "bro", "man", "dude", "mate", "lol", "and")

    /** What follows `your` and never `you're`. */
    private val OWNED = words("own turn island profile inventory pet pets armor weapon sword account")

    private val THERE_IS = words("is are was were isn't aren't wasn't weren't isnt arent wasnt werent")

    private val GOING_THERE = words("is are was from get getting out over up down in")

    private val COMPARED = words(
        "more less better worse faster slower cheaper bigger smaller higher lower stronger weaker easier harder " +
                "older newer longer shorter greater fewer earlier",
    )

    /** The ones that can also say how many, or for how long. */
    private val AMOUNTS = words("more less fewer longer")
    private val COUNTS = words("one two three four five six ten few couple some any bit little the each wait")
    private val EACH = words("the each every this that my your his her")

    /** What nothing can start with after `then`, so that it was `than` whatever comes after. */
    private val COMPARED_WITH = words("me him us them before ever usual normal expected nothing yours hers ours theirs")

    /** And what can, unless it is the last word. */
    private val COMPARED_ALONE = words("this that these those his mine most all anything everything everyone")

    /** After `then this` or `then that`, the beginning of what happens next. */
    private val HAPPENS = words("is was happens happened goes dies works will can")

    /** What a thing starts with, when that is all there is left of the sentence. */
    private val COMPARED_THING = words("the a an my your his her our their this that any most")

    private val BEFORE_TOO = words("way far is are was were it's its that's thats im i'm you're ur be been got getting still")

    private val TOO_MUCH = words("much many")

    private val TOO_WHAT = words(
        "expensive slow fast late early hard easy bad good low high big small long short lazy poor weak strong risky " +
                "laggy tired busy cheap broke",
    )

    /** What may come after `too slow`. Anything else, as in `the plan is to slow the boss`, and it was a verb after all. */
    private val AFTER_TOO = words("for rn now lol bro man tho though atm to and but so") + ""

    private val BEFORE_VERB = words("to will i'll you'll we'll they'll gonna don't dont can can't cant could would might didn't didnt won't wont")

    private val OBJECTS = words("the a an my your his her our their it this that these those all any some every everything money coins one more")

    private val PLURALS = words("we you they")

    private val ASKED = words("is are can do did does was should")

    /** After these, `were` is the subjunctive: `as if were`. */
    private val CONDITIONS = words("if that while since then or")

    private val BEFORE_HERE = words("come over right im i'm am stay stand get")

    private val WANTING = words("want wants wanted need needs going trying where how tryna looking")

    private val DO_NOT = words("don't dont didn't didnt doesn't doesnt")

    private val QUESTIONS = words("what how why where if who when which")

    private val SUBJECTS = words("i we you they he she it")

    private val BEING = words("is are was were im i'm you're youre we're they're not be am")

    /** The form that follows `did not`, for the past forms people put there. */
    private val PLAIN_FORMS = mapOf(
        "went" to "go", "got" to "get", "saw" to "see", "had" to "have", "bought" to "buy", "lost" to "lose",
        "knew" to "know", "took" to "take", "came" to "come", "gave" to "give", "made" to "make", "told" to "tell",
        "sold" to "sell", "died" to "die", "dropped" to "drop", "worked" to "work", "said" to "say",
    )

    private val SILENT_H = listOf("hour", "honest", "honor", "honour", "heir")
    private val SOUNDS_LIKE_YOU = listOf("uni", "use", "usu", "usa", "usi", "eu", "ewe", "ubi", "uti", "uto", "ura")

    /** Where `uni` is not the one in `unit`: `unintended`, `unimportant`, `unidentified`. */
    private val NOT_UNI = listOf("unin", "unim", "unid")

    private val LITTLE = words(
        "and are any all one our out off its isn't aren't his her him has had for but the was you your we they them then " +
                "there that this these those with what when where who how not she",
    )

    /**
     * What is left out for speed rather than by mistake. Only put back when the player asks for it, because `dont` in
     * a party chat is not wrong in any way that matters to anybody.
     */
    private val CASUAL = mapOf(
        "dont" to "don't", "doesnt" to "doesn't", "didnt" to "didn't", "cant" to "can't", "wont" to "won't",
        "isnt" to "isn't", "arent" to "aren't", "wasnt" to "wasn't", "werent" to "weren't", "hasnt" to "hasn't",
        "havent" to "haven't", "hadnt" to "hadn't", "couldnt" to "couldn't", "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't", "aint" to "ain't", "im" to "I'm", "ive" to "I've", "youre" to "you're",
        "youve" to "you've", "youll" to "you'll", "theyre" to "they're", "theyve" to "they've", "thats" to "that's",
        "whats" to "what's", "wheres" to "where's", "theres" to "there's", "whos" to "who's", "hes" to "he's",
        "shes" to "she's",
    )
}
