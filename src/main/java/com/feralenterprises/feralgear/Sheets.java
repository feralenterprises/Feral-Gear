package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.feralenterprises.feralgear.Controls.Capsule;
import com.feralenterprises.feralgear.Controls.Column;
import com.feralenterprises.feralgear.Controls.Field;
import com.feralenterprises.feralgear.Controls.Heading;
import com.feralenterprises.feralgear.Controls.Row;
import com.feralenterprises.feralgear.Controls.Segments;
import com.feralenterprises.feralgear.Controls.Words;
import com.feralenterprises.feralgear.Controls.Words.Tone;
import com.feralenterprises.feralgear.Session.Action;
import com.feralenterprises.feralgear.Session.Page;
import com.feralenterprises.feralgear.Session.View;
import static com.feralenterprises.feralgear.Controls.caption;

/** Every tab next to the gear and the bag. */
final class Sheets
{
    private Sheets() {}

    /** "250k", the way players write it. */
    static String brief(long amount)
    {
        if (amount < 0) return "?";
        if (amount >= 10000000) return amount / 1000000 + "m";
        if (amount >= 1000000) return String.format(Locale.ROOT, "%.1fm", amount / 1e6).replace(".0m", "m");
        return amount >= 1000 ? amount / 1000 + "k" : String.valueOf(amount);
    }

    private static Column inset(java.awt.Component... rows)
    {
        return new Column(0).pad(3, 1, 3, 1).with(rows);
    }

    private static Words label(Ui ui, String text)
    {
        return new Words(ui, text, Type.SMALL, Tone.SOFT).pad(4, 2, 3).centred();
    }

    /** How this fight is planned, then what the panel itself does. */
    static final class Settings extends Sheet
    {
        private static final Action[] STYLES = {Action.AUTO, Action.MELEE, Action.RANGED, Action.MAGIC};
        private static final Action[] GOALS = {Action.DPS, Action.BALANCED, Action.DEFENSIVE};
        private static final int[] LIMITS = {2, 4, 6, 8};
        private final Segments style, goal, limit;
        private final Column aim, amount;
        private final Row task, prayer, second, risk, tips, effects, sound, talk;
        private final Column food = new Column(0);
        private View view;

        Settings(Ui ui, View view, String version, Runnable openRisk, Runnable openTips)
        {
            super(ui, "Settings");
            this.view = view;
            style = new Segments(ui, "Attack style", 38, style(view), i -> ui.send(STYLES[i]),
                new int[]{Art.SWORDS, Art.ATTACK, Art.RANGED, Art.MAGIC}, 2, "Auto", "Melee", "Ranged", "Magic");
            goal = new Segments(ui, "Goal", 26, view.mode.ordinal(), i -> ui.send(GOALS[i]), "Max DPS", "Balanced", "Tanky");
            limit = new Segments(ui, "Most items to switch", 24, limit(view), i ->
                ui.send.accept(Action.LIMIT, String.valueOf(LIMITS[i])), "2", "4", "6", "8");
            aim = new Column(0);
            task = Row.toggle(ui, "On a Slayer task", "", view.task, () -> ui.send(Action.TASK));
            prayer = Row.toggle(ui, "Count damage prayers", "", view.prayer, () -> ui.send(Action.PRAYER));
            second = Row.toggle(ui, "Pack a second style", "", view.options.hybrid, () -> ui.send(Action.HYBRID));
            risk = Row.open(ui, "Wilderness risk", "", openRisk);
            tips = Row.open(ui, "Tips for this boss", "", openTips);
            effects = Row.toggle(ui, "Boss effects", "Moving scenery, hits and changes", !view.options.still, () -> ui.send(Action.EFFECTS));
            sound = Row.toggle(ui, "Click sound", "The game's own, at your volume", !view.options.quiet, () -> ui.send(Action.SOUND));
            talk = Row.toggle(ui, "Tips box", "At the bottom of the panel", !view.options.hush, () -> ui.send(Action.TALK));
            amount = inset(label(ui, "Most items to switch"), limit);
            body.with(new Heading("Attack style"), inset(style), new Heading("Goal"), inset(goal), aim,
                new Heading("Extras"), task, prayer, second, amount, risk, tips, new Heading("Panel"), talk, effects, sound,
                new Heading("Food and potions"), food,
                new Words(ui, "Feral Gear " + version + ". It never clicks, moves items or sends anything for you.", Type.SMALL, Tone.FAINT).pad(12, 4, 2).centred());
            update(view);
        }

