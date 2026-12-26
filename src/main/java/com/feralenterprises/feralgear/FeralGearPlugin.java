package com.feralenterprises.feralgear;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SpritePixels;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(name = "Feral Gear", internalName = "feral-gear", description = "Plan equipment, supplies and swaps from your bank")
@PluginDependency(BankTagsPlugin.class)
public final class FeralGearPlugin extends Plugin
{
    private static final Logger LOG = LoggerFactory.getLogger(FeralGearPlugin.class);
    /** The largest pile that has its own picture in the game. */
    private static final int MOST = 10000;
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ItemManager items;
    @Inject private ClientToolbar toolbar;
    @Inject private OverlayManager overlays;
    @Inject private PluginManager plugins;
    @Inject private BankTagsService tagService;
    @Inject private TagManager tagManager;
    @Inject private ScheduledExecutorService executor;
    @Inject private Gson gson;

    private final SwapOverlay overlay = new SwapOverlay();
    private final Map<Integer, BufferedImage> icons = new HashMap<>();
    private final Map<Integer, String> names = new HashMap<>();
    // Client thread only. Keep the last published items, not the entire bank.
    private Map<Integer, BufferedImage> lastSprites = Map.of();
    private Map<Integer, String> lastLabels = Map.of();
    private Map<Integer, Integer> lastAmounts = Map.of();
    private CompletableFuture<Void> queue = CompletableFuture.completedFuture(null);
    private NavigationButton navigation;
    private GearPanel panel;
    private Catalog catalog;
    private Session session;
    private BankViews views;
    private PrePotHeadings prepHeadings;
    private BankRail rail;
    private LiveReader reader;
    private RiskReader riskReader;
    private Risk.Data prices = Risk.Data.EMPTY;
    private Session.View displayed;
    private Account previous;
    private String status;
    @Inject private net.runelite.client.config.ConfigManager config;
    private volatile long retryGeneration = -1;
    private boolean tags;
    private volatile boolean running;
    private volatile long generation;
    private long hash = -1;
    private long panelGeneration = -1;
    private volatile long bankEpoch;
    private long displayedEpoch = -1, panelBankEpoch = -1;

    @Override protected void startUp()
    {
        catalog = new Catalog();
        Filepath directory = null;
        try
        {
            directory = getPluginDirectory();
        }
        catch (IOException ex)
        {
            LOG.warn("Feral Gear storage unavailable", ex);
        }
        session = new Session(catalog, new AccountStore(directory, gson, catalog));
        views = new BankViews(BankViews.connect(tagService, tagManager, config));
        prepHeadings = new PrePotHeadings(client, views);
        overlays.add(prepHeadings);
        rail = new BankRail(client, this::toggle);
        panel = new GearPanel(catalog, this::act, icons::get, names::get);
        panel.ahead = true;
        panel.ui.click = this::click;
        GearPanel shown = panel;
        panel.ui.sculptor = look ->
        {
            Sculptor sculptor = new Sculptor(client, look, (boss, figure) -> SwingUtilities.invokeLater(() -> shown.shape(boss, figure)));
            clientThread.invokeLater(() ->
            {
                if (!running || shown != panel) return true;
                return client.getGameState().getState() >= GameState.LOGIN_SCREEN.getState() && sculptor.work();
            });
        };
        navigation = NavigationButton.builder().tooltip("Feral Gear").icon(Look.crest()).panel(panel).build();
        toolbar.addNavigation(navigation);
        overlays.add(overlay);
        generation++;
        status = null;
        running = true;
        dress(panel);
    }

    @Override protected void shutDown()
    {
        running = false;
        generation++;
        submit(session::logout);
        toolbar.removeNavigation(navigation);
        SwingUtilities.invokeLater(panel::dispose);
        overlays.remove(overlay);
        overlays.remove(prepHeadings);
        overlay.marks = Map.of();
        BankViews oldViews = views;
        BankRail oldRail = rail;
        LiveReader oldReader = reader;
        clientThread.invokeLater(() ->
        {
            oldRail.clear();
            oldViews.clear(oldReader != null && oldReader.banking() && tagsActive());
        });
        hash = -1;
        previous = null;
        reader = null;
        riskReader = null;
        prices = Risk.Data.EMPTY;
        displayed = null;
        lastSprites = Map.of();
        lastLabels = Map.of();
        lastAmounts = Map.of();
        icons.clear();
        names.clear();
    }

    /** The game's own click. It follows the player's sound volume, and stays quiet when that is off. */
    private void click()
    {
        Session.View shown = panel.currentView();
        if (shown != null && shown.options.quiet) return;
        clientThread.invokeLater(() ->
        {
            if (client.getGameState() == GameState.LOGGED_IN) client.playSoundEffect(SoundEffectID.INTERFACE_SELECT1);
        });
    }

