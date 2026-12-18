package com.feve.smartmending;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * config/smartmending.json
 *
 * The first block mirrors the settings of uku's Armor HUD with the same names.
 * Copy your values from uku's config so the labels line up with its slots.
 */
public class SmartMendingConfig {

    public enum Side { LEFT, RIGHT }
    public enum WidgetShown { ALWAYS, IF_ANY_PRESENT, NOT_EMPTY }
    public enum OffhandSlotBehavior { ALWAYS_IGNORE, ADHERE, ALWAYS_LEAVE_SPACE }

    // ---- mirrors uku's Armor HUD (anchor HOTBAR only) ----
    public Side side = Side.LEFT;
    public int offsetX = 0;
    public WidgetShown widgetShown = WidgetShown.NOT_EMPTY;
    public OffhandSlotBehavior offhandSlotBehavior = OffhandSlotBehavior.ADHERE;
    /** true  -> left to right: helmet, chestplate, leggings, boots. false -> the opposite. */
    public boolean reversed = true;

    // ---- Smart Mending's own settings ----
    /** Extra distance (px) between the top of the slot and the label. Raise it if labels overlap uku's warning icon. */
    public int labelGap = 12;
    /** Fine-tune alignment if the labels are a pixel or two off. */
    public int nudgeX = 0;
    public int nudgeY = 0;
    /** Durability (in %) each mending piece should reach. Cycled in game with the K key. */
    public int targetPercent = 90;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("smartmending.json");
    }

    public static SmartMendingConfig load() {
        SmartMendingConfig c = null;
        try {
            if (Files.exists(path())) {
                try (Reader r = Files.newBufferedReader(path())) {
                    c = GSON.fromJson(r, SmartMendingConfig.class);
                }
            }
        } catch (Exception ignored) {
            // broken file -> fall back to defaults
        }
        if (c == null) c = new SmartMendingConfig();
        if (c.side == null) c.side = Side.LEFT;
        if (c.widgetShown == null) c.widgetShown = WidgetShown.NOT_EMPTY;
        if (c.offhandSlotBehavior == null) c.offhandSlotBehavior = OffhandSlotBehavior.ADHERE;
        c.targetPercent = Math.max(1, Math.min(100, c.targetPercent));
        c.save();
        return c;
    }

    public void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(this, w);
        } catch (Exception ignored) {
        }
    }
}