        /** Only needed while the chatbox is closed or has no room. */
        void tips(boolean needed)
        {
            if (tips.isVisible() == needed) return;
            tips.setVisible(needed);
            revalidate();
        }

        private static int style(View v)
        {
            return v.style == null ? 0 : 1 + v.style.ordinal();
        }

        /** Your damage with each style, so nobody has to guess why one was picked. */
        static List<String> damage(View v)
        {
            if (v.styles == null || v.plan == null) return List.of();
            List<String> lines = new ArrayList<>();
            int best = 0;
            for (int i = 0; i < v.styles.length; i++) if (v.styles[i] > v.styles[best]) best = i;
            lines.add(Catalog.Style.values()[best].label);
            for (double dps : v.styles) lines.add(dps > 0 ? String.format(Locale.ROOT, "%.2f DPS", dps) : "-");
            return lines;
        }

        private static int limit(View v)
        {
            for (int i = 0; i < LIMITS.length; i++) if (v.options.swapLimit <= LIMITS[i]) return i;
            return LIMITS.length - 1;
        }

        @Override void update(View next)
        {
            view = next;
            style.choose(style(view));
            goal.choose(view.mode.ordinal());
            limit.choose(limit(view));
            for (Catalog.Style s : Catalog.Style.values())
            {
                Tap part = style.parts.get(1 + s.ordinal());
                part.setEnabled(view.fight.allows(s));
                part.hint(!part.isEnabled() ? s.label + " does not work here" : view.styles == null || view.styles[s.ordinal()] <= 0 ?
                    "Start with " + s.label.toLowerCase(Locale.ROOT) :
                    String.format(Locale.ROOT, "%.2f DPS with your best %s gear", view.styles[s.ordinal()], s.label.toLowerCase(Locale.ROOT)));
            }
            style.parts.get(0).hint("The best style for this boss");
            style.notes(damage(view));
            aim.removeAll();
            aim.add(caption(ui, view.mode == Planner.Mode.DPS ? "The most damage, whatever the defence." :
                view.mode == Planner.Mode.BALANCED ? "Gives up at most 5% damage for better defence." :
                "The best defence that keeps 85% of your damage."));
            boolean can = Slayer.supported(view.fight.name);
            task.setEnabled(can);
            task.set(view.task);
            task.say(!can ? "Never a Slayer task" : view.matched ? "This boss is your task" : view.task ? "Not your current task" : "Adds the task bonus");
            Catalog.Style used = view.plan == null ? view.style : view.plan.attack.style;
            String boost = used == null ? "None" : Combat.prayer(used, view.account.levels[Account.PRAYER]);
            prayer.set(view.prayer);
            prayer.say(boost.equals("None") ? "Your Prayer level has none for this style" : "Assumes " + boost.replace(" + ", " and "));
            second.set(view.options.hybrid);
            second.say(view.fight.second == null ? "This boss only needs one" : !view.options.hybrid ? "Gear for one style only" :
                view.kit.one ? "One set does best on both here" :
                view.fight.adaptive ? "Gear for two styles" : "Gear for " + view.kit.primary + " and " + view.kit.secondary);
            amount.setVisible(view.options.hybrid && view.fight.second != null);
            // Nobody can kill you for your gear outside the Wilderness.
            risk.setVisible(view.wild);
            risk.value(view.options.guard ? "Limited" : "No limit");
            int check = Check.open(view.supplies.checks, view.page == Page.SAVED).size();
            tips.value(check == 0 ? "" : Check.count(check));
            Options o = view.options;
            effects.set(!o.still);
            sound.set(!o.quiet);
            talk.set(!o.hush);
            food.removeAll();
            for (int id : o.supplies)
                food.add(Row.act(ui, Pantry.group(id), "Left out. Click to use it again", () -> ui.send.accept(Action.SUPPLY, String.valueOf(id))));
            if (o.supplies.length == 0) food.add(new Words(ui, "Using everything you own", Type.PLAIN, Tone.TEXT).pad(4, 4, 2).centred());
            food.add(caption(ui, "Right-click something in your bag to leave it out of every plan."));
            revalidate();
            repaint();
        }
    }

