# Feral Gear 0.10.0 | Windows playtest

Plan gear, switches and supplies from your OSRS bank. You withdraw and equip everything yourself. Feral Gear runs independently of Trash Panda Tracker and makes no runtime network requests.

To play independently, extract this folder and double-click **PLAY-FERAL-GEAR.cmd**. **BUILD-FERAL-GEAR.cmd** runs tests and checks registration without starting the game. The first run downloads Java 11, Gradle 8.10 and RuneLite 1.13.10. Close other clients first. You can also run both plugins in one client from the Duo package.

## Changes in 0.10.0

- **The bag is packed like a real trip.** All 28 slots have a job: tools and keys, runes, spare ammo, the way there and home, boosts, protection, prayer potions, and food in the rest. If slots stay free, the panel says why, such as **Room for loot**.
- **Your rune pouch goes along**, also when it is in the bank. The bar says **Fill your rune pouch** until it holds the right runes, and the tips say how many casts that is. With Wilderness limits on, runes go loose.
- **Click any item to open its Wiki page** in your browser. It works for gear, the bag, pre-pots and the lists with names.
- **Ammo is picked by damage**, with what enchanted bolts really do. Ruby bolts come with a second kind for when the boss gets low, and the tips say when to change.
- **You can pick any style that works on a boss.** Before, Magic was off at bosses like Cerberus and the Demonic Gorillas. Auto still keeps to the styles that suit the boss, and takes another one only when you have nothing for those.
- **No needless switch.** If one set does as much to both, such as magic at Barrows, the second set stays home and the space goes to food. The Kalphite Queen's second form and Dawn now use ranged or magic, whichever does more.
- **Close the tips box** with the cross. **Settings → Tips box** brings it back.
- Small things for one moment of a fight come along when you own them, such as runes for Crumble Undead at Vorkath or a crush weapon for the Hueycoatl's tail.
- Without a super antifire, dragons get an antifire together with a dragonfire shield. Blighted food and potions are used in the Wilderness only. Combination runes, tomes and the Elemental amulet count.
- The damage numbers were checked again with the OSRS Wiki's calculator. See `review/Verification.md`.

## Changes in 0.9.3

- **Ready to go means ready.** Reading or closing a warning no longer settles it. With everything packed the bar turns amber and says, for example, **Packed · 2 checks**. Fireworks wait for the real thing.
- **What is wrong stays in sight.** One line under the bar names it, such as **2 Prayer potions short**, from the moment the plan is made and at every window height. Click it for the whole list. You can go without.
- A Slayer task that could not be read says **Check Slayer task**. No task and another task are said as such. Advice alone never holds a trip back.
- **Change boss** is written on the picture. Clicking anywhere on it still works, and dragging still turns the boss.
- The bar says what a click does, such as **Show 10 missing pieces**, and names the bank tab they are on, **Best in Bank** or **Saved Loadout**. It says so too when the bank is closed or Bank Tags is off.
- **Icons / Names** moved to the Inventory heading.
- In a short window the boss is smaller and empty bag rows are left out. **Pre-Pot** at the bottom edge brings the drinks up while they are out of sight.
- DPS, max hit, accuracy, defence, prayer and speed have their names on them.
- **Red is melee, green is ranged, blue is magic**, and each has its own sign. A tick now means on or packed, a triangle with a number means not enough, two arrows mean the wrong slot and a cross means a slot that should be empty. Zulrah's sets are named by form with the style under it.

## Changes in 0.9.2

- **The login screen looks like the rest of the panel.** It has a boss, empty gear and bag slots and the first steps in the chatbox, and it fills the whole height.
- **Highlight covers both gear sets.** Whatever you are not wearing lights up, melee in red, ranged in green and magic in blue.

## Changes in 0.9.1

