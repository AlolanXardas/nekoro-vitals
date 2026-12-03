package dev.xardas.nekorovitals.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.Platform;
import dev.xardas.nekorovitals.diet.DietHistory;
import dev.xardas.nekorovitals.diet.FoodBlocks;
import dev.xardas.nekorovitals.diet.FoodFilter;
import dev.xardas.nekorovitals.mixin.client.AbstractContainerScreenAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** What the client knows about its own diet (sent by the server) and where it shows it. */
public final class ClientDiet {
    /** Appetite levels 0 to 6 (see DietHistory.appetite): frame colors. Level 0 has a black frame. */
    private static final int[] FRAME_COLORS = {0x000000, 0xAA0000, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00, 0xFFFFFF};
    /** Tooltip text colors: like the frames, but level 0 is dark red too (black text cannot be read). */
    private static final int[] TEXT_COLORS = {0xAA0000, 0xAA0000, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00, 0xFFFFFF};
    /** Appetite level of an always edible food while the hunger bar is full: not counted (white frame). */
    private static final int FREE = 7;
    /** The diet score dot runs through these, dark red at 0 to dark green at 100. */
    private static final int[] SCORE_COLORS = {0xAA0000, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00};
    /** Appetite per food id, worked out once per update from the server. */
    private static final java.util.Map<String, Integer> appetites = new java.util.HashMap<>();

    /** Switches the food frames; works only in inventory screens. No default key. */
    public static final KeyMapping FRAMES_KEY = new KeyMapping("key.nekorovitals.food_frames",
            InputConstants.UNKNOWN.getValue(), "key.categories.nekorovitals");

    private static boolean known;
    private static final DietHistory history = new DietHistory();
    private static DietHistory.Rules rules = new DietHistory.Rules(50, 0.1, 3, 0.15, 0.25, java.util.Map.of(), 2, "", 1.2);
    /** Food values from the server (foods not in it are worth 1). */
    private static java.util.Map<String, Double> values = java.util.Map.of();
    private static double score;
    private static String tier = "";
    /** The server's ignored_foods and only_foods. */
    private static FoodFilter filter = FoodFilter.NONE;
    private static double eatBest = 1, eatPerPoint = 0, eatMax = 1;
    private static Boolean frames;

    /** A tier as the server sent it, for the Vitals screen. */
    public record Effect(String attribute, double amount, boolean percent) { }

    public record TierInfo(String name, int from, double hunger, List<Effect> effects) { }

    private static List<TierInfo> tiers = List.of();

    private ClientDiet() { }

    public static void receive(CompoundTag data) {
        known = data.getBoolean("enabled");
        history.load(data, "meals");
        if (data.contains("values")) {
            CompoundTag v = data.getCompound("values");
            java.util.Map<String, Double> map = new java.util.HashMap<>();
            for (String key : v.getAllKeys()) map.put(key, v.getDouble(key));
            values = java.util.Map.copyOf(map);
        }
        double target = data.getDouble("target");
        rules = new DietHistory.Rules(data.getInt("count"), data.getDouble("repeat_loss"), data.getInt("full_times"),
                data.getDouble("nutrition_loss"), data.getDouble("min"), values, target, data.getString("favorite"),
                target * data.getDouble("favorite_score") / 100.0);
        score = data.getDouble("score");
        tier = data.getString("tier");
        filter = FoodFilter.load(data);
        eatBest = data.getDouble("eat_best");
        eatPerPoint = data.getDouble("eat_per_point");
        eatMax = data.getDouble("eat_max");
        List<TierInfo> list = new java.util.ArrayList<>();
        net.minecraft.nbt.ListTag tierList = data.getList("tiers", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < tierList.size(); i++) {
            CompoundTag t = tierList.getCompound(i);
            List<Effect> effects = new java.util.ArrayList<>();
            net.minecraft.nbt.ListTag a = t.getList("attributes", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int j = 0; j < a.size(); j++) {
                CompoundTag e = a.getCompound(j);
                effects.add(new Effect(e.getString("id"), e.getDouble("amount"), e.getBoolean("percent")));
            }
            list.add(new TierInfo(t.getString("name"), t.getInt("from"), t.getDouble("hunger"), List.copyOf(effects)));
        }
        list.sort(java.util.Comparator.comparingInt(TierInfo::from));
        tiers = List.copyOf(list);
        appetites.clear();
    }