    /** What to check before leaving, then what is useful to know, written on parchment like a quest journal. */
    static final class Tips extends Sheet
    {
        Tips(Ui ui, View view)
        {
            super(ui, "Tips");
            body.pad(4, 2, 8, 2);
            update(view);
        }

        /** Everything there is to know about this trip, most useful first. */
        static List<String> know(View view)
        {
            Set<String> lines = new java.util.LinkedHashSet<>();
            for (Check c : view.supplies.checks) if (!c.counts()) lines.add(c.text);
            lines.add(view.kit.other == null ? view.boss.note : view.fight.hint);
            lines.addAll(view.supplies.notes);
            return new ArrayList<>(lines);
        }

        @Override void update(View view)
        {
            body.removeAll();
            Journal page = new Journal(ui);
            page.add(new Entry(view.fight.name, Entry.TITLE));
            List<Check> check = Check.open(view.supplies.checks, view.page == Page.SAVED);
            if (!check.isEmpty())
            {
                page.add(new Entry("Check before you go", Entry.PART));
                for (Check line : check) page.add(new Entry(line.text, Entry.WARN));
                page.add(new Entry("They stay here until they are settled. You can go without.", Entry.STEP));
            }
            page.add(new Entry("Good to know", Entry.PART));
            for (String line : know(view)) page.add(new Entry(line, Entry.PLAIN));
            body.add(page);
            revalidate();
            repaint();
        }
    }

    /** A sheet of the game's parchment. */
    static final class Journal extends Column
    {
        private final Ui ui;

        Journal(Ui ui)
        {
            super(0);
            this.ui = ui;
            pad(14, 13, 16, 12);
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            ui.art.paper(g, 0, 0, getWidth(), getHeight());
            g.dispose();
        }
    }

    /** One line in the journal, in ink. */
    static final class Entry extends Part implements Stack.Tall
    {
        static final int TITLE = 0, PART = 1, STEP = 2, WARN = 3, PLAIN = 4;
        private static final Color[] INK = {new Color(0x800000), new Color(0x000080), Color.BLACK, new Color(0xA01000), Color.BLACK};
        final String text;
        private final int kind;

        Entry(String text, int kind)
        {
            this.text = text;
            this.kind = kind;
            getAccessibleContext().setAccessibleName(text);
        }

        private java.awt.Font font()
        {
            return kind < STEP ? Type.BOLD : Type.PLAIN;
        }

        @Override public int heightFor(int width)
        {
            return Type.wrap(font(), text, width - inset()).size() * 15 + (kind == PART ? 9 : 6);
        }

        private int inset()
        {
            return kind < WARN ? 0 : 9;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int y = kind == PART ? 6 : 0;
            boolean first = true;
            for (String line : Type.wrap(font(), text, getWidth() - inset()))
            {
                int base = Type.middle(font(), y, 15);
                if (kind == TITLE) Type.ink(g, font(), line, (getWidth() - Type.width(font(), line)) / 2, base, INK[kind]);
                else Type.ink(g, font(), line, inset(), base, INK[kind]);
                if (first && kind >= WARN)
                {
                    g.setColor(INK[kind]);
                    g.fillRect(1, y + 7, 3, 3);
                }
                first = false;
                y += 15;
            }
            g.dispose();
        }
    }

    /** The loadout the player saved for this boss. */
    static final class Save extends Sheet
    {
        private boolean sure;
        private View view;

        Save(Ui ui, View view)
        {
            super(ui, "Saved gear");
            update(view);
        }

