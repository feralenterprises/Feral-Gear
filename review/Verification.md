# Feral Duo playtest checks

25 December 2026 · Private playtest · RuneLite 1.13.10

**1,193 tests passed** with no errors, failures or skips.

| Module | Tests | Java files in the plugin | Java tokens |
| --- | ---: | ---: | ---: |
| Feral Activity 1.2.2 | 747 | 62 | 112,188 |
| Feral Gear 0.10.0 | 446 | 63 | 116,550 |

Two calculator rows for the same gear with a different spell share a name, so the list of test cases has 1,192 lines.

[All test cases](Tests.csv) · [Java source counts](Tokens.csv) · [Live checks](../activity/PLAYTEST.md)

## What changed

Gear 0.10.0 fills the whole bag, uses the rune pouch, picks ammo by its real effect and opens an item's Wiki page on a click. Activity 1.2.2 reads the Loot Tracker's saved kills and loot, keeps gear out of the supplies, and opens Wiki pages too. The guides list the rest. The Wiki address is the one RuneLite's own Wiki button uses. The tests check the address, not the page behind it.

**Damage numbers.** 13,507 random outfits against nearly every boss were compared with the OSRS Wiki's DPS calculator, at the revision named in Gear's data notices. 13,476 were within 0.2%. Of the other 31, 12 use Wilderness weapons, whose bonus was not switched on in the calculator for this run, and 11 are Lizardman Shamans, where the calculator used one of another size. The last 8 are odd pairs such as an ogre bow. 224 rows from the calculator stay in the tests.

**Bags.** Every boss was planned with a full bank. Each bag had 28 slots taken, or said why not. Both panels were clicked through again in a real window at 1,000 pixels, Gear in 90 steps and Activity in 45. Every step matched a fresh drawing. One error came from the stand-in client and not from the plugin.

The preview pictures are from 0.9.3 and 1.2.1.

### Earlier releases

Gear 0.9.3 and Activity 1.2.1 fix the findings of a visual audit. The [checklist](Audit-checklist.md) lists each one with its evidence. One older test expected that reading every warning makes a trip ready. It now expects the opposite. Others were updated for new names and places.

Both panels were clicked through again in a real window on a virtual Linux display. Gear had 89 to 94 steps at heights of 560, 700 and 1,365 pixels, Activity 39 steps at 700. Every step matched a fresh drawing, with no errors. The Gear plugin class was run again in RuneLite's sidebar from login to restart. The top of the panel was looked at for all 62 bosses, and Gear at 100, 125 and 150% scale.

Activity 1.2.0 has a new panel in the look of Feral Gear. The drawing parts are copied into its own package, so either plugin still works alone. Tracking, saving and odds are unchanged. New tests check that every boss and skill has its own picture, that clicks lead to a boss's log and back, that the picture and chatbox keep their size at five window heights, and that logging out clears the panel.

The Activity plugin class also ran in RuneLite's own sidebar with a simulated client and real mouse and keyboard input, at window heights of 700, 1,040 and 1,365 pixels: login, mining, the boss log, search, history, resizing, logout, shutdown and restart. After each of 39 steps the window matched a complete fresh drawing. There were no errors, and the game was asked for nothing after shutdown. With the pointer on the panel it used about 3% of one core.

Gear 0.9.2 changes what the panel shows before there is any gear. Gear 0.9.1 has one row of buttons under the boss, and Settings holds the combat choices. The boss is picked from its picture. Each boss remembers its attack style, and highlighted gear has the colour of its style. Tests cover all of it, including a pick whose gear is late. The rest of this section is about 0.9.0. The clicks through the real window and the sidebar were repeated for 0.9.2.

The Feral Gear panel is rebuilt from the game's own interface pieces, with the boss as the game's own model. The planner's results are unchanged, and the Wiki comparison tests still pass. The tips and warnings are rewritten as plain sentences, and the boss tips were compared with the OSRS Wiki.

`PanelTest` opens every page, checks the layout at window heights from 500 to 2,000 pixels and draws at 100 to 300% display scale. It checks that no click moves the boss window or the buttons, and that a Wilderness boss gives no false warning while its prices are read. `FigureTest` covers how a boss's shape is taken from the game and drawn. `LookTest` checks that every boss has its picture, scenery and readable colours. `SessionTest` covers the last six bosses, and old saves.

The panel also ran in a real window on a virtual Linux display under RuneLite's own theme, with real mouse and keyboard input. After each of up to 93 clicks and account changes the window matched a complete fresh drawing, at four window heights. The plugin class itself ran in RuneLite's own sidebar with a simulated client: login, bank scan, choosing a boss, wearing, packing, saving, closing the bank, logout, shutdown and restart, with no errors. What the panel shows between those steps was recorded as well. Moving scenery used about 9% of one core on a slow test machine with the pointer on the panel, 0.06% at rest and 0.03% while the panel was hidden.

Interface pictures and boss models were read from a copy of the game's data for these checks. All 62 bosses were looked at one by one. The copy is not in this download.

Checked against the Plugin Hub's packaging tool: none of the APIs it refuses, Java 11 classes, jars of about 3 MB where 10 MB is allowed, and no advice about combat prayers. A test keeps that advice out.

The [Activity guide](../activity/README.md) lists the Activity fixes.

## Scope

This run compiled both plugins with Java 11 against the RuneLite 1.13.10 source, with small stand-ins for the Discord library, and ran the tests and the three launcher self-checks directly on Linux. It did not run Gradle, because repo.runelite.net, services.gradle.org and repo.maven.apache.org are blocked here. Run **BUILD-FERAL-DUO.cmd** once on Windows to confirm the Gradle build.

A real Jagex login, launching on Windows and live fights remain unverified. A playtest screenshot of 0.9.0 shows the panel reading its pictures and a boss model from the running game. In particular, the timing of the server's loot report against the ground pile has only been simulated. The Activity panel has not been seen in the running game yet. The two preview images show the real panels with a made-up bank and a made-up history.

## Reproduce

Run **BUILD-FERAL-DUO.cmd** on Windows. Run **PLAY-FERAL-DUO.cmd** to open the client. For Java source counts run the following command from the Duo root with JDK 11.

```shell
java --add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED review/Tokens.java
```