- **One row of buttons, under the boss:** Loadout, Saved gear and Settings. The bar at the bottom and the row of bosses are gone.
- **Settings** has everything else: attack style, goal, extras, how many items to switch, and at Wilderness bosses your risk.
- **Click the boss to pick another.** The list starts with your last six. The new boss shows at once and pushes the old one out, and the picture no longer goes dark in between.
- **Each boss remembers its attack style**, also after you log out. The two gear sets have a sword, a bow or a wizard hat on their buttons.
- **Highlighted gear in your inventory has the colour of its style:** red for melee, green for ranged and blue for magic.
- The Master scroll book is on the Pre-Pot shelf.

## Changes in 0.9.0

The panel is made of the game's own pieces now, so it looks and works like a part of RuneScape. Your saves, settings and bank tabs carry over.

- **The boss is really there.** It stands in its lair as the game's own model and moves the way it does in the game. You see its combat level and hitpoints, and it takes a few hits with your real numbers. Drag it to turn it. Click it to choose another boss.
- **Your last six bosses** sit on the game's tab stones, with its own boss icons. Each keeps its stone, also after you log in again. The magnifying glass opens all of them.
- **Gear and bag look the way you know them.** Worn gear has the same places as in the equipment tab, and the bag is the 4 by 7 inventory. A green outline means on or packed, red means missing and yellow means the wrong slot. Gear you switch to lies on stone slots in the bag.
- **What to press.** Under the numbers it says which spell to cast or which attack style to use, with the picture to look for. Point at a number or an item and the same line explains it.
- **The green bar** names the next thing to do and fills up as you withdraw, wear and pack. If there is a warning for this boss it asks you to read that last. There are fireworks when you are ready.
- **The buttons at the bottom say what they are:** Gear, Combat, Save and Settings. Risk joins them at Wilderness bosses.
- **The chatbox** gives the tips for this boss one at a time, with what to check first. Every tip is rewritten in plain words. In a short window a Tips button takes its place.
- **My loadout** shows what you have on now until you save something, with its DPS next to the suggestion. **Save this loadout** keeps it.
- Nothing you click moves the boss, the stones or the buttons. Gear for a Wilderness boss shows up together with the boss.
- Buttons make the game's click at your own sound volume. **Settings → Click sound** turns it off.
- Interface pictures and boss models are read from your own game while it runs. None of them are in the download. Until they arrive, plain stone and the painted portraits stand in.

## Changes in 0.8.0

The panel is new from top to bottom. Your saves, settings and bank tabs carry over.

- **Everything on one screen.** The boss is on top. Your worn gear, its numbers and all 28 bag slots sit together below it. Point at any item and the line in the middle tells you what it is and where it is.
- **Every boss has its own look.** Scenery, colours and a slow effect such as snow, embers or bubbles change with the boss. The old boss leaves, the new one arrives, and only the items that differ are swapped.
- **Switch bosses in one click.** The row under the name holds your last four bosses. The magnifying glass opens every boss as a picture. Type a name, initials or a nickname. A bookmark marks the ones you saved a loadout for.
- **Suggested** and **My loadout** are side by side. My loadout now shows its own DPS and how far it is from the suggestion. Saving takes you to My loadout, and the bank tab follows.
- **The card with the ring** names the one thing to do next and fills up as you withdraw, wear and pack. It turns green when you are ready.
- **Two attack styles** share the same space. Click **Green / red** or **Blue** above the gear to see each set.
- **The bar at the bottom** opens Setup, Tips, Save and Settings over the gear. Risk joins them at Wilderness bosses. Click above the sheet, press Escape or use the × to close it.
- **Setup shows your DPS with each style**, so you can see why one was picked.
- Text and icons stay sharp at any Windows display scale.
- **Settings → Boss effects** turns all movement off. The scenery also rests when you have not pointed at the panel for 40 seconds or the client is in the background.
- Advice about which prayer to use in a fight is gone, because the Plugin Hub does not accept it. **Count damage prayers** in Setup still includes your offensive prayer in the DPS.

## Changes in 0.7.0

The panel is reorganized so it is clear what you are looking at and what to do next.