        static boolean same(View v)
        {
            Account a = v.account;
            return a.packKnown && a.wornKnown && v.saved.packSlots != null && v.saved.wornSlots != null &&
                java.util.Arrays.deepEquals(v.saved.packSlots, a.packSlots) &&
                java.util.Arrays.deepEquals(v.saved.wornSlots, a.wornSlots);
        }

        /** What cannot be saved yet, or null when everything has been seen. */
        static String partial(Account a)
        {
            return !a.savable() ? "Put something on first, or open your inventory so it can be checked." :
                !a.packKnown ? "Your bag has not been seen yet, so only worn gear is saved." :
                !a.wornKnown ? "Your worn gear has not been seen yet, so only the bag is saved." : null;
        }

        @Override void update(View next)
        {
            if (view != null && !next.saved.sameKit(view.saved)) sure = false;
            view = next;
            Account a = view.account;
            boolean kept = view.saved.occupied(), same = same(view);
            body.removeAll();
            String boss = view.fight.name;
            String line = !kept ? "Put on the gear you like for " + boss + " and pack your bag. Saving keeps both, with every slot." :
                same ? "What you have on now is exactly what you saved for " + boss + "." :
                sure ? "This replaces your saved " + boss + " loadout with what you have on now." :
                "You have a loadout for " + boss + ". What you have on now is different.";
            body.add(new Words(ui, line, Type.PLAIN, sure ? Tone.WARN : same ? Tone.GOOD : Tone.TEXT).pad(8, 4, 4).centred());
            String partial = partial(a);
            if (partial != null) body.add(new Words(ui, partial, Type.SMALL, Tone.WARN).pad(2, 4, 2).centred());
            Column buttons = new Column(3).pad(4, 6, 6, 6);
            if (sure) buttons.with(new Capsule(ui, "Replace it", Capsule.Kind.DANGER, () -> { sure = false; ui.send(Action.SAVE); }),
                new Capsule(ui, "Keep the old one", Capsule.Kind.MAIN, () -> { sure = false; update(view); }));
            else if (!same)
            {
                Capsule save = new Capsule(ui, kept ? "Replace with what I have on" : "Save what I have on", Capsule.Kind.MAIN, () ->
                {
                    if (!kept) { ui.send(Action.SAVE); return; }
                    sure = true;
                    update(view);
                });
                save.setEnabled(a.savable());
                buttons.add(save);
            }
            body.add(buttons);
            if (view.saves.size() > 1)
            {
                body.add(new Heading("Older loadouts"));
                for (String key : view.saves)
                    body.add(Row.act(ui, key, view.saved.encounter.equals(key) ? "In use" : "Click to use this one", () -> ui.send.accept(Action.LEGACY, key)));
            }
            body.with(new Heading("Gear I switch to"), swap());
            revalidate();
            repaint();
        }

        /** Pieces the player swaps in during the fight. They can light up in the inventory. */
        private Column swap()
        {
            int pieces = view.saved.swap.length;
            boolean marking = view.marking == Action.HIGHLIGHT;
            Column rows = new Column(3).pad(2, 6, 6, 6);
            rows.add(new Words(ui, pieces == 0 ? "Swap gear during the fight? Put those pieces on and save them. They light up in your inventory." :
                pieces + (pieces == 1 ? " piece" : " pieces") + " saved for " + view.fight.name + ".", Type.SMALL, Tone.SOFT).pad(2, 0, 4).centred());
            if (pieces > 0)
            {
                ItemGrid grid = new ItemGrid(ui, view);
                grid.switches(Profile.items(view.saved.swap));
                grid.settle();
                rows.with(grid, new Capsule(ui, marking ? "Stop highlighting" : "Highlight in my inventory",
                    Capsule.Kind.PLAIN, () -> ui.send(Action.HIGHLIGHT)));
            }
            Capsule take = new Capsule(ui, pieces == 0 ? "Save as switch gear" : "Replace switch gear",
                Capsule.Kind.PLAIN, () -> ui.send(Action.SWAP));
            take.setEnabled(view.account.wornKnown && !view.account.worn.isEmpty());
            rows.add(take);
            if (pieces > 0) rows.add(new Capsule(ui, "Delete switch gear", Capsule.Kind.DANGER, () -> ui.send(Action.CLEAR)));
            return rows;
        }
    }