    // --- for the Vitals screen ---

    public static boolean known() {
        return known && !tier.isEmpty();
    }

    static double score() {
        return score;
    }

    static String tier() {
        return tier;
    }

    static List<TierInfo> tiers() {
        return tiers;
    }

    static List<String> meals() {
        return history.meals();
    }

    static int times(String food) {
        return history.times(food);
    }

    static int capacity() {
        return rules.meals();
    }

    static String favorite() {
        return rules.favorite();
    }

    static Component tierName(String name) {
        String key = "nekorovitals.diet.tier." + name;
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(name);
    }

    static int color(double value) {
        return gradient(value);
    }

    public static boolean frames() {
        return framesOn();
    }

    public static void setFrames(boolean on) {
        frames = on;
        saveState();
    }

    /** Leaving a world forgets the data, so a server without the mod shows nothing. */
    public static void reset() {
        known = false;
        ClientConfig.reload();
    }

    /** The meal id of a stack: food items and the items of food blocks (cakes); null for anything else. */
    private static String foodId(ItemStack stack) {
        if (stack.isEmpty() || filter.ignored(stack)) return null;
        if (stack.get(DataComponents.FOOD) != null) return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (stack.getItem() instanceof BlockItem item && FoodBlocks.isFoodBlock(item.getBlock())) {
            return FoodBlocks.foodId(item.getBlock().defaultBlockState());
        }
        return null;
    }

    private static int appetite(String food) {
        if (!known || food == null) return -1;
        return appetites.computeIfAbsent(food, f -> history.appetite(f, rules));
    }

    private static int appetite(ItemStack stack) {
        String food = foodId(stack);
        if (food != null && known && freeNow(stack)) return FREE;
        return appetite(food);
    }

    /** With a full hunger bar an always edible food is not counted in the variety (EatTime.full on the server). */
    private static boolean freeNow(ItemStack stack) {
        var player = Minecraft.getInstance().player;
        FoodProperties food = stack.get(DataComponents.FOOD);
        return player != null && food != null && food.canAlwaysEat() && dev.xardas.nekorovitals.diet.EatTime.full(player);
    }

    /** What eating the food does to the diet ("Improves your diet a lot."), in the color of its frame. */
    private static Component dietLine(String food, int level) {
        String effect = level == FREE ? "full" : history.effect(food, rules, level);
        return Component.translatable("nekorovitals.diet_effect." + effect)
                .withStyle(style -> style.withColor(TextColor.fromRgb(TEXT_COLORS[level])));
    }

    /** How long eating this food takes now for the own player (1 = normal); must match the server. */
    public static double eatTime(ItemStack stack) {
        String food = foodId(stack);
        if (!known || food == null || stack.get(DataComponents.FOOD) == null) return 1;
        return history.eatTime(food, rules, eatBest, eatPerPoint, eatMax);
    }

    private static boolean shown(ClientConfig.Show show, boolean shift) {
        return show == ClientConfig.Show.ALWAYS || show == ClientConfig.Show.SHIFT && shift;
    }