    /**
     * Ask the running game for its interface pieces. They come out of the player's own copy of the game a few at a time,
     * and never leave memory. Pieces this game version does not have are given up after a while.
     */
    private void dress(GearPanel target)
    {
        java.util.List<Integer> wanted = new java.util.ArrayList<>(Art.wanted());
        int[] rounds = {0};
        clientThread.invokeLater(() ->
        {
            if (!running || target != panel) return true;
            if (client.getGameState().getState() < GameState.LOGIN_SCREEN.getState()) return false;
            Map<Integer, BufferedImage> found = new HashMap<>();
            for (int i = wanted.size() - 1; i >= 0 && found.size() < 60; i--)
            {
                BufferedImage piece = piece(wanted.get(i));
                if (piece == null) continue;
                found.put(wanted.remove(i), piece);
            }
            if (!found.isEmpty()) SwingUtilities.invokeLater(() -> target.art(found));
            return wanted.isEmpty() || found.isEmpty() && ++rounds[0] > 500;
        });
    }

    /** One picture on its whole canvas. The game stores them without their empty edges. */
    private BufferedImage piece(int id)
    {
        SpritePixels[] all = client.getSprites(client.getIndexSprites(), id, 0);
        if (all == null || all.length == 0 || all[0] == null || all[0].getWidth() <= 0 || all[0].getHeight() <= 0) return null;
        SpritePixels cut = all[0];
        BufferedImage whole = new BufferedImage(Math.max(cut.getMaxWidth(), cut.getOffsetX() + cut.getWidth()),
            Math.max(cut.getMaxHeight(), cut.getOffsetY() + cut.getHeight()), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = whole.createGraphics();
        g.drawImage(cut.toBufferedImage(), cut.getOffsetX(), cut.getOffsetY(), null);
        g.dispose();
        return whole;
    }

    private boolean tagsActive()
    {
        return tagService instanceof BankTagsPlugin && plugins.isPluginActive((BankTagsPlugin) tagService)
            && config.getConfig(net.runelite.client.plugins.banktags.BankTagsConfig.class).tabs();
    }

    @Subscribe public void onGameStateChanged(GameStateChanged event)
    {
        GameState state = event.getGameState();
        if (running && state != GameState.LOGGED_IN && state != GameState.LOADING) disconnect();
    }

    @Subscribe public void onWidgetClosed(WidgetClosed event)
    {
        if (running && event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload())
        {
            // This event is synchronous with the bank close script. The native
            // TabInterface will clear its own selection in either subscriber order.
            bankEpoch++;
            previous = null;
            if (reader != null) reader.bankClosed();
            rail.unload();
            views.unload();
        }
    }

    private void disconnect()
    {
        if (hash == -1) return;
        generation++;
        hash = -1;
        reader = null;
        riskReader = null;
        prices = Risk.Data.EMPTY;
        previous = null;
        displayed = null;
        lastSprites = Map.of();
        lastLabels = Map.of();
        lastAmounts = Map.of();
        status = null;
        bankEpoch++;
        rail.unload();
        views.unload();
        overlay.marks = Map.of();
        submit(session::logout);
        GearPanel target = panel;
        SwingUtilities.invokeLater(() ->
        {
            icons.clear();
            names.clear();
            target.showView(null);
        });
    }

    @Subscribe public void onBeforeRender(net.runelite.api.events.BeforeRender event)
    {
        if (running)
        {
            try { rail.layout(); }
            catch (RuntimeException ex) { reportRailFailure(ex); }
        }
    }

    private void reportRailFailure(RuntimeException ex)
    {
        LOG.warn("Feral Gear paused the bank rail until the bank widgets rebuild", ex);
    }

    private void updateRail(Session.View view)
    {
        try { rail.update(view, views); }
        catch (RuntimeException ex) { reportRailFailure(ex); }
    }

    private void waiting(String message)
    {
        if (message.equals(status)) return;
        status = message;
        long token = generation;
        GearPanel target = panel;
        SwingUtilities.invokeLater(() ->
        {
            if (running && token == generation) target.waiting(message);
        });
    }

    @Subscribe public void onGameTick(GameTick event)
    {
        if (!running) return;
        long current = LiveReader.identity(client);
        if (current != hash)
        {
            disconnect();
            if (current == -1) return;
            hash = current;
            reader = new LiveReader(client, items, catalog);
            riskReader = new RiskReader(client, items);
        }
        if (hash == -1)
        {
            if (client.getGameState() == GameState.LOGGED_IN && client.getLocalPlayer() != null)
                waiting(client.getAccountHash() == -1 ? "Waiting for RuneLite account ID." :
                    "Temporary world. Switch to a regular world.");
            else if (status != null) waiting("Log in on a regular world to start planning.");
            return;
        }
        if (retryGeneration == generation)
        {
            retryGeneration = -1;
            previous = null;
            if (displayed == null) waiting("Plan update failed. Retrying.");
        }
        long scanStart = System.nanoTime();
        Account snapshot;
        try { snapshot = reader.sample(hash); }
        catch (RuntimeException ex)
        {
            if (previous != null || status == null) LOG.warn("Feral Gear account read failed", ex);
            previous = null;
            waiting("Account read failed. Retrying.");
            return;
        }
        if (displayed == null) waiting(snapshot == null ? "Waiting for account levels." :
            snapshot.checkingBank ? "Checking bank…" :
            snapshot.open ? "Bank read. Planning gear..." : "Reading account...");

        boolean available = tagsActive();
        if (snapshot == null || !snapshot.open || !available)
        {
            if (available && reader.banking()) views.clear(true);
            else views.unload();
            rail.clear();
        }
        else if (displayed != null && displayedEpoch == bankEpoch && displayed.account.open) updateRail(displayed);
        if (snapshot == null) return;
        long pricingStart = System.nanoTime();
        Risk.Data risk = riskReader.read(snapshot, displayed);
        long priced = System.nanoTime();
        if (LOG.isDebugEnabled() && (priced - scanStart > 5000000L || risk != prices))
            LOG.debug("Feral Gear scan {} us, prices {} us, distinct items {}", (pricingStart-scanStart)/1000,
                (priced-pricingStart)/1000, snapshot.stock.size());
        long now = System.currentTimeMillis();
        if (risk == prices && tags == available && previous == snapshot && !session.retryDue(now)) return;
        prices = risk;
        previous = snapshot;
        tags = available;
        Session active = session;
        long token = generation;
        long observationEpoch = bankEpoch;
        submit(() ->
        {
            long start = System.nanoTime();
            Session.View view = active.observe(key(current), snapshot, available, now, risk);
            if (LOG.isDebugEnabled()) LOG.debug("Feral Gear queue {} us, plan and storage {} us",
                (start-priced)/1000, (System.nanoTime()-start)/1000);
            publish(token, observationEpoch, view);
        });
    }

    private static String key(long hash)
    {
        try
        {
            byte[] bytes = Long.toString(hash).getBytes(StandardCharsets.UTF_8);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes));
        }
        catch (NoSuchAlgorithmException ex)
        {
            throw new IllegalStateException(ex);
        }
    }

    private synchronized void submit(Runnable action)
    {
        long token = generation;
        queue = queue.thenRunAsync(action, executor).exceptionally(error ->
        {
            retryGeneration = token;
            LOG.warn("Feral Gear could not update the plan", error);
            return null;
        });
    }

    private void act(Session.Action action, String value)
    {
        long token = panelGeneration;
        long actionEpoch = panelBankEpoch;
        Session.View shown = panel.currentView();
        Session active = session;
        submit(() ->
        {
            if (!running || token != generation) return;
            Session.View updated = active.actFromPanel(action, value, shown);
            // A bank close invalidates the old widgets, but an accepted setting still needs a fresh view.
            if (actionEpoch != bankEpoch) retryGeneration = token;
            else publish(token, actionEpoch, updated);
        });
    }

    // After Bank Tags has set the title. The Bank plugin may append the value before or after this.
    @Subscribe(priority = -1) public void onScriptPostFired(net.runelite.api.events.ScriptPostFired event)
    {
        if (!running || event.getScriptId() != net.runelite.api.ScriptID.BANKMAIN_FINISHBUILDING) return;
        net.runelite.api.widgets.Widget title = client.getWidget(InterfaceID.Bankmain.TITLE);
        if (title == null) return;
        String shown = title.getText(), wanted = views.title(shown);
        if (wanted != null && !wanted.equals(shown)) title.setText(wanted);
    }

    @Subscribe public void onMenuOpened(net.runelite.api.events.MenuOpened event)
    {
        if (!running || displayed == null || displayedEpoch != bankEpoch || reader == null || !reader.banking() ||
            !tagsActive()) return;
        BankMenu.attach(client, event.getMenuEntries(), displayed.shelf, items::canonicalize, this::shelve);
    }

    /** Client thread. Adds or removes one item, with its other doses, on the Pre-Pot shelf. */
    private void shelve(int id)
    {
        if (!running || displayed == null) return;
        Session.Action action = displayed.shelf.extras.contains(id) ? Session.Action.UNSHELF : Session.Action.SHELF;
        String ids = BankMenu.family(id, this::plainName).stream().map(String::valueOf)
            .collect(java.util.stream.Collectors.joining(","));
        long token = generation, epoch = bankEpoch;
        Session active = session;
        submit(() ->
        {
            if (!running || token != generation) return;
            Session.View updated = active.act(action, ids);
            if (epoch != bankEpoch) retryGeneration = token;
            else publish(token, epoch, updated);
        });
    }

    /** Null for bank notes, placeholders and unused IDs. */
    private String plainName(int id)
    {
        try
        {
            net.runelite.api.ItemComposition item = items.getItemComposition(id);
            return item.getNote() == -1 && item.getPlaceholderTemplateId() == -1 ? item.getName() : null;
        }
        catch (RuntimeException unavailable)
        {
            return null;
        }
    }

    private void toggle(boolean prep)
    {
        long token = generation;
        long clickEpoch = bankEpoch;
        clientThread.invokeLater(() ->
        {
            if (!running || token != generation || clickEpoch != bankEpoch || displayedEpoch != bankEpoch ||
                displayed == null || reader == null ||
                !displayed.account.open || !reader.banking() || LiveReader.identity(client) != hash || !tagsActive()) return;
            views.toggle(true, prep, displayed);
            updateRail(displayed);
        });
    }

    private void publish(long token, long epoch, Session.View view)
    {
        if (view == null || !running || token != generation) return;
        clientThread.invokeLater(() ->
        {
            if (!running || token != generation || epoch != bankEpoch || hash == -1 ||
                hash != LiveReader.identity(client)) return;
            if (view.pricing && price(token, epoch, view)) return;
            displayedEpoch = epoch;
            displayed = view;
            status = null;
            overlay.marks = view.marks();
            updatePanel(token, epoch, view);
            boolean open = reader.banking() && view.account.open;
            boolean enabled = tagsActive();
            views.sync(enabled, open ? view : null);
            if (open && enabled) updateRail(view);
            else rail.clear();
        });
    }

    /** Client thread. Reads the prices for a Wilderness boss that was just chosen, so its gear arrives with it. False when it has to wait for a tick. */
    private boolean price(long token, long epoch, Session.View view)
    {
        Account snapshot = previous;
        if (snapshot == null || riskReader == null) return false;
        Risk.Data risk = riskReader.read(snapshot, view);
        if (!risk.known) return false;
        prices = risk;
        Session active = session;
        String owner = key(hash);
        boolean available = tags;
        long now = System.currentTimeMillis();
        submit(() -> publish(token, epoch, active.observe(owner, snapshot, available, now, risk)));
        return true;
    }

    /** Every item the panel can show for this view, with its largest stack. */
    static Map<Integer, Integer> amounts(Session.View view)
    {
        Map<Integer, Integer> amounts = new HashMap<>();
        java.util.function.BiConsumer<Integer, Integer> add = (id, n) -> amounts.merge(id, Math.min(n, MOST), Math::max);
        view.supplies.pack.forEach(add);
        view.supplies.inside.forEach(add);
        view.supplies.prepot.forEach(add);
        for (Planner.Plan plan : new Planner.Plan[]{view.plan, view.kit.swap})
            if (plan != null) plan.equipment.values().forEach(item -> add.accept(item.id, view.kit.amount(item)));
        for (int[][] rows : new int[][][]{view.mine.gear, view.mine.pack, view.saved.swap}) Profile.items(rows).forEach(add);
        return amounts;
    }

    private void updatePanel(long token, long epoch, Session.View view)
    {
        Map<Integer, Integer> amounts = amounts(view);
        Map<Integer, String> labels = new HashMap<>();
        Map<Integer, BufferedImage> sprites = new HashMap<>();
        GearPanel target = panel;
        for (Map.Entry<Integer, Integer> entry : amounts.entrySet())
        {
            int id = entry.getKey(), amount = entry.getValue();
            try
            {
                if (lastSprites.containsKey(id) && lastAmounts.getOrDefault(id, 0) == amount)
                {
                    labels.put(id, lastLabels.get(id));
                    sprites.put(id, lastSprites.get(id));
                    continue;
                }
                labels.put(id, items.getItemComposition(id).getName());
                // The game draws a hundred arrows as a bundle. The panel writes the number itself.
                net.runelite.client.util.AsyncBufferedImage sprite = items.getImage(id, amount, false);
                if (sprite == null) continue;
                sprites.put(id, sprite);
                sprite.onLoaded(target::repaint);
            }
            catch (RuntimeException ex) { LOG.debug("Feral Gear sprite unavailable for {}", id, ex); }
        }
        lastSprites = sprites;
        lastLabels = labels;
        lastAmounts = amounts;
        SwingUtilities.invokeLater(() ->
        {
            if (!running || token != generation || epoch != bankEpoch) return;
            panelBankEpoch = epoch;
            names.clear();
            names.putAll(labels);
            icons.clear();
            icons.putAll(sprites);
            panelGeneration = token;
            long start = System.nanoTime();
            target.showView(view);
            if (LOG.isDebugEnabled()) LOG.debug("Feral Gear Swing update {} us", (System.nanoTime()-start)/1000);
        });
    }
}
