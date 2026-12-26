# Feral Gear data attribution

Feral Gear source code is copyright 2026 feralenterprises under the BSD 2-Clause licence.

Equipment and monster data are adapted from the Old School RuneScape Wiki and its contributors. The supplied source snapshots identify these data as CC BY-NC-SA 3.0. This attribution and the same licence apply to the adapted Wiki tables. Preserve the attribution, non-commercial terms and share-alike terms when redistributing those data.

- Wiki and copyright information — https://oldschool.runescape.wiki/w/RuneScape:Copyrights
- CC BY-NC-SA 3.0 — https://creativecommons.org/licenses/by-nc-sa/3.0/
- Full terms — https://creativecommons.org/licenses/by-nc-sa/3.0/legalcode

## Sources and changes

- gear.tsv derives from the October 21, 2026 equipment snapshot in wiki-gamedata.json.gz. The source dataset used the Wiki item and bonus infoboxes, item pages, game cache requirements and corrections. The adaptation groups equivalent IDs, filters equipment, selects combat fields, retains five defence bonuses and their sum, retains supported attack styles and ammunition, and adds selected quest checks.
- encounters.tsv derives from the October 23, 2026 Wiki monster infobox snapshot in wiki-monsters.json.gz. Profiles select representative forms and combat fields. The Hitpoints column and the Weakness column use the same source: elemental weaknesses from the Wiki DPS calculator monster rows at the revision below. The defence priorities column contains Feral Gear planning priorities informed by attack styles, including approximations for mixed or unknown mechanics. Vardorvis uses opening defence. The styles, supply quantities and checks represent planning defaults. The Wiki item and monster names identify the relevant source pages at https://oldschool.runescape.wiki/.
- switch-targets.tsv uses the Wiki DPS calculator monster rows for Dawn (7852) and Ahrim (1672) at the revision below. The adaptation retains only plan inputs and adds defaults for supplies and checks. See https://oldschool.runescape.wiki/w/Grotesque_Guardians and https://oldschool.runescape.wiki/w/Barrows. Other switch guidance includes https://oldschool.runescape.wiki/w/Zulrah and https://oldschool.runescape.wiki/w/Royal_Titans.
- Tests use numerical outputs from the OSRS Wiki DPS calculator at https://github.com/weirdgloop/osrs-dps-calc/tree/69eb3b45194c34c35a7f6aa976baea4f9b925ac4. No calculator source or third-party executable is bundled.
- Additional test rows cover Wilderness weapons, masks, Salve, and strength-based ranged weapons. The pinned calculator supplies the expected damage and rolls. The Wilderness setting excludes the King Black Dragon lair. The short tips for each boss are written for this plugin and checked against the Wiki's strategy pages. Assignment and access references include https://oldschool.runescape.wiki/w/Slayer_task , https://oldschool.runescape.wiki/w/Araxxor/Strategies , https://oldschool.runescape.wiki/w/Wilderness and https://oldschool.runescape.wiki/w/Shellbane_gryphon .

Old School RuneScape is a trademark of Jagex. The plugin is independent. Item pictures, interface sprites and boss models are read from the player's running client, kept in memory only and not included here.

The panel uses boss portraits and scenes from the Project Raccoon art pack, also used by Feral Activity. looks.tsv holds the colours, scene and effect for each boss and is adapted from that project's environments.json. Its later columns hold the numbers the client uses for the boss, its icons and its standing animation, with its hitpoints, combat level and light. See FERAL-ACTIVITY-LICENSE.txt. The armored raccoon was supplied by the project owner.

The panel uses the RuneScape fonts that come with RuneLite. No font is included here.

## 0.5.0 data additions

- food-checks.tsv contains a planning hit value and a matched NPC form ID from the Project Raccoon wiki-monsters.json.gz snapshot at local revision dacabd2, under the adapted data terms above. Only ordinary forms matched to encounter stats were used. These values do not predict actual damage. The combo food limits follow the Project Raccoon ComboFoodReserve rule at 30295b3.
- Repair examples use the OSRS Wiki tables https://oldschool.runescape.wiki/w/(broken) and https://oldschool.runescape.wiki/w/(mangled) and the Trouver parchment article https://oldschool.runescape.wiki/w/Trouver_parchment . The implementation covers selected unprotected non-ornamented locked items in PvP only.
- ARTWORK.tsv at the project root identifies the individual files and source evidence. Hash matches establish identical bytes only. Resolve asset-specific distribution permissions before release.

## Compact table keys

In gear.tsv each row keeps its own name and base ID. A slot of #ID copies the combat fields of that earlier base item. Blank cells use members-only access, no quest, minimum levels of one (combat zero), zero bonuses, one hand and no ammunition or stances. The five defence columns sum to total defence. Stance names in stances.tsv identify ordered attack patterns shared by weapons.

ARTWORK.tsv uses filenames relative to src/main/resources/feralgear/ except for root (project root) and portraits (portraits/ subdirectory). Source filenames default to the local filename.

- root and owner use the supplied icon.png.
- gear uses Feral-Gear-0.4.0-source.zip under feral-gear/src/main/resources/feralgear/.
- scenes and portraits use Feral-Activity-refresh-tune.zip under trash-panda-activity/src/main/resources/com/feralenterprises/trashpanda/ in the named subdirectory.

Confirm asset-specific rights for every entry before release.