    /**
     * Food tooltip: what eating this food now does to the diet score, and the hunger and saturation it gives now
     * (out of the normal amount when the diet lowers them). By default only while Shift is held (client.json); the
     * food frames do not change this. Without Shift a gray line says that Shift shows more.
     */
    public static void tooltip(ItemStack stack, List<Component> lines) {
        String food = foodId(stack);
        int level = appetite(stack);
        if (level < 0) return;
        ClientConfig config = ClientConfig.get();
        boolean shift = Screen.hasShiftDown();
        if (food.equals(rules.favorite())) {
            lines.add(Component.translatable("nekorovitals.diet.favorite_line").withStyle(ChatFormatting.GOLD));
        }
        if (shown(config.varietyLine, shift)) lines.add(dietLine(food, level));
        if (shown(config.foodValues, shift)) {
            FoodProperties properties = stack.get(DataComponents.FOOD);
            if (properties != null) {
                values(lines, food, level, properties.nutrition(), properties.saturation(), -1, false);
            } else {
                values(lines, food, level, FoodBlocks.SLICE_NUTRITION, 0, FoodBlocks.SLICE_SATURATION_MODIFIER, true);
            }
        }
        boolean hidden = config.varietyLine == ClientConfig.Show.SHIFT || config.foodValues == ClientConfig.Show.SHIFT;
        if (!shift && hidden) {
            lines.add(Component.translatable("nekorovitals.shift_for_more").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Jade, looking at a placed food block: the same diet line and the values of one bite (no "per slice"). */
    public static void blockTooltip(BlockState state, List<Component> lines) {
        String food = FoodBlocks.foodId(state);
        if (food == null || filter.ignoredId(food)) return;
        int level = appetite(food);
        if (level < 0) return;
        lines.add(dietLine(food, level));
        values(lines, food, level, FoodBlocks.SLICE_NUTRITION, 0, FoodBlocks.SLICE_SATURATION_MODIFIER, false);
    }

    /**
     * Hunger and saturation the food gives now, in the units of the hunger bar (one drumstick = 2), in the color of
     * the variety line so they read as one. Saturation comes either as an amount (items) or from a modifier (cake
     * slices, worked out like FoodData.eat(int, float)).
     */
    private static void values(List<Component> lines, String food, int level, int nutrition, float saturation,
                               float modifier, boolean perSlice) {
        double part = level == FREE ? 1 : history.nutrition(food, rules);
        int nutritionNow = part >= 1 || nutrition <= 0 ? nutrition : Math.max(1, (int) Math.round(nutrition * part));
        float now = modifier >= 0 ? FoodConstants.saturationByModifier(nutritionNow, modifier) : (float) (saturation * Math.min(1, part));
        String suffix = perSlice ? ".slice" : "";
        TextColor color = TextColor.fromRgb(TEXT_COLORS[level]);
        lines.add(Component.translatable("nekorovitals.food.hunger" + suffix, number(nutritionNow / 2.0))
                .withStyle(style -> style.withColor(color)));
        lines.add(Component.translatable("nekorovitals.food.saturation" + suffix, number(now / 2.0))
                .withStyle(style -> style.withColor(color)));
        // hidden values: only with advanced tooltips (F3 + H) or when client.json asks for them
        boolean advanced = net.minecraft.client.Minecraft.getInstance().options.advancedItemTooltips;
        if (ClientConfig.get().foodValue == ClientConfig.Show.ALWAYS || advanced && ClientConfig.get().foodValue != ClientConfig.Show.NEVER) {
            lines.add(Component.translatable("nekorovitals.food.value", number(rules.value(food)))
                    .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        return rounded == Math.floor(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    /** A thin frame in the appetite color around food in inventory and hotbar slots, while the frames are on. */
    public static void renderFrame(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack.isEmpty() || !framesOn()) return;
        int level = appetite(stack);
        if (level < 0) return;
        int color = 0xFF000000 | FRAME_COLORS[level];
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(x, y, x + 16, y + 1, color);
        graphics.fill(x, y + 15, x + 16, y + 16, color);
        graphics.fill(x, y + 1, x + 1, y + 15, color);
        graphics.fill(x + 15, y + 1, x + 16, y + 15, color);
        graphics.pose().popPose();
    }

    private static final boolean RPG_DOT = dev.xardas.nekorovitals.Platform.INSTANCE.isModLoaded("nekororpg");

    /** Where the inventory dot is, or null when it is not shown. */
    private static int[] dot(Screen screen) {
        if (!known || tier.isEmpty() || !(screen instanceof InventoryScreen inventory)) return null;
        AbstractContainerScreenAccessor box = (AbstractContainerScreenAccessor) inventory;
        // Nekoro mods stack their inventory dots in a fixed order: Nekoro RPG first, then this one
        return new int[] {box.nekorovitals$leftPos() + 68, box.nekorovitals$topPos() + 10 + (RPG_DOT ? 7 : 0)};
    }

    /** A click on the inventory dot opens the Vitals screen; true when the click was used. */
    public static boolean clickInventory(Screen screen, double mouseX, double mouseY, int button) {
        int[] p = dot(screen);
        if (p == null || button != 0 || !(mouseX >= p[0] - 1 && mouseX <= p[0] + 5 && mouseY >= p[1] - 1 && mouseY <= p[1] + 5)) return false;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
        mc.setScreen(new VitalsScreen(screen));
        return true;
    }

    /** A dot at the top right of the player in the survival inventory; pointing at it shows the diet score. */
    public static void renderInventory(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        int[] p = dot(screen);
        if (p == null) return;
        int x = p[0], y = p[1];
        int color = gradient(score);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(x, y, x + 5, y + 5, 0xFF202020);
        graphics.fill(x + 1, y + 1, x + 4, y + 4, 0xFF000000 | color);
        graphics.pose().popPose();
        if (mouseX >= x - 1 && mouseX <= x + 5 && mouseY >= y - 1 && mouseY <= y + 5) {
            Component text = Component.translatable("nekorovitals.diet.score", tierName(), Math.round(score) + "%")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(color)));
            graphics.renderTooltip(Minecraft.getInstance().font, text, mouseX, mouseY);
        }
    }

    /** Debug numbers (client.json "debug"): the food variety score, in its dot color. */
    public static void renderDebug(GuiGraphics graphics, int x, int y) {
        if (!known) return;
        String text = String.format(java.util.Locale.ROOT, "V %.1f%%", score);
        graphics.drawString(Minecraft.getInstance().font, text, x, y, gradient(score));
    }

    /** The score colors spread over 0 to 100. */
    private static int gradient(double value) {
        double pos = Math.max(0, Math.min(100, value)) / 100 * (SCORE_COLORS.length - 1);
        int i = Math.min(SCORE_COLORS.length - 2, (int) pos);
        double t = pos - i;
        int a = SCORE_COLORS[i], b = SCORE_COLORS[i + 1];
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static Component tierName() {
        return tierName(tier);
    }

    /** A key pressed in a screen and not used by it; only inventory screens react, never while typing. */
    public static boolean onScreenKey(Screen screen, int keyCode, int scanCode) {
        if (!(screen instanceof AbstractContainerScreen<?>)) return false;
        if (screen.getFocused() instanceof EditBox) return false;
        if (FRAMES_KEY.isUnbound() || !FRAMES_KEY.matches(keyCode, scanCode)) return false;
        frames = !framesOn();
        saveState();
        return true;
    }

    // --- remembered between sessions in config/Nekoro/Vitals/client_state.json ---

    private static Path stateFile() {
        return Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/client_state.json");
    }

    private static boolean framesOn() {
        if (frames == null) {
            frames = true;
            try {
                Path file = stateFile();
                if (Files.exists(file)) {
                    JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                    if (json.has("food_frames")) frames = json.get("food_frames").getAsBoolean();
                }
            } catch (Exception e) {
                NekoroVitals.LOGGER.warn("Could not read {}", stateFile(), e);
            }
        }
        return frames;
    }

    private static void saveState() {
        JsonObject json = new JsonObject();
        json.addProperty("food_frames", framesOn());
        try {
            Files.createDirectories(stateFile().getParent());
            Files.writeString(stateFile(), json.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            NekoroVitals.LOGGER.warn("Could not save {}", stateFile(), e);
        }
    }
}
