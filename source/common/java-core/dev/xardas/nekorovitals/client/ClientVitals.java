package dev.xardas.nekorovitals.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.xardas.nekorovitals.ItemMatch;
import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.thirst.DrinkPayload;
import dev.xardas.nekorovitals.thirst.ThirstConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Thirst and temperature as the server sent them, and the HUD that shows them. */
public final class ClientVitals {
    private static final ResourceLocation THIRST_EMPTY = NekoroVitals.id("hud/thirst_empty");
    private static final ResourceLocation THIRST_HALF = NekoroVitals.id("hud/thirst_half");
    private static final ResourceLocation THIRST_FULL = NekoroVitals.id("hud/thirst_full");
    private static final ResourceLocation TEMP_EMPTY_COLD = NekoroVitals.id("hud/temperature_cold_empty");
    private static final ResourceLocation TEMP_EMPTY_HEAT = NekoroVitals.id("hud/temperature_heat_empty");
    private static final ResourceLocation TEMP_COLD = NekoroVitals.id("hud/temperature_cold");
    private static final ResourceLocation TEMP_HEAT = NekoroVitals.id("hud/temperature_heat");
    private static final ResourceLocation FRAME_COLD = NekoroVitals.id("hud/temperature_protected_cold");
    private static final ResourceLocation FRAME_HEAT = NekoroVitals.id("hud/temperature_protected_heat");
    private static final ResourceLocation VIGNETTE = NekoroVitals.id("textures/misc/temperature_vignette.png");
    private static final float[] VIGNETTE_ALPHA = {0, 0.3F, 0.5F, 0.75F};
    private static final int THIRST_COLOR = 0x55AAFF;

    /** Sends to the server; set by the client entry point. */
    public static Consumer<CustomPacketPayload> sender = payload -> { };

    private static boolean known;
    private static boolean thirstOn, temperatureOn;
    private static int thirst = 20;
    private static int temperature, heatProtection, coldProtection, tier;
    private static boolean cold;
    private static int hungerProgress, thirstProgress;
    private static List<ThirstConfig.Drink> drinks = List.of();
    /** thirst.json meal_cost: thirst points a food without a drink entry uses per hunger point. */
    private static double mealCost;

    private ClientVitals() { }

    public static void receive(CompoundTag data) {
        known = true;
        thirstOn = data.getBoolean("thirst_on");
        thirst = data.getInt("thirst");
        temperatureOn = data.getBoolean("temperature_on");
        int oldTemperature = temperature;
        temperature = data.getInt("temperature");
        heatProtection = data.getInt("heat_protection");
        coldProtection = data.getInt("cold_protection");
        tier = data.getInt("tier");
        cold = data.getBoolean("cold");
        hungerProgress = data.getInt("hunger_progress");
        thirstProgress = data.getInt("thirst_progress");
        if (ClientConfig.get().debug && temperature != oldTemperature) {
            dev.xardas.nekorovitals.NekoroVitals.LOGGER.info("[Vitals debug] from server: temperature {} (on {}), tier {}, shown {}",
                    temperature, temperatureOn, data.getInt("tier"), temperatureShown());
        }
        if (data.contains("drinks")) {
            List<ThirstConfig.Drink> list = new ArrayList<>();
            ListTag entries = data.getList("drinks", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag e = entries.getCompound(i);
                list.add(new ThirstConfig.Drink(ItemMatch.load(e, "items"), e.getInt("thirst")));
            }
            drinks = List.copyOf(list);
            mealCost = data.getDouble("meal_cost");
        }
    }

    // --- for the Vitals screen ---
    static boolean thirstOn() { return known && thirstOn; }
    static int thirst() { return thirst; }
    static boolean temperatureOn() { return known && temperatureOn; }
    static int temperature() { return temperature; }
    /** Protection against the side the temperature is on now (cold below 0, heat above). */
    static int protection() { return temperature < 0 ? coldProtection : heatProtection; }
    /** Level of the Cold or Heat effect (0 = none). */
    static int effectTier() { return tier; }

    public static void reset() {
        known = false;
        drinks = List.of();
    }

    private static boolean hudVisible() {
        Minecraft mc = Minecraft.getInstance();
        return known && !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer()
                && mc.getCameraEntity() instanceof Player;
    }

    public static boolean thirstShown() {
        return hudVisible() && thirstOn;
    }

    public static boolean temperatureShown() {
        return hudVisible() && temperatureOn && temperature != 0;
    }

