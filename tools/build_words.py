#!/usr/bin/env python3
"""Builds src/main/resources/assets/hex/suggest/words.txt, the dictionary behind chat corrections.

    python3 tools/build_words.py <unpacked scowl folder>

The source is SCOWL 2020.12.07 by Kevin Atkinson (http://wordlist.aspell.net), scowl-2020.12.07.tar.gz. Its licence
asks for its notice to travel with the list, so this also writes words.LICENSE.txt beside it.

SCOWL grades words by how common they are, 10 being the commonest, and that grade is what tells a likely correction
from an unlikely one. The output keeps it: a line "#20" starts the words of grade 20. Two grades are not SCOWL's:

  1   the few hundred words that make up most of what people type, listed below.
  99  words that are recognised and never offered: rare ones, spelling variants, names, and anything rude.
"""
import pathlib
import re
import sys

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/hex/suggest"

DIALECTS = ("english", "american", "british", "british_z", "canadian", "australian")
OFFERED = (10, 20, 35, 40, 50)
KNOWN = OFFERED + (55, 60, 70)
NEVER_OFFERED = 99

# A rare short word hides a slip in a common one ("ot" for "to"), so these have to be commoner to count at all.
SHORT = 4
SHORT_LIMIT = 50

COMMON = """
the be to of and a in that have i it for not on with he as you do at this but his by from they we say her she or an
will my one all would there their what so up out if about who get which go me when make can like time no just him know
take people into year your good some could them see other than then now look only come its over think also back after
use two how our work first well way even new want because any these give day most us is are was were been has had did
does done got am im said went made gone said going getting doing being having making taking coming looking trying
need needs needed help here where why again always never maybe really very much many more less few little lot lots
thing things something anything nothing everything someone anyone everyone nobody please thanks thank sorry yes yeah
okay hello hey hi bye wait stop start play playing played player players game games team party guild friend friends
invite join joined leave left right kill killed boss run runs fast faster slow better best worse worst great nice bad
big small high low free full level levels item items buy buying sell selling sold bought price cheap expensive trade
money coins drop drops dropped pet pets sword armor bow axe pick mine mining fish fishing farm farming dungeon
dungeons island hub warp world server lag chat message say tell told ask asking asked answer question problem wrong
while until before still already around away down off under without through same different sure probably actually
almost enough too tomorrow today yesterday tonight soon later early late long short old next last every each both
hour hours minute minutes second seconds week month night morning wanna gonna gotta should must might may dont cant
don't can't won't didn't doesn't isn't wasn't couldn't wouldn't shouldn't haven't i'm i've i'll i'd you're you've
you'll they're we're it's that's there's what's who's let's he's she's let put keep find found lose lost win won
""".split()

RUDE = re.compile(
    r"^(?:\w*fuck\w*|\w*shit\w*|bitch\w*|\w*cunt\w*|cocks?|cocksuck\w*|dicks?|dickhead\w*|puss(?:y|ies)|whor\w*|slut\w*"
    r"|nigg\w*|negro\w*|fag\w*|dyke\w*|kike\w*|spic|spics|chink\w*|gook\w*|wetback\w*|coon|coons|tits?|titt\w*|boob\w*"
    r"|penis\w*|vagina\w*|dildo\w*|porn\w*|rap(?:e|ed|es|ist|ists|ing)|wank\w*|twats?|bastard\w*|ass|asses|asshole\w*"
    r"|arse\w*|cum|cums|jizz\w*|semen|sex\w*|orgasm\w*|retard\w*|tard|tards|spastic\w*|nazi\w*|suicid\w*|incest\w*"
    r"|pedophil\w*|paedophil\w*|masturbat\w*|erotic\w*|anal|anus\w*|pubic|scrot\w*|testic\w*|clit\w*|hooker\w*)$"
)


def read(folder: pathlib.Path):
    levels = {}

    def add(word, level):
        word = word.strip().lower()
        # A plain possessive is a rule and not a word; see Speller.
        if not re.fullmatch(r"[a-z][a-z']*", word) or word.endswith("'s"):
            return
        if len(word) == 1 and word not in "ai":
            return
        if len(word) <= SHORT and level > SHORT_LIMIT and level != NEVER_OFFERED:
            return
        if level not in OFFERED or RUDE.match(word):
            level = NEVER_OFFERED
        levels[word] = min(level, levels.get(word, NEVER_OFFERED))

    for path in sorted(folder.glob("final/*")):
        name, _, level = path.name.rpartition(".")
        level = int(level)
        if level not in KNOWN:
            continue
        dialect, _, kind = name.rpartition("-")
        words = path.read_text("iso-8859-1").splitlines()
        if kind in ("words", "contractions") and dialect in DIALECTS:
            for word in words:
                add(word, level)
        elif kind in ("words", "contractions", "upper", "proper") or name.endswith("proper-names"):
            # Variant spellings and names: right as they are, and not what anyone else meant.
            for word in words:
                if len(word) > SHORT or level <= SHORT_LIMIT:
                    add(word, NEVER_OFFERED)

    # The handful of contractions that end in 's, which the possessive rule above threw out.
    for word in COMMON:
        levels[word] = 1
    # Casual forms are the player's business and never what a correction should produce.
    for word in ("dont", "cant", "im", "wanna", "gonna", "gotta"):
        levels[word] = NEVER_OFFERED
    return levels


def main():
    folder = pathlib.Path(sys.argv[1])
    levels = read(folder)
    lines = [
        "// Generated by tools/build_words.py from SCOWL 2020.12.07. Do not edit; see words.LICENSE.txt.",
    ]
    for level in sorted(set(levels.values())):
        lines.append(f"#{level}")
        lines += sorted(word for word, at in levels.items() if at == level)
    OUT.joinpath("words.txt").write_text("\n".join(lines) + "\n", "utf-8", newline="\n")
    notice = folder.joinpath("Copyright").read_text("iso-8859-1")
    OUT.joinpath("words.LICENSE.txt").write_text(
        "words.txt is derived from SCOWL (Spell Checker Oriented Word Lists), version 2020.12.07,\n"
        "http://wordlist.aspell.net. Its notice follows.\n\n" + notice, "utf-8", newline="\n")
    print(len(levels), "words", {at: sum(1 for v in levels.values() if v == at) for at in sorted(set(levels.values()))})


main()
