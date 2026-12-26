package com.feralenterprises.feralgear;

import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import static com.feralenterprises.feralgear.Catalog.*;

/** Owned by a serial background queue. Only snapshots are sent to the client and Swing. */
final class Session
{
    interface Store
    {
        Profile read(String owner) throws IOException;
        void write(Profile profile) throws IOException;
    }

    enum Action { SELECT, DPS, BALANCED, DEFENSIVE, AUTO, MELEE, RANGED, MAGIC, TASK, PRAYER, SAVE, SWAP, CLEAR, HIGHLIGHT, HYBRID, LIMIT, GUARD, BUDGET, SLOTS, SUPPLY, EXCLUDE, LEGACY, MARK, STOP, SHELF, UNSHELF, MINE, SUGGESTED, EFFECTS, SOUND, TALK }
    enum Page { GEAR, SAVED }

    static final class View
    {
        final Account account;
        final Encounter boss;
        final Fight fight;
        final Hybrid kit;
        final Options options;
        final Risk.Policy risk;
        final boolean wild;
        final Action marking;
        final java.util.List<String> saves;
        final Style style;
        final Planner.Mode mode;
        final Planner.Plan plan;
        /** The player's own gear with its best attack for this boss, or null without a usable weapon. */
        final Planner.Plan own;
        /** Damage with each attack style, in the order of Style and 0 without usable gear. Null where the fight decides. */
        final double[] styles;
        /** Bosses for quick switching, always including the current one. */
        final java.util.List<String> recent;
        /** Bosses with a saved loadout. */
        final Set<String> kept;
        final Supplies supplies;
        final PrePotShelf shelf;
        /** The saved loadout laid out for the bank, or null when the player is using the suggested gear. */
        final int[] loadout;
        final Profile.Setup saved;
        /** What the player's own page shows: the saved loadout, or what is on right now while there is none. */
        final Profile.Setup mine;
        /** Nothing is saved for this boss yet, so the page shows what would be. */
        final boolean live;
        final Page page;
        final boolean task, matched, preview, prayer, highlight, tags;
        /** A Wilderness plan waits for prices and the skull, which are read once such a boss is chosen. */
        final boolean pricing;
        private final Map<Integer, Gear> gear;
        final String notice;
        final Set<Integer> switches;

        View(Session session)
        {
            this(session, session.notice);
        }