- **Suggested gear** and **My loadout** sit at the top. The panel and the weapon tab in your bank always show the same one. Each boss remembers your choice and opens on it.
- The gold **NEXT** bar names one thing to do, such as withdrawing gear, putting it on or packing. Click it to open the right tab. It turns green when you are ready.
- The tabs are **Gear**, **Inventory** and **Tips**. Tips puts warnings first, then what to pray against and what to drink before you go.
- **Tune** is now **Edit**, with a label on each group and checkboxes that mean what they say.
- **How to attack** lists the attack, its speed in seconds, your defence and prayer bonus.
- The cog opens Settings in one click. Settings use plain names and say what each one is set to.
- PvP repair notes only show for Wilderness bosses.

## Changes in 0.6.7

- When a fight has a saved loadout, the bank tab shows that loadout: worn gear on the left, switch gear from the bag on the right, and the rest of the bag below. Items that are not in the bank are faded.
- **Bank tab shows** on the Gear and Saved kit screens switches between **Saved gear** and **Best in bank**. The choice is remembered.

## Changes in 0.6.6

- The bank title says **Best in Bank** or **Pre-Pot** instead of an internal tag name.

## Changes in 0.6.5

- Right-click a bank item and choose **Always show in Pre-Pot** to add it to **My Items** at the top of the shelf. Right-click it again and choose **Remove from Pre-Pot** to take it off. The list is saved for each character and holds up to 200 items. Nearby-numbered doses or charges of the same item are added together. The option only edits this list. It sends nothing to the game.
- **Save loadout** is on the Gear screen. It used to be only under Settings.
- A loadout can be saved before RuneLite reports your inventory, which can happen when you log in with an empty one. Only the worn gear is saved then, and an inventory saved earlier is kept.

## Changes in 0.6.4

- Ring of recoil is on the Pre-Pot shelf, first under Special Preparation.

## Changes in 0.6.3

- Magic can be chosen at Vorkath, The Hueycoatl, Alchemical Hydra and King Black Dragon.
- The Dragon hunter wand's 75% accuracy and 40% damage bonus against dragons is included. Before this, the planner used its base stats only.
- The planner compares Wind spells with the element each boss is weak to and packs the matching runes. It uses the highest tier your level and rune stock allow.

## Changes in 0.6.2

Saving now also works in folders that cannot replace a file in one step, such as some network and synced drives. Nothing else changed.

## Changes in 0.6.1

The bank checks how much room it has before adding the two temporary tabs. If Bank Tags replaces a control, Gear removes its own buttons and keeps the new control. The planner, custom loadouts and account file format are unchanged.

## Changes in 0.6.0

- The encounter banner, status strip, tabs and search shortcuts match Feral Activity. Each plugin remembers its own state. Choosing an encounter in Gear leaves your current Activity session alone.
- **Inventory → List → Only what is missing** hides fully packed lines. The number counts incomplete lines, including partial stacks. The filter resets when you change encounters or pages. The full list stays visible when inventory data is unavailable.
- Select the Wilderness warning above the plan to open **Wilderness risk** directly, including for the King Black Dragon route.

## Plan a trip

1. Enable Feral Gear and open the armored raccoon panel. Unlock the full bank on a regular world. Two matching reads complete a scan. While the bank is closed, point at the bar at the top to see when it was last read. Reopen after outside changes. A missing inventory does not block a bank scan or saving worn gear.
2. Click the boss and pick another, or search by name, initials or nickname, such as Bandos, GGs or Thermy. Tab, the arrow keys, Enter and Escape work too. Follow the bar at the top. Point at an item, or use the arrow keys, to see what it is and where it is. A green outline means it is on or packed, red is missing and yellow is in the wrong slot.
3. Enable Bank Tags and its tab strip. Click **Pre-Pot** for the restock shelf and your own added items or **Best in Bank** for the gear in use, switches on the right and supplies below. Click again to close. A filter with no matches leaves the bank alone.
4. **Saved gear** captures equipped items, stack sizes, duplicate items and gaps. There the bag checks exact positions and stack sizes. A yellow outline shows something else is in that slot. Earlier saves without positions still compare totals. Replacing a loadout asks once more. Older loadouts for the same boss are listed on the same page. Try again if items changed during the click.
5. A failed save retries after five seconds of continued play. Wait for the warning to clear before exiting. An unreadable file stays protected.