    /** Ten drops in a row ending at right (like the hunger bar), at y. */
    public static void renderThirst(GuiGraphics graphics, int right, int y) {
        if (!thirstShown()) return;
        RenderSystem.enableBlend();
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            graphics.blitSprite(THIRST_EMPTY, x, y, 9, 9);
            if (i * 2 + 1 < thirst) graphics.blitSprite(THIRST_FULL, x, y, 9, 9);
            else if (i * 2 + 1 == thirst) graphics.blitSprite(THIRST_HALF, x, y, 9, 9);
        }
        RenderSystem.disableBlend();
        if (ClientConfig.get().debug) {
            // thirst row, and the hunger row right below it
            Minecraft mc = Minecraft.getInstance();
            graphics.drawString(mc.font, thirstProgress + "%", right + 4, y + 1, THIRST_COLOR);
            float saturation = mc.player == null ? 0 : mc.player.getFoodData().getSaturationLevel();
            String hunger = String.format(java.util.Locale.ROOT, "%d%%  S %.1f", hungerProgress, saturation);
            graphics.drawString(mc.font, hunger, right + 4, y + 11, 0xFFC080);
            ClientDiet.renderDebug(graphics, right + 4 + mc.font.width(hunger) + 6, y + 11);
        }
    }

    /**
     * Ten icons starting at left (like the armor bar), filled from the left: blue for cold, orange for heat. The
     * protection points against that side are frames, also from the left.
     */
    private static boolean loggedDraw;

    public static void renderTemperature(GuiGraphics graphics, int left, int y) {
        if (!temperatureShown()) return;
        if (!loggedDraw && ClientConfig.get().debug) {
            loggedDraw = true;
            dev.xardas.nekorovitals.NekoroVitals.LOGGER.info("[Vitals debug] temperature bar drawn at x {}, y {} (screen {}x{})",
                    left, y, graphics.guiWidth(), graphics.guiHeight());
        }
        boolean isCold = temperature < 0;
        int amount = Math.abs(temperature);
        int protection = isCold ? coldProtection : heatProtection;
        RenderSystem.enableBlend();
        for (int i = 0; i < 10; i++) {
            int x = left + i * 8;
            graphics.blitSprite(i < amount ? (isCold ? TEMP_COLD : TEMP_HEAT) : (isCold ? TEMP_EMPTY_COLD : TEMP_EMPTY_HEAT), x, y, 9, 9);
            if (i < protection) graphics.blitSprite(isCold ? FRAME_COLD : FRAME_HEAT, x, y, 9, 9);
        }
        RenderSystem.disableBlend();
        if (ClientConfig.get().debug) {
            Minecraft mc = Minecraft.getInstance();
            String text = (temperature > 0 ? "+" : "") + temperature + " (" + protection + ")";
            graphics.drawString(mc.font, text, left - 4 - mc.font.width(text), y + 1, isCold ? 0x55AAFF : 0xFF9040);
        }
    }

    /** Blue or orange screen edges while Cold or Heat is on. */
    public static void renderVignette(GuiGraphics graphics) {
        if (!hudVisible() || !temperatureOn || tier <= 0 || !ClientConfig.get().temperatureEdges) return;
        float alpha = VIGNETTE_ALPHA[Math.min(3, tier)];
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (cold) graphics.setColor(0.35F, 0.65F, 1.0F, alpha);
        else graphics.setColor(1.0F, 0.45F, 0.1F, alpha);
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        graphics.blit(VIGNETTE, 0, 0, w, h, 0, 0, 256, 256, 256, 256);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /**
     * "Thirst: 1.5" or "Thirst: -0.4" (in drops), as the server does it (ThirstPlayer.consumed): a drink entry alone,
     * otherwise every food uses meal_cost per hunger point (user, 2026-12-02: show the minus too).
     */
    public static void tooltip(ItemStack stack, List<Component> lines) {
        if (!known || !thirstOn) return;
        ClientConfig.Show show = ClientConfig.get().thirstLine;
        if (show == ClientConfig.Show.NEVER) return;
        Integer drink = ThirstConfig.drink(drinks, stack);
        double points = drink != null ? drink : -mealNutrition(stack) * mealCost;
        double drops = Math.round(points / 2.0 * 10) / 10.0;
        if (drops == 0) return;
        if (show == ClientConfig.Show.SHIFT && !net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
            // the same "Hold Shift for more" line as the food lines, once
            boolean hint = lines.stream().anyMatch(line -> line.getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals("nekorovitals.shift_for_more"));
            if (!hint) {
                lines.add(Component.translatable("nekorovitals.shift_for_more")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            }
            return;
        }
        String text = drops == Math.floor(drops) ? String.valueOf((long) drops) : String.valueOf(drops);
        lines.add(Component.translatable("nekorovitals.thirst.tooltip", text)
                .withStyle(style -> style.withColor(TextColor.fromRgb(THIRST_COLOR))));
    }

    /** Hunger points one meal of this item gives (a cake item: one slice), 0 for anything else. */
    private static int mealNutrition(ItemStack stack) {
        net.minecraft.world.food.FoodProperties food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
        if (food != null) return food.nutrition();
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem item
                && dev.xardas.nekorovitals.diet.FoodBlocks.isFoodBlock(item.getBlock())) {
            return dev.xardas.nekorovitals.diet.FoodBlocks.SLICE_NUTRITION;
        }
        return 0;
    }

    /**
     * Right click: with Shift and an empty main hand, looking at water, asks the server for a sip and stops the
     * normal use. Returns true when it did.
     */
    public static boolean trySip() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!known || !thirstOn || player == null || thirst >= 20 || !player.isShiftKeyDown()) return false;
        if (!player.getMainHandItem().isEmpty()) return false;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) return false;
        HitResult hit = player.pick(player.blockInteractionRange(), 0, true);
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        if (!player.level().getFluidState(((BlockHitResult) hit).getBlockPos()).is(FluidTags.WATER)) return false;
        sender.accept(DrinkPayload.INSTANCE);
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }
}
