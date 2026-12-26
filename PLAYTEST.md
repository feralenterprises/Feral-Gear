# Feral Gear 0.10.0 | Live checks

Use a regular world with Trash Panda Tracker off. Record client version, layout, scaling and Bank Tags settings. For failures, note the boss, style, item IDs, quantities and steps. Redact account and PIN details.

## New in 0.10.0

- [ ] Go through a few bosses at the bank. The bag should be full, or say why it is not. Compare it with what you would bring.
- [ ] Take out your rune pouch with other runes in it. The bar should ask you to fill it, and stop once the runes match the tips.
- [ ] Click a weapon, a potion and a rune. Each should open its own Wiki page.
- [ ] Open Settings at Cerberus and pick Magic. Every style should show its DPS. Check Barrows, the Kalphite Queen, the Grotesque Guardians and Corp.
- [ ] Close the tips box and bring it back in Settings.

## The new panel

- [ ] Open the panel at the login screen. It should show a boss, empty slots and **Log in to start**, and fill the whole height. Then log in. The plain stone should turn into the game's own within a second or two. Open the bank. Gear should appear without a click. Check that items have their pictures.
- [ ] Check that the boss is the game's own model, moves, and stands on the ground. Drag it to turn it. Click it to open the list. If one shows a painted portrait instead, note its name.
- [ ] Click the boss and pick another from **Recent**, then a few from the rest. The new boss should show at once and push the old one out. Only the items that differ should be swapped. Try Bandos, GGs and Thermy, then Enter and Escape.
- [ ] Follow the bar from a full bank to **Ready to go**. Check each step matches what is left to do. Items should get a tick as you wear and pack them. Look for the fireworks at the end.
- [ ] Point at gear, bag slots, pre-pots and the six numbers. The line between gear and bag should explain each one. Without the pointer it should name the spell or attack style, with the same picture as in your spellbook or combat tab.
- [ ] Open **Loadout**, **Saved gear** and **Settings**. Pick a style for one boss, change boss, log out and come back. The style should still be there. The boss and the buttons should stay where they are, whatever you click.
- [ ] Listen for the game's click. Turn your sound effects down, then try **Settings → Click sound**.
- [ ] Leave two Prayer potions out for Cerberus. With everything else packed the bar should say **Packed** with the number of checks. Click through the chatbox, open and close the list: nothing should change and there should be no fireworks. Get the potions and a hellhound task: **Ready to go**, once.
- [ ] On Zulrah click **Green / red** and **Blue form**. The gear, the boss and the light on the stone should follow. Turn on **Highlight** and switch back and forth. The set you are not wearing should light up each time. Melee is red, ranged green and magic blue.
- [ ] Open **Saved gear** for a boss without one. It should show what you have on now. Change a piece and check that the page follows, then save it.
- [ ] Fight something with the panel open for a few minutes. Watch your frame rate, then compare with **Settings → Boss effects** off.
- [ ] Make the client window short, so the panel has to scroll. The boss, the buttons, the bar and the line under it should stay in view. **Pre-Pot** at the bottom should bring up the drinks. Settings should offer the tips instead of the chatbox. Try the mouse wheel over the boss as well.
- [ ] If you use Windows display scaling, check that text and pictures are sharp at your setting.

## Bank rail after a resize

- [ ] With Bank Tags active, open Best in Bank and then Pre-Pot. Resize the client until the tab strip has little space. Restore the window and check for exactly one pair of Feral tabs.
- [ ] Scroll the bank tabs and switch a native tab. Confirm your original tabs and items remain usable. Close and reopen the bank, then disable Gear and check that its controls disappear.

## Bank and saves