## How Slayer affects your plan

Feral Gear reads the remaining assignment, monster or specific boss, master and area from the client. It only uses supported matches. The panel stays on your chosen boss when your task changes.

- **On a Slayer task** under Settings is on by itself when your assignment matches the fight under the known rules. Check access separately.
- When there is no current assignment, the eight Slayer bosses open as if you had one, with a warning in Tips. An unrelated or unreadable active assignment does not turn it on. Use the switch under Settings to compare. Your choice lasts for this boss in the current session until the assignment changes or you log out.
- **Tips** explains headgear. Imbued helmets and black masks work for all three standard styles. Regular versions give melee bonuses. The Eclipse atlatl and hunter's spear have separate accuracy and strength checks. Salve and task bonuses compete on undead targets. The engine can choose a different helmet when a Salve build scores better.
- **Wilderness** compares charged bows, chainmaces and sceptres with other eligible gear. Check ether yourself. The King Black Dragon route uses Wilderness limits while its damage estimate uses ordinary combat. Artio and Callisto support magic and ranged.

Check unusual assignments and restricted areas in game. Shared cards with different species, such as the Royal Titans, do not automatically apply a species-specific bonus to both targets. The equipment search compares a limited set of alternatives. It can miss interactions between several upgrades. Check the budget for each item and stack.

## What goes in the bag

- **All 28 slots are filled**, in this order: tools and keys, the rune pouch or loose runes, extras for one moment of the fight, the way there, the way home, boosts, protection, prayer potions and food. A second gear set keeps room for what you take off. When slots stay free the panel says why.
- **Rune pouch:** the pouch you own is used from your bag or your bank, up to its three or four kinds of rune. The planner compares what is in it with the plan and asks you to fill it when they differ. Runes for your main spell go in first, then runes for a few useful casts at that boss, then a cheaper spell for when they run out. Combination runes are used when you are short of plain ones. With Wilderness limits on, runes go loose and are capped, because the pouch is worth more than the limits allow.
- **Ammo:** up to 300 shots, or 100 with Wilderness limits. The planner counts the effect of enchanted bolts and can name up to three kinds: a small stack to start with, the main one, and one for when the boss is low.
- **Food:** your best food first, of one kind when you have enough. At bosses that hit hard, up to a quarter of the food slots and at most four go to cooked karambwans, which you can eat right after other food. Blighted food is for the Wilderness only.
- **Drink before you go** lists protection first, then optional boosts. An anglerfish is only kept as a boost when the bag has enough food without it.
- **Leave something out** with a right-click on it in the suggested bag, its list or the pre-pots. **Settings → Food and potions** brings it back. This counts for every boss on this account. It leaves saved gear, your bank and the Pre-Pot shelf alone.
- **Click an item** for its page on the OSRS Wiki. The plugin only opens the address in your browser. It loads nothing itself.
- **Names** next to the Inventory heading turns the bag into a list with names, and **Icons** turns it back. The plan stays the same. What is still missing comes first in the list. A tall window also lists every piece of gear by name.

## Combat and settings

### Second attack style

**Pack a second style** under Settings is on by default. Turn it off to plan only your starting style. Choose 2, 4, 6 or 8 items for the maximum number of changes in either direction. The default is 4. **Attack style** still controls the starting style. If Auto cannot find a usable primary weapon it tries the alternate style. Read Tips for missing items.

The planner compares mixed sets using the second target's defence and the selected mode. It shares compatible gear, budgets space for supplies and checks both directions of a two-handed switch. The bag lists the extra items once, on stone slots. The limit can rule out a switch. Each DPS number applies to its own target. The plugin does not detect live phases or change gear.