    /** What a Wilderness trip could cost, and the limits the plan keeps to. */
    static final class Danger extends Sheet
    {
        private static final int[] BUDGETS = {25000, 100000, 250000, 500000, 1000000};
        private final Row guard, never;
        private final Segments budget, slots, which;
        private final Column limits, choice, result = new Column(0);
        private final Heading cost = new Heading("If a player kills you");
        private final Map<Integer, Long> worst = new java.util.LinkedHashMap<>();
        private View view;

        Danger(Ui ui, View view, Runnable never)
        {
            super(ui, "Wilderness risk");
            Options o = view.options;
            guard = Row.toggle(ui, "Limit what I risk", "", o.guard, () -> ui.send(Action.GUARD));
            budget = new Segments(ui, "Highest value for one item", 24, budget(o), i ->
                ui.send.accept(Action.BUDGET, String.valueOf(BUDGETS[i])), "25k", "100k", "250k", "500k", "1m");
            slots = new Segments(ui, "Expensive items allowed", 24, o.protectedSlots, i ->
                ui.send.accept(Action.SLOTS, String.valueOf(i)), "0", "1", "2", "3");
            limits = new Column(0).with(inset(label(ui, "Nothing worth more than"), budget, label(ui, "Except this many items"), slots));
            this.never = Row.open(ui, "Never bring", "", never);
            which = new Segments(ui, "Price", 26, 0, i -> estimate(), "This loadout", "On me now");
            choice = inset(which);
            body.with(guard, limits, this.never, cost, choice, result);
            update(view);
        }

        private static int budget(Options o)
        {
            for (int i = 0; i < BUDGETS.length; i++) if (o.budget == BUDGETS[i]) return i;
            return -1;
        }

        @Override void update(View next)
        {
            view = next;
            Options o = view.options;
            guard.set(o.guard);
            int free = view.risk.data.slots(o);
            guard.say(!view.wild ? "Only used at Wilderness bosses" : !o.guard ? "Your best gear, whatever it costs" :
                !view.risk.data.known ? "Checking prices and your skull" : free < o.protectedSlots ? "You are skulled or on a risky world, so nothing expensive" :
                "The plan stays inside these limits");
            limits.setVisible(o.guard);
            budget.choose(budget(o));
            slots.choose(o.protectedSlots);
            never.value(o.excluded.length == 0 ? "None" : o.excluded.length + (o.excluded.length == 1 ? " item" : " items"));
            estimate();
        }

        private void estimate()
        {
            // Prices are only read for Wilderness bosses, so the limits stand alone anywhere else.
            for (java.awt.Component c : new java.awt.Component[]{cost, choice, result}) c.setVisible(view.wild);
            result.removeAll();
            worst.clear();
            Column g = new Column(0);
            Risk.Data data = view.risk.data;
            Account a = view.account;
            boolean live = which.chosen() == 1;
            Map<Integer, Integer> items = live ? Risk.carried(a) : view.page == Page.SAVED ? saved(view.mine) : Risk.planned(a, view.kit);
            if (!data.known) g.add(new Words(ui, "Checking prices and your skull.", Type.PLAIN, Tone.SOFT).pad(8, 6, 8).centred());
            else if (live && (!a.packKnown || !a.wornKnown)) g.add(new Words(ui, "Open your inventory so it can be checked.", Type.PLAIN, Tone.WARN).pad(8, 6, 8).centred());
            else if (items.isEmpty()) g.add(new Words(ui, "Nothing to price.", Type.PLAIN, Tone.SOFT).pad(8, 6, 8).centred());
            else price(g, new Risk.Estimate(items, view.risk), data, live);
            result.add(g);
            if (!worst.isEmpty())
            {
                result.add(new Heading("Most at risk"));
                worst.forEach((id, value) -> result.add(new Pair(ui, data.label(id), brief(value), false)));
            }
            result.add(caption(ui, "An estimate. Check Items Kept on Death before you go: charges, repairs and level 20 rules can change it."));
            revalidate();
            repaint();
        }