- [ ] Start with no scan and empty inventory. A locked PIN must hide new bank data. Unlock and confirm the gear appears. Close the bank and point at the bar for the time of the last scan. Reopen and check the previous scan is used during confirmation.
- [ ] Close directly from each filter with Escape and the close button. Reopen rapidly after changing boss. Check responsiveness, one rail and no script assertions.
- [ ] Try nine or more personal tabs. Scroll, resize and search. Check icon and background clicks, tab order and Remember Tab on and off across restarts. Disable and re-enable Bank Tags and Feral Gear with the bank open. Check for duplicate widgets.
- [ ] Confirm Pre-Pot stays first and retains headings while switching Zulrah to KBD and back. Verify Best in Bank matches the panel, uses a centered head and legs, leaves the shield slot empty for two-handed gear and puts supplies on the next row.
- [ ] Wait with the bank open. Deposit, withdraw and wear items. Confirm live quantities change and a partial stack stays incomplete. Save two identical food items, a stack and a gap. Restart, move one food into the gap and change the stack size. Check the yellow outlines and the line above the bag on Saved gear. Restore the layout and check that it matches again.
- [ ] Save a loadout, open the gear tab in the bank and check that every saved item shows, faded when it is not banked. Bank the gear and withdraw it from this tab. Switch **Loadout** and **Saved gear** and check the bank tab follows.
- [ ] Log in with an empty inventory and gear on. Check that **Saved gear → Save this loadout** saves the worn gear.
- [ ] Save switch gear under **Saved gear → Change saved gear**, highlight it, equip it and delete it. Confirm older loadouts remain selectable. Switch accounts and check private data, saved loadouts, switch gear, never bring list, goal, recent bosses and boss.
- [ ] Right-click a bank item that is not on the Pre-Pot shelf. Choose **Always show in Pre-Pot**, open Pre-Pot and check **My Items**. Remove it there. Check that left-click still withdraws, and that placeholders and potions work.
- [ ] Right-click food in the suggested bag and leave it out. Bring it back under **Settings → Food and potions**. Confirm Pre-Pot stays unchanged.

## Combat

- [ ] Check disabled styles and the DPS under each style. Pick the style with the highest number and confirm it matches Auto.
- [ ] Turn **Pack a second style** off and on, and try 2 and 8 items to switch. Verify the actual gear, shared ammo and free inventory space in both directions with a shield and a two-handed weapon.
- [ ] Check the right-hand Best in Bank silhouette contains only switch items still in the bank. Verify Pre-Pot headings, search, scrolling, and a stable shelf when switching between a normal encounter and a Wilderness encounter, including with items on the never bring list.

## Wilderness risk

Use the bank for these comparisons. No death or trip into the Wilderness is necessary.

- [ ] Pick a Wilderness boss right after an ordinary one. Its gear should arrive with it, without a warning that disappears again.
- [ ] At the bank, plan Scorpia and KBD. Compare **This loadout**, **On me now** and the in-game Items Kept on Death screen with inexpensive items. Check skull and Protect Item scenarios without risking valuables. Confirm unpriced items are flagged and compare any locked pouch you already own.
- [ ] Change both limits. Search **Never bring** by exact item ID. Check that it appears first. Block an owned item and check its variants, including with the limits off. Verify the item is used again outside the Wilderness. Check the limits after switching accounts and restarting.
- [ ] Change expensive items from three to one to zero. Block a helm, compare with the limits off, and restore your settings. Check for loose or loaded ether and extra items.

## Recommendation checks

- [ ] On a matching task, check the switch under Settings and the helmet against the Slayer interface. Try an ordinary assignment, a boss assignment and a location-restricted assignment as they come up. Confirm completion and changing accounts remove the old match.
- [ ] Without a task, open Kraken or Cerberus. Confirm the warning in the chatbox, compare with the task switch off, then return to the boss. Check that a different boss has its own setting.
- [ ] Compare your helmet variant with a regular and imbued black mask if available. On Vorkath and Calvar'ion compare Salve against task gear. Review the headgear explanation in the chatbox.
- [ ] On Artio compare ranged and magic. On Spindel inspect the chosen attack type. On Scorpia compare a charged sceptre and an ordinary staff. Uncharged weapons alone must not supply the ether bonus.
- [ ] Compare the Best in Bank filter with the panel. Close and reopen the bank. Verify personal tag order and the Pre-Pot shelf still behave normally.