        View(Session session, String message)
        {
            account = session.account;
            Catalog data = session.catalog;
            gear = data.gear;
            fight = data.fights.get(Fight.title(session.profile.selected));
            options = session.profile.options.copy();
            wild = Risk.applies(fight.name);
            risk = new Risk.Policy(data, account, session.risk, options);
            marking = session.marking;
            saves = new java.util.ArrayList<>();
            for (Encounter e : fight.members)
                if (session.profile.setups.containsKey(e.name)) saves.add(e.name);
            style = session.profile.style != null && fight.allows(session.profile.style) ? session.profile.style : null;
            mode = session.profile.mode;
            matched = account.assignment.matches(fight.name);
            task = session.overrides.getOrDefault(fight.name, account.assignment.suggest(fight));
            preview = task && !matched;
            prayer = session.prayer;
            highlight = session.highlight;
            tags = session.tags;
            page = session.page;
            notice = message;
            saved = session.profile.current().copy();
            live = page == Page.SAVED && !saved.occupied() && account.savable();
            mine = saved.copy();
            if (live) mine.wear(account);
            Account eligible = options.forPlanning(account);
            kit = wild ? risk.build(fight, style, mode, task, prayer) :
                new Hybrid(data, eligible, fight, style, mode, task, prayer, options);
            boss = kit.target;
            plan = kit.main;
            own = own(data);
            styles = compare(wild ? risk.planner(boss, task, prayer) : new Planner(data, eligible, boss, task, prayer));
            recent = session.dock(fight.name);
            kept = session.profile.setups.values().stream().filter(Profile.Setup::occupied)
                .map(setup -> Fight.title(setup.encounter)).collect(java.util.stream.Collectors.toUnmodifiableSet());
            supplies = kit.supplies;
            pricing = wild && options.guard && !risk.data.known && account.known;
            // Nothing has been looked for yet, so nothing is missing.
            if (pricing) supplies.unread();
            if (fight.first.slayer > 0 && !matched)
            {
                if (account.assignment.target == -1) supplies.flag(Check.Kind.UNVERIFIED, "Check Slayer task",
                    "This boss needs its own Slayer task. Yours has not been seen yet, so check it before you go.", true);
                else if (account.assignment.target == 0) supplies.flag(Check.Kind.BLOCKED, "No Slayer task",
                    "This boss needs its own Slayer task, and you have none now.", true);
                else supplies.flag(Check.Kind.BLOCKED, "Not your Slayer task",
                    "This boss needs its own Slayer task. Yours is for something else.", true);
            }
            if (task) supplies.notes.add(0, matched ? "This boss is your Slayer task, so the task bonus is counted." :
                "The numbers count on a Slayer task. Turn that off in Settings to compare.");
            else if (matched) supplies.notes.add(0, "Slayer task bonus is turned off in Settings.");
            else if (account.assignment.target == -1)
                supplies.notes.add("Your Slayer task has not been seen yet. Turn it on in Settings to count the bonus.");
            if (plan != null) explainHead(data);
            loadout = session.usesLoadout() ? BankViews.savedPositions(data, saved) : null;
            // Pre-Pot is a bank restock shelf, not part of the encounter’s risk-managed kit.
            shelf = new PrePotShelf(account.bank, session.profile.shelf);
            Set<Integer> ids = new HashSet<>(marking == Action.MARK ? kit.back.keySet() : Profile.items(saved.swap).keySet());
            if (marking == Action.MARK) ids.addAll(kit.bring.keySet());
            if (wild)
            {
                ids.removeIf(risk::excluded);
                if (options.guard) ids.retainAll(Risk.planned(account, kit).keySet());
            }
            ids.retainAll(account.pack.keySet());
            ids.removeAll(account.worn.keySet());
            switches = highlight && account.packKnown && account.wornKnown ? Set.copyOf(ids) : Set.of();
        }

        /** What to light up in the inventory, each piece in the colour of the style it is for. */
        java.util.Map<Integer, java.awt.Color> marks()
        {
            boolean both = marking == Action.MARK && kit.main != null && kit.swap != null;
            Style style = null;
            // The player's own switch gear goes by its weapon.
            if (!both) for (int[] row : saved.swap)
            {
                Gear item = gear.get(row[0]);
                if (item != null && item.slot == Slot.WEAPON) style = item.leaning();
            }
            java.util.Map<Integer, java.awt.Color> marks = new java.util.HashMap<>();
            for (int id : switches)
            {
                Gear item = gear.get(id);
                Style use = both ? (kit.bring.containsKey(id) ? kit.swap : kit.main).attack.style : style != null ? style : item == null ? null : item.leaning();
                marks.put(id, use == null ? Ui.AMBER : Ui.style(use));
            }
            return marks;
        }

        private Planner.Plan own(Catalog data)
        {
            java.util.Map<Slot, Gear> worn = new java.util.EnumMap<>(Slot.class);
            for (int[] row : mine.gear)
            {
                Gear item = data.gear.get(row[0]);
                if (item != null) worn.put(item.slot, item);
            }
            if (!worn.containsKey(Slot.WEAPON)) return null;
            Planner.Plan best = new Planner(data, account, boss, task, prayer).measure(worn);
            return best != null || kit.other == null ? best :
                new Planner(data, account, kit.other, task, prayer).measure(worn);
        }

        private double[] compare(Planner planner)
        {
            if (fight.second != null && !fight.adaptive) return null;
            double[] damage = new double[Style.values().length];
            for (Style s : Style.values())
            {
                if (!fight.allows(s)) continue;
                Planner.Plan best = plan != null && plan.attack.style == s ? plan : planner.best(s, mode);
                if (best != null) damage[s.ordinal()] = best.result.dps;
            }
            return damage;
        }