| Fight | Suggested pair |
| --- | --- |
| Zulrah | Magic for green and red, ranged for blue. Green supplies the magic estimate. |
| Phantom Muspah | Ranged for the ranged form, magic for the melee form |
| Kalphite Queen | Melee first, then ranged or magic, whichever does more |
| Royal Titans | Melee in reach, ranged or magic at distance |
| Grotesque Guardians | Ranged or magic for Dawn, melee for Dusk |
| Barrows | Magic against Dharok and ranged against Ahrim as examples. No switch when your magic set does as much to Ahrim. |
| Tormented Demon and Demonic Gorilla | Two available styles for changes in target protection |

### Highlight switch gear

**Highlight** next to the gear marks the switch items of both sets in your inventory, each in the colour of its style. What you are wearing is not marked, so after a switch the way back lights up. For your own set, put it on and choose **Saved gear → Change saved gear → Save as switch gear**. Return to your main gear yourself. The saved list stays. Highlights clear when you log out or change fights and disappear as you equip items. Your own switch gear is separate from the suggested bag.

### Wilderness risk

**Settings → Wilderness risk** opens at Wilderness bosses. The limits cover ten Wilderness encounters and the route to King Black Dragon. It starts at 100,000 gp per item or supply stack with up to three high-value gear pieces. This threshold is not a total loss limit. The planner compares usable weapons and affordable alternatives. It spends the remaining slots on improvements to the full kit, then applies the chosen mode within the limit. It never budgets an extra slot for Protect Item. It allows zero high-value pieces with a skull, on a high-risk world, for an Ultimate Ironman or when state is unknown. Single-copy Ironman gear counts as high value. Unpriced and special gear can use an allowance. For ordinary locked Void and Fire cape the filter instead checks the maximum conditional 500,000 gp repair per piece. The 500k option permits these pieces and also raises the limit for every other item. Fee examples assume an unprotected PvP loss. They are separate from ordinary loss rows. Unresolved items make the scenario incomplete. **Never bring** still applies with the limits off. Exclusions follow mapped variants and cover all four ordinary, divine and locked rune pouch IDs as a group.

**This loadout** uses the gear, ammo, switches and supplies on the page. **On me now** uses worn gear and inventory, including any extras. The loss preview uses client price estimates to rank individual units before grouping possible losses by stack. Compare skulled and unskulled estimates with and without Protect Item. Unpriced items can change the ordering. Special items can follow different rules. On me now can show the game's own figure while its death interface is open.