        private void price(Column g, Risk.Estimate e, Risk.Data data, boolean live)
        {
            boolean partial = !e.uncertain.isEmpty() || e.overflow;
            int keep = data.highRisk || data.ultimate ? 0 : (data.skull ? 0 : 3) + (data.prayer ? 1 : 0);
            String state = (data.highRisk ? "High-risk world" : data.ultimate ? "Ultimate Ironman" : data.skull ? "Skulled" : "No skull") +
                (data.prayer ? ", Protect Item on" : "");
            e.losses(keep).entrySet().stream().limit(3).forEach(l -> worst.put(l.getKey(), l.getValue()));
            g.add(new Loss(ui, (partial ? "at least " : "") + brief(e.exposed(keep)), state + (keep > 0 ? ", keeps " + keep : ", keeps nothing")));
            if (!data.highRisk && !data.ultimate && !partial && !e.ranked.isEmpty())
                g.with(new Pair(ui, "Without a skull", brief(e.exposed(3)), !data.skull && !data.prayer),
                    new Pair(ui, "Without, item protected", brief(e.exposed(4)), !data.skull && data.prayer),
                    new Pair(ui, "Skulled", brief(e.exposed(0)), data.skull && !data.prayer),
                    new Pair(ui, "Skulled, item protected", brief(e.exposed(1)), data.skull && data.prayer));
            if (e.deepRepairs > 0) g.with(new Pair(ui, "Repairs below level 20", brief(e.shallowRepairs), false),
                new Pair(ui, "Repairs above level 20", brief(e.deepRepairs), false));
            if (live && !data.nativeGuide.isBlank()) g.add(new Pair(ui, "The game's own figure", data.nativeGuide.replaceAll("<[^>]*>", ""), false));
            if (!e.conflicts.isEmpty()) g.add(note("On your never bring list: " + names(e.conflicts, data)));
            if (!e.uncertain.isEmpty()) g.add(note("Not in the total: " + names(e.uncertain, data)));
            // Only a saved loadout does not know what was in its pouch.
            if (!live && view.page == Page.SAVED && e.amounts.keySet().stream().anyMatch(Risk::pouch)) g.add(note("Runes inside a pouch are not counted."));
        }

        private Words note(String text)
        {
            return new Words(ui, text, Type.SMALL, Tone.WARN).pad(5, 6, 3).centred();
        }

        private static Map<Integer, Integer> saved(Profile.Setup kit)
        {
            Map<Integer, Integer> all = new java.util.TreeMap<>(Profile.items(kit.gear));
            Profile.items(kit.pack).forEach((id, n) -> Account.add(all, id, n));
            return all;
        }

        private static String names(List<Integer> ids, Risk.Data data)
        {
            List<Integer> first = ids.stream().distinct().limit(5).collect(Collectors.toList());
            long more = ids.stream().distinct().count() - first.size();
            return first.stream().map(data::label).collect(Collectors.joining(", ")) + (more > 0 ? " and " + more + " more" : "") + ".";
        }
    }

    /** The one figure that matters. */
    static final class Loss extends Part implements Stack.Tall
    {
        final String amount, state;
        private final Ui ui;

        Loss(Ui ui, String amount, String state)
        {
            this.ui = ui;
            this.amount = amount;
            this.state = state;
            getAccessibleContext().setAccessibleName("You would lose " + amount + ". " + state);
        }

        @Override public int heightFor(int width)
        {
            return 58;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth(), h = getHeight();
            ui.lit(g, look -> ui.art.button(g, 2, 4, w - 4, h - 8, false, false, look));
            Ui.centre(g, ui.art.icon(Art.SKULL), 7, 4, 34, h - 8);
            int middle = 40 + (w - 44) / 2;
            Type.centre(g, Type.SMALL, "You would lose", middle, Type.middle(Type.SMALL, 8, 12), Ui.SOFT);
            Type.centre(g, Type.BOLD, amount, middle, Type.middle(Type.BOLD, 20, 16), Ui.YELLOW);
            Type.centre(g, Type.SMALL, Type.fit(Type.SMALL, state, w - 48), middle, Type.middle(Type.SMALL, 36, 12), Ui.SOFT);
            g.dispose();
        }
    }