        private void explainHead(Catalog catalog)
        {
            Style used = plan.attack.style;
            int head = Combat.base(plan.equipment, Slot.HEAD);
            boolean strengthRanged = Combat.strengthRanged(Combat.base(plan.equipment, Slot.WEAPON));
            Style damageStyle = strengthRanged ? Style.MELEE : used;
            if (Combat.salve(boss, Combat.base(plan.equipment, Slot.NECK), damageStyle))
            {
                supplies.notes.add("Your salve amulet works here. It does not stack with a Slayer helmet.");
                return;
            }
            if (!task) return;
            if (strengthRanged && Combat.taskHead(head, Style.MELEE) && !Combat.taskHead(head, used))
            {
                supplies.notes.add("Your helmet only adds damage here. An imbued one would add accuracy too.");
                return;
            }
            if (Combat.taskHead(head, used))
            {
                supplies.notes.add("The task bonus of your " + plan.equipment.get(Slot.HEAD).name + " is counted.");
                return;
            }
            boolean owned = false, blocked = false, available = false;
            for (int id : account.stock.keySet())
            {
                Gear g = catalog.gear.get(id);
                if (g == null || !Combat.taskHead(g.base, used) || !g.usable(account)) continue;
                owned = true;
                if (wild && risk.excluded(id)) blocked = true;
                else if (!wild || !options.guard || !risk.costly(id) || risk.data.slots(options) > 0)
                    available = true;
            }
            if (!owned) supplies.notes.add("You have no " + (used == Style.MELEE ? "" : "imbued ") + "Slayer helmet or black mask for this style.");
            else if (!available) supplies.notes.add(blocked ? "Your Slayer helmet is on your never bring list." :
                "Your Slayer helmet is worth more than your Wilderness limits allow.");
            else supplies.notes.add(wild && options.guard ?
                "Other gear fits your Wilderness limits better than your Slayer helmet." :
                "This gear does better without your Slayer helmet. Try Max DPS in Settings to compare.");
        }

        Set<Integer> bankIds(boolean potions)
        {
            if (potions) return shelf.items;
            Set<Integer> items = new HashSet<>();
            if (plan != null) plan.equipment.values().forEach(item -> items.add(item.id));
            items.addAll(supplies.list());
            if (account.pouch.carried(account)) items.remove(account.pouch.id);
            items.retainAll(account.bank.keySet());
            return items;
        }
    }

    final Catalog catalog;
    private final Store store;
    private Profile profile;
    private Account account;
    private boolean locked, prayer, highlight, tags;
    private static final long SAVE_RETRY_MS = 5000;
    // The client tick may request a retry. Only the serial worker ever writes.
    private volatile long retryAt;

    private static final java.util.List<String> POPULAR = java.util.List.of("Vorkath", "Zulrah", "General Graardor", "Scurrius", "Araxxor", "Cerberus");
    private final Map<String, Boolean> overrides = new java.util.HashMap<>();
    private Action marking;
    private Risk.Data risk = Risk.Data.EMPTY;
    private Page page;
    private String notice;

    Session(Catalog catalog, Store store)
    {
        this.catalog = catalog;
        this.store = store;
    }

    boolean retryDue(long now)
    {
        long deadline = retryAt;
        return deadline != 0 && now >= deadline;
    }

    void logout()
    {
        if (retryAt != 0 && profile != null) persist();
        retryAt = 0;
        profile = null;
        account = null;
        page = Page.GEAR;
        overrides.clear();
        locked = prayer = highlight = tags = false;
        marking = Action.STOP;
        risk = Risk.Data.EMPTY;
        notice = "";
    }

    View observe(String owner, Account live, boolean tags, long now)
    {
        return observe(owner, live, tags, now, Risk.Data.EMPTY);
    }

    View observe(String owner, Account live, boolean tags, long now, Risk.Data snapshot)
    {
        boolean first = profile == null || !owner.equals(profile.owner);
        if (first)
        {
            logout();
            try
            {
                profile = store.read(owner);
            }
            catch (IOException | RuntimeException ex)
            {
                profile = new Profile(owner);
                locked = true;
                notice = "Save unreadable. Using memory only. Original preserved.";
            }
        }
        if (first)
        {
            profile.restoreTuning();
            page = home();
            if (profile.recent.isEmpty()) profile.visit(Fight.title(profile.selected));
        }
        if (account != null && !account.assignment.equals(live.assignment)) overrides.clear();
        this.tags = tags;
        risk = snapshot;
        if (live.open && live.known && (first || !account.open || !live.bank.equals(profile.bank)))
        {
            profile.bank = live.bank;
            profile.recorded = now;
            persist();
        }
        else if (retryDue(now)) persist();
        account = new Account(live.levels, live.quests, live.iron, live.members, profile.bank,
            live.pack, live.worn, profile.recorded, live.open && live.known, live.packSlots, live.wornSlots,
            live.packKnown, live.wornKnown, live.checkingBank, live.reported, live.assignment);
        return new View(this);
    }

