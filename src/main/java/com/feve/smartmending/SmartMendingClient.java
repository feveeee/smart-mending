package com.feve.smartmending;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Smart Mending: draws a small label above every slot of uku's Armor HUD.
 *  - piece with Mending    -> number of Bottles o' Enchanting needed to reach the target durability
 *  - piece without Mending -> red cross
 *
 * Maths: a bottle gives 3..11 XP (avg 7); Mending repairs 2 durability per XP -> avg 14 per bottle.
 */
public class SmartMendingClient implements ClientModInitializer {

    // uku's Armor HUD layout (GUI pixels)
    private static final int SLOT_STEP = 20;
    private static final int SLOT_SIZE = 22;
    private static final int HOTBAR_OFFSET = 98;
    private static final int OFFHAND_OFFSET = 29;
    private static final int ATTACK_INDICATOR_OFFSET = 23;

    private static final double DURABILITY_PER_BOTTLE = 7.0 * 2.0;
    private static final int[] TARGETS = {50, 75, 90, 100};

    private static final EquipmentSlot[] HEAD_FIRST = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] FEET_FIRST = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private static SmartMendingConfig cfg;
    private static boolean enabled = true;
    private static KeyBinding toggleKey;
    private static KeyBinding targetKey;

    @Override
    public void onInitializeClient() {
        cfg = SmartMendingConfig.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("smartmending", "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.smartmending.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        targetKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.smartmending.target", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) enabled = !enabled;
            while (targetKey.wasPressed()) {
                cfg.targetPercent = nextTarget(cfg.targetPercent);
                cfg.save();
            }
        });

        // Drawn right after the hotbar element, i.e. on top of uku's widget.
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                Identifier.of("smartmending", "labels"),
                (ctx, tickCounter) -> render(ctx));
    }

    private static int nextTarget(int current) {
        for (int t : TARGETS) if (t > current) return t;
        return TARGETS[0];
    }

    private static boolean hasMending(ItemStack stack) {
        for (RegistryEntry<Enchantment> e : stack.getEnchantments().getEnchantments()) {
            if (e.matchesKey(Enchantments.MENDING)) return true;
        }
        return false;
    }

    /** Which slots uku's widget shows, in left-to-right order. */
    private static List<EquipmentSlot> shownSlots(ClientPlayerEntity player) {
        EquipmentSlot[] order = cfg.reversed ? HEAD_FIRST : FEET_FIRST;
        boolean anyPresent = false;
        for (EquipmentSlot s : order) if (!player.getEquippedStack(s).isEmpty()) anyPresent = true;

        List<EquipmentSlot> out = new ArrayList<>();
        for (EquipmentSlot s : order) {
            boolean present = !player.getEquippedStack(s).isEmpty();
            switch (cfg.widgetShown) {
                case ALWAYS -> out.add(s);
                case IF_ANY_PRESENT -> { if (anyPresent) out.add(s); }
                case NOT_EMPTY -> { if (present) out.add(s); }
            }
        }
        return out;
    }

    /** How far uku's widget is pushed away from the hotbar by the offhand slot / attack indicator. */
    private static int hotbarShift(MinecraftClient mc, ClientPlayerEntity player, boolean widgetOnLeft) {
        if (cfg.offhandSlotBehavior == SmartMendingConfig.OffhandSlotBehavior.ALWAYS_IGNORE) return 0;

        boolean rightHanded = player.getMainArm() == Arm.RIGHT;
        boolean offhandOnLeft = rightHanded;      // offhand slot sits opposite the main hand
        boolean indicatorOnLeft = !rightHanded;   // attack indicator sits on the main-hand side

        int shift = 0;
        if (widgetOnLeft == offhandOnLeft) {
            boolean leaveSpace = cfg.offhandSlotBehavior == SmartMendingConfig.OffhandSlotBehavior.ALWAYS_LEAVE_SPACE;
            if (leaveSpace || !player.getOffHandStack().isEmpty()) shift = OFFHAND_OFFSET;
        }
        if (widgetOnLeft == indicatorOnLeft
                && mc.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
            shift = Math.max(shift, ATTACK_INDICATOR_OFFSET);
        }
        return shift;
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (!enabled || player == null || mc.options.hudHidden) return;

        List<EquipmentSlot> slots = shownSlots(player);
        if (slots.isEmpty()) return;

        boolean left = cfg.side == SmartMendingConfig.Side.LEFT;
        int screenW = mc.getWindow().getScaledWidth();
        int screenH = mc.getWindow().getScaledHeight();
        int center = screenW / 2;

        int width = (slots.size() - 1) * SLOT_STEP + SLOT_SIZE;
        int shift = hotbarShift(mc, player, left);
        int x0 = left
                ? center - HOTBAR_OFFSET - shift - cfg.offsetX - width
                : center + HOTBAR_OFFSET + shift + cfg.offsetX;
        int y0 = screenH - SLOT_SIZE;

        x0 += cfg.nudgeX;
        y0 += cfg.nudgeY;

        TextRenderer font = mc.textRenderer;
        int textY = y0 - 9 - cfg.labelGap;

        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = player.getEquippedStack(slots.get(i));
            if (stack.isEmpty() || !stack.isDamageable()) continue;

            int slotCenterX = x0 + i * SLOT_STEP + SLOT_SIZE / 2;
            Text label;
            int color;

            if (!hasMending(stack)) {
                label = Text.literal("X").formatted(Formatting.BOLD);
                color = 0xFFFF3030;
            } else {
                int max = stack.getMaxDamage();
                int current = max - stack.getDamage();
                int goal = (int) Math.ceil(max * (cfg.targetPercent / 100.0));
                int missing = Math.max(0, goal - current);
                int bottles = (int) Math.ceil(missing / DURABILITY_PER_BOTTLE);

                if (bottles == 0) {
                    label = Text.literal("OK");
                    color = 0xFF55FF55;
                } else {
                    label = Text.literal(String.valueOf(bottles));
                    int pct = Math.round(100f * current / max);
                    color = pct < 50 ? 0xFFFF5555 : 0xFFFFFF55;
                }
            }

            ctx.drawText(font, label, slotCenterX - font.getWidth(label) / 2, textY, color, true);
        }
    }
}