    static final class Pair extends Part implements Stack.Tall
    {
        final String label, value;
        private final boolean now;

        Pair(Ui ui, String label, String value, boolean now)
        {
            this.label = label;
            this.value = value;
            this.now = now;
            getAccessibleContext().setAccessibleName(label + ", " + value + (now ? ", now" : ""));
        }

        @Override public int heightFor(int width)
        {
            return 17;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth(), h = getHeight(), end = w - 6 - Type.width(Type.PLAIN, value);
            java.awt.Font font = Type.width(Type.PLAIN, label) <= end - 14 ? Type.PLAIN : Type.SMALL;
            Type.draw(g, font, Type.fit(font, label, end - 14), 6, Type.middle(font, 0, h), now ? Ui.WHITE : Ui.ORANGE);
            Type.draw(g, Type.PLAIN, value, end, Type.middle(Type.PLAIN, 0, h), now ? Ui.WHITE : Ui.YELLOW);
            g.dispose();
        }
    }

    /** Items that never go to the Wilderness, whatever the limits say. */
    static final class Never extends Sheet
    {
        private static final int SHOWN = 24;
        private final Field query;
        private final Column results = new Column(0);
        private final Row back;
        private View view;

        Never(Ui ui, View view, Runnable back)
        {
            super(ui, "Never bring");
            this.view = view;
            this.back = Row.act(ui, "< Back to risk", "", back);
            query = new Field(ui, "Search your items", "", text -> search());
            add(query);
            body.add(results);
            search();
        }

        @Override int fixed()
        {
            return TOP + 31;
        }

        @Override void opened()
        {
            query.input.requestFocusInWindow();
        }

        @Override public void doLayout()
        {
            super.doLayout();
            query.setBounds(Art.COLUMN + 3, TOP + 1, Art.INSIDE - 6, 24);
        }

        @Override void update(View next)
        {
            view = next;
            search();
        }

        private void search()
        {
            Set<Integer> blocked = new HashSet<>();
            for (int id : view.options.excluded) blocked.add(id);
            Set<Integer> owned = new HashSet<>(view.account.stock.keySet());
            owned.addAll(blocked);
            List<Integer> all = new ArrayList<>(owned);
            all.sort(Comparator.comparingInt((Integer id) -> blocked.contains(id) ? 0 : view.risk.excluded(id) ? 1 : 2)
                .thenComparing(id -> view.risk.data.label(id)).thenComparingInt(id -> id));
            String text = query.input.getText().toLowerCase(Locale.ROOT).trim();
            boolean number = !text.isEmpty() && text.chars().allMatch(Character::isDigit);
            List<Integer> found = new ArrayList<>();
            for (int id : all)
            {
                // An exact item ID stays reachable even when many longer ones match first.
                if (number && Integer.toString(id).equals(text)) found.add(0, id);
                else if (text.isEmpty() || number && Integer.toString(id).contains(text) ||
                    view.risk.data.label(id).toLowerCase(Locale.ROOT).contains(text)) found.add(id);
            }
            results.removeAll();
            results.with(back, caption(ui, "Ticked items stay home on every Wilderness trip."));
            if (found.isEmpty()) results.add(new Words(ui, "None of your items match.", Type.PLAIN, Tone.TITLE).pad(14, 4, 4).centred());
            else
            {
                for (int id : found.subList(0, Math.min(SHOWN, found.size())))
                {
                    boolean exact = blocked.contains(id), other = !exact && view.risk.excluded(id);
                    Row row = Row.toggle(ui, view.risk.data.label(id), other ? "Another version is on the list" : "", exact || other,
                        () -> ui.send.accept(Action.EXCLUDE, String.valueOf(id)));
                    row.hint(view.risk.data.label(id) + "\nItem " + id);
                    row.setEnabled(!other);
                    results.add(row);
                }
                if (found.size() > SHOWN) results.add(caption(ui, "Type more to see the other " + (found.size() - SHOWN) + "."));
            }
            results.revalidate();
            revalidate();
            repaint();
        }
    }
}