    // A newer account sample or boss selection may already be ahead of a Swing click.
    // Only change a saved kit if the user saw the same target and relevant slots.
    View actFromPanel(Action action, String value, View shown)
    {
        if (profile == null || shown == null) return null;
        if (!canApply(action, shown))
            return new View(this, notice.isEmpty() ? "Your gear changed. Check it and try again." : notice);
        return act(action, value);
    }

    private boolean canApply(Action action, View shown)
    {
        switch (action)
        {
            case SAVE:
                return account.sameEquipment(shown.account) && account.sameInventory(shown.account)
                    && profile.current().sameKit(shown.saved);
            case SWAP:
                return account.sameEquipment(shown.account) && profile.current().sameSwap(shown.saved);
            case CLEAR:
                return profile.current().sameSwap(shown.saved);
            default:
                return true;
        }
    }

    View act(Action action, String value)
    {
        if (profile == null) return null;
        Options o = profile.options;
        if (marking == Action.MARK &&
            (action == Action.AUTO || action == Action.MELEE || action == Action.RANGED || action == Action.MAGIC))
        {
            marking = Action.STOP;
            highlight = false;
        }
        switch (action)
        {
            case SELECT:
                Fight selected = catalog.fights.get(Fight.title(value));
                if (selected == null) break;
                profile.selected = selected.members.get(0).name;
                for (Encounter e : selected.members)
                    if (profile.setups.containsKey(e.name)) { profile.selected = e.name; break; }
                for (Encounter e : selected.members)
                    if (e.name.equals(value)) { profile.selected = e.name; break; }
                marking = Action.STOP;
                highlight = false;
                page = home();
                profile.restoreTuning();
                profile.visit(selected.name);
                dock(selected.name);
                persist();
                break;
            case DPS: case BALANCED: case DEFENSIVE:
                profile.mode = Planner.Mode.valueOf(action.name());
                profile.tune();
                persist();
                break;
            case AUTO: case MELEE: case RANGED: case MAGIC:
                profile.style = action == Action.AUTO ? null : Style.valueOf(action.name());
                profile.tune();
                persist();
                break;
            case TASK:
                Fight fight = catalog.fights.get(Fight.title(profile.selected));
                if (!Slayer.supported(fight.name)) break;
                boolean auto = account.assignment.suggest(fight);
                if (overrides.containsKey(fight.name)) overrides.remove(fight.name);
                else overrides.put(fight.name, !auto);
                break;
            case PRAYER: prayer = !prayer; break;
            case LEGACY:
                if (profile.setups.containsKey(value) && Fight.title(value).equals(Fight.title(profile.selected)))
                {
                    profile.selected = value;
                    highlight = false;
                    marking = Action.STOP;
                    persist();
                }
                break;
            case HYBRID:
                o.hybrid = !o.hybrid;
                profile.tune();
                if (marking != Action.HIGHLIGHT) { marking = Action.STOP; highlight = false; }
                persist();
                break;
            case LIMIT: case SLOTS: case BUDGET: case SUPPLY: case EXCLUDE:
                int number;
                try { number = Integer.parseInt(value); }
                catch (NumberFormatException invalid) { break; }
                if (action == Action.LIMIT && number >= 1 && number <= 11) o.swapLimit = number;
                else if (action == Action.SLOTS && number >= 0 && number <= 3) o.protectedSlots = number;
                else if (action == Action.BUDGET && number >= 0 && number <= 1000000000) o.budget = number;
                else if (action == Action.SUPPLY && Pantry.group(number) != null) o.toggleSupply(number);
                else if (action == Action.EXCLUDE && number > 0 && number <= 1000000) o.toggle(number);
                else break;
                if (action == Action.LIMIT) profile.tune();
                persist();
                break;
            case SHELF: case UNSHELF:
                Set<Integer> chosen = new java.util.TreeSet<>();
                try { for (String id : value.split(",")) chosen.add(Integer.parseInt(id)); }
                catch (NumberFormatException invalid) { break; }
                if (chosen.stream().anyMatch(id -> id < 1 || id > 1000000)) break;
                if (action == Action.UNSHELF) profile.shelf.removeAll(chosen);
                else if (profile.shelf.size() + chosen.size() <= Profile.SHELF_LIMIT) profile.shelf.addAll(chosen);
                else break;
                persist();
                break;
            case MINE: case SUGGESTED:
                // The panel and the bank tab always show the same gear.
                page = action == Action.MINE ? Page.SAVED : Page.GEAR;
                Profile.Setup used = profile.setups.get(profile.selected);
                if (used != null && used.suggested != (action == Action.SUGGESTED))
                {
                    used.suggested = action == Action.SUGGESTED;
                    persist();
                }
                break;
            case GUARD: o.guard = !o.guard; persist(); break;
            case MARK: case STOP: case HIGHLIGHT:
                marking = action == marking ? Action.STOP : action;
                highlight = marking != Action.STOP;
                break;
            case EFFECTS: o.still = !o.still; persist(); break;
            case SOUND: o.quiet = !o.quiet; persist(); break;
            case TALK: o.hush = !o.hush; persist(); break;
            case SAVE: case SWAP: case CLEAR:
                if (action == Action.SAVE && !account.savable()) break;
                if (action == Action.SWAP && (!account.wornKnown || account.worn.isEmpty())) break;
                Profile.Setup setup = profile.current();
                if (action == Action.SAVE)
                {
                    // The bank tab switches to what was just saved, so the panel does too.
                    setup.suggested = false;
                    page = Page.SAVED;
                    setup.wear(account);
                }
                else
                {
                    setup.swap = action == Action.CLEAR ? new int[0][] : Profile.rows(account.worn);
                    highlight = setup.swap.length > 0;
                    marking = highlight ? Action.HIGHLIGHT : Action.STOP;
                }
                profile.setups.put(profile.selected, setup);
                persist();
                break;
            default: break;
        }
        return new View(this);
    }