Always verify with [Items Kept on Death](https://oldschool.runescape.wiki/w/Items_Kept_on_Death). This is a planning estimate. It cannot certify safe gear, reproduce death outcomes from tracker captures, price hidden charges or pouch contents, or model all repair, lock, retrieval and Wilderness level rules. A lock identifies the observed item variant only.

## Storage and design

The plugin reads the bank on game ticks while the full bank is visible and the PIN keypad is closed. Fillers, placeholders and zero quantities do not count. Visible tab totals guard against incomplete reads. An empty bank needs two consecutive valid samples. Changed snapshots, encounter selection, saved kits and swap lists use one versioned file per hashed account ID. Files stay inside the RuneLite plugin directory. The plugin writes a temporary file and requests an atomic replacement. An unreadable record is preserved and the panel shows a memory-only warning.

Event handlers read client state and forward snapshots to a serial queue. Session, Planner, Combat and Supplies hold the planning logic. GearPanel and its parts render on Swing's event thread with plain Java 2D. One timer drives all movement and stops when nothing moves. Lair pictures are prepared ahead on a Swing worker. Art asks the running client for its interface sprites and Sculptor for a boss's model, both a little at a time on the client thread and in memory only. Figure draws the model in software, the way the client's own renderer orders faces. Item sprites and widget changes also use the client thread. This private build uses PluginDependency, BankTagsService and TagManager plus the concrete BankTagsPlugin.openTag overload for in-memory layouts. The overload is outside the service contract. Public submission is on hold pending maintainer guidance. Both in-bank controls open temporary native layouts. Pre-Pot headings are rendered only over its own active bank view. Feral Gear does not write player tags or saved layouts.

## Build modes

Mode, hybrid preference and switch limit persist per boss and account. Existing account-wide preferences become the defaults for unconfigured fights. New accounts start on Balanced. Auto uses the fight rules above. The mode works within the selected style if you restrict it.

- **Max DPS** selects the highest estimated normal attack damage found, using protection to break ties.
- **Balanced** keeps at least 95% of that DPS and trades one percentage point of DPS for more than five protection points.
- **Tanky** maximizes protection among candidates with at least 85% of that DPS, breaking ties with damage.

Protection is the mean of the chosen equipment defence bonuses plus three points per prayer bonus. The panel shows defence and prayer separately. In encounters.tsv the last column selects stab (s), slash (l), crush (c), ranged (r) and magic (m). These are approximate priorities, with equal weight across the listed styles. They do not predict incoming damage, account for overhead uptime or replace special protection checks. Modes can agree when the same kit wins. The percentage floors and prayer weighting are design choices. Equipment data is a plain UTF-8 table in `src/main/resources/gear.tsv`.

## Catalog

Open gear.tsv as tab-separated text. Equipment stats are in named columns. A #ID in the slot column refers to the stats of an earlier item. See stances.tsv and the data notices for defaults and attack patterns. Keep the two tables together.

## Known limitations

- Estimates use a representative form and ordinary attacks. Auto uses a two-pass slot search with explicit Void, crystal and obsidian set candidates. It can miss interactions between several items. The protection passes compare swaps to the whole-kit DPS threshold. It does not simulate survival, movement, special attacks, switches, changing boss phases or defence reductions.
- Powered weapons assume sufficient charges. The blowpipe uses observed spare dart stock. Loaded darts, hidden charges, potion storage and other containers are outside this version. For standard casting the planner models Wind spells and the element the boss is weak to, with matching confirmed runes. Check spellbook, casting method and rune quantities.
- Prayer estimates cover Incredible Reflexes with Ultimate Strength, Eagle Eye and Mystic Might when available by level. An override is a planning assumption. Only selected quest and access requirements are checked. Supply targets are defaults, including potion bottles of varying doses. Check the final slot count, travel, food quality and protection before leaving.
- The bank is a last observation. Reopen it after changes outside the bank. Separate game modes are excluded. Existing v1 profiles load with defaults for missing settings. Unrelated tracker saves are not imported. If file access or atomic replacement fails, changes can remain in memory only.
- The Bank Tags service opens temporary filters. Two temporary icon pairs use its widget rail and shrink the visible rows when crowded. No permanent player tabs are added. A disabled or unfamiliar rail layout suppresses the controls. Opening a filter changes the active bank view. Closing it returns to normal browsing. Bank Tags can remain disabled for planning.
- One recommended switch per supported fight. No hybrid rosters, PvP combat planner, automatic escape switches, progression, tracker history, drop-rate replacement estimates or activity tracking.

## Licensing

See LICENSE for the BSD-2-Clause code licence. Wiki-derived data have separate CC BY-NC-SA 3.0 attribution and terms in src/main/resources/META-INF/FERAL-GEAR-NOTICES.md. Keep these notices with distributions.

The letters are RuneLite's own RuneScape fonts. Interface pictures and boss models are read from the player's running game and are not distributed.

### Pre-Pot shelf source

Category names and ordered item IDs in `pre-pot-shelf.tsv` are derived from the versioned [Project Raccoon PrePotShelf](https://github.com/feralenterprises/Project-Raccoon/blob/b5080bdd5f115f6710a43ef1514c93aa6191b428/src/main/java/gg/feral/burrow/core/PrePotShelf.java) and its companion item-name and SupplyCatalog data. The app uses the resulting plain TSV without reflection or a TPT runtime dependency. Feral Gear adds ring of recoil to that list.