    /**
     * Six bosses, filled from saved loadouts and then from popular ones for a new player. Each keeps its place, also after
     * logging in again. Only the one used longest ago makes room for another.
     */
    private java.util.List<String> dock(String current)
    {
        java.util.List<String> dock = profile.stones;
        if (dock.size() < Profile.RECENT)
        {
            Set<String> names = new java.util.LinkedHashSet<>(dock);
            names.add(current);
            names.addAll(profile.recent);
            profile.setups.keySet().forEach(key -> names.add(Fight.title(key)));
            names.addAll(profile.tuning.keySet());
            names.addAll(POPULAR);
            dock.clear();
            names.stream().filter(catalog.fights::containsKey).limit(Profile.RECENT).forEach(dock::add);
        }
        if (!dock.contains(current))
        {
            int oldest = 0;
            for (int i = 0; i < dock.size(); i++)
                if (age(dock.get(i)) > age(dock.get(oldest))) oldest = i;
            dock.set(oldest, current);
        }
        return java.util.List.copyOf(dock);
    }

    private int age(String boss)
    {
        int i = profile.recent.indexOf(boss);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    private boolean usesLoadout()
    {
        Profile.Setup setup = profile.current();
        return setup.occupied() && !setup.suggested;
    }

    /** The page for the gear in use: a saved loadout when there is one, otherwise the suggestion. */
    private Page home()
    {
        return usesLoadout() ? Page.SAVED : Page.GEAR;
    }

    private void persist()
    {
        if (locked) return;
        try
        {
            store.write(profile);
            retryAt = 0;
            notice = "";
        }
        catch (IOException | RuntimeException ex)
        {
            retryAt = System.currentTimeMillis() + SAVE_RETRY_MS;
            notice = "Changes are in memory. Retrying save in 5 seconds.";
        }
    }
}
