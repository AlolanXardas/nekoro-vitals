package dev.xardas.nekorovitals.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Opened by the food variety dot in the inventory: the score and its tiers with their effects, thirst and temperature,
 * the remembered meals (newest first) and the food frames switch. A "?" button shows how the mod works.
 */
public final class VitalsScreen extends Screen {
    private static final int SLOT = 18, COLUMNS = 10, LEFT_W = 200, GAP = 12, ROW = 20;

    private final Screen parent;
    private FlatButton framesButton;
    private boolean help;

    VitalsScreen(Screen parent) {
        super(Component.translatable("nekorovitals.screen.title"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        // small square buttons at the top right; pointing at one tells what it does
        // the row of square buttons at the top right: close, help, switches
        int right = left() + LEFT_W + GAP + COLUMNS * SLOT, y = 4;
        addRenderableWidget(FlatButton.symbol(FlatButton.fromRight(right, 0, 20), y, 20, "X",
                Component.translatable("nekorovitals.screen.close"), b -> onClose()));
        FlatButton helpButton = FlatButton.symbol(FlatButton.fromRight(right, 1, 20), y, 20, "?",
                Component.translatable("nekorovitals.screen.help"), b -> {
                    help = !help;
                    b.selected = help;
                });
        helpButton.selected = help;
        addRenderableWidget(helpButton);
        framesButton = addRenderableWidget(FlatButton.icon(FlatButton.fromRight(right, 2, 20), y, 20, new ItemStack(Items.BREAD),
                framesText(), b -> {
                    ClientDiet.setFrames(!ClientDiet.frames());
                    updateFrames();
                }));
        updateFrames();
    }

    private void updateFrames() {
        framesButton.setText(framesText());
        framesButton.setIconFrame(ClientDiet.frames() ? 0xFF55FF55 : 0);
    }

    private static Component framesText() {
        return Component.translatable("nekorovitals.screen.frames",
                ClientDiet.frames() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private int left() {
        return (width - (LEFT_W + GAP + COLUMNS * SLOT)) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        if (!ClientDiet.known()) {
            g.drawCenteredString(font, Component.translatable("nekorovitals.screen.off"), width / 2, 40, 0xAAAAAA);
            return;
        }
        double score = ClientDiet.score();
        int color = ClientDiet.color(score);
        g.drawCenteredString(font, Component.translatable("nekorovitals.diet.score", ClientDiet.tierName(ClientDiet.tier()),
                Math.round(score) + "%"), width / 2, 22, color);
        int barW = LEFT_W + GAP + COLUMNS * SLOT, barX = left(), barY = 34;
        g.fill(barX, barY, barX + barW, barY + 4, 0xFF202020);
        g.fill(barX, barY, barX + (int) Math.round(barW * Math.min(100, score) / 100), barY + 4, 0xFF000000 | color);
        for (ClientDiet.TierInfo t : ClientDiet.tiers()) {
            if (t.from() <= 0 || t.from() >= 100) continue;
            int x = barX + barW * t.from() / 100;
            g.fill(x, barY - 1, x + 1, barY + 5, 0xFFFFFFFF);
        }
        if (help) {
            renderHelp(g);
            return;
        }
        renderTiers(g);
        List<Component> tooltip = renderMeals(g, mouseX, mouseY);
        if (tooltip != null) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    /** Left column: the tiers, the one the player is in marked; below them thirst and temperature. */
    private void renderTiers(GuiGraphics g) {
        int x = left(), y = 46;
        g.drawString(font, Component.translatable("nekorovitals.screen.tiers").withStyle(ChatFormatting.GRAY), x, y, 0xFFFFFF);
        y += 12;
        String current = ClientDiet.tier();
        for (ClientDiet.TierInfo t : ClientDiet.tiers()) {
            boolean now = t.name().equals(current);
            if (now) g.fill(x - 2, y - 2, x + LEFT_W, y + ROW - 3, 0x40FFFFFF);
            int color = ClientDiet.color(t.from());
            g.drawString(font, ClientDiet.tierName(t.name()), x, y, color);
            String from = t.from() + "%";
            g.drawString(font, from, x + LEFT_W - 4 - font.width(from), y, 0xAAAAAA);
            Component effects = effects(t);
            g.pose().pushPose();
            g.pose().translate(x, y + 9, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.drawString(font, effects, 0, 0, now ? 0xFFFFFF : 0x909090);
            g.pose().popPose();
            y += ROW;
        }
        y += 4;
        if (ClientVitals.thirstOn()) {
            g.drawString(font, Component.translatable("nekorovitals.screen.thirst", number(ClientVitals.thirst() / 2.0), 10), x, y, 0x55AAFF);
            y += 11;
        }
        if (ClientVitals.temperatureOn()) {
            int t = ClientVitals.temperature();
            Component text = t == 0 ? Component.translatable("nekorovitals.screen.temperature.moderate")
                    : Component.translatable(t < 0 ? "nekorovitals.screen.temperature.cold" : "nekorovitals.screen.temperature.heat", Math.abs(t));
            g.drawString(font, text, x, y, t < 0 ? 0x55AAFF : t > 0 ? 0xFF9040 : 0xAAAAAA);
            if (t != 0) {
                g.drawString(font, Component.translatable("nekorovitals.screen.temperature.protection", ClientVitals.protection()),
                        x, y + 11, 0xAAAAAA);
            }
        }
    }

    /** "+2 hearts, +5% Speed, hunger 10% slower" or "No effects". */
    static Component effects(ClientDiet.TierInfo t) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (ClientDiet.Effect e : t.effects()) {
            Component one = effect(e);
            if (one == null) continue;
            if (!first) out.append(" | ");
            out.append(one);
            first = false;
        }
        if (Math.abs(t.hunger() - 1) > 0.001) {
            if (!first) out.append(" | ");
            int percent = (int) Math.round(Math.abs(1 - t.hunger()) * 100);
            out.append(Component.translatable(t.hunger() < 1 ? "nekorovitals.screen.effect.hunger_slower"
                    : "nekorovitals.screen.effect.hunger_faster", percent));
            first = false;
        }
        return first ? Component.translatable("nekorovitals.screen.effect.none") : out;
    }

    private static Component effect(ClientDiet.Effect e) {
        ResourceLocation id = ResourceLocation.tryParse(e.attribute());
        if (id == null) return null;
        var attribute = BuiltInRegistries.ATTRIBUTE.getOptional(id);
        if (attribute.isEmpty()) return null;
        String sign = e.amount() >= 0 ? "+" : "-";
        if (e.percent()) {
            return Component.translatable("nekorovitals.screen.effect.percent", sign + number(Math.abs(e.amount()) * 100),
                    Component.translatable(attribute.get().getDescriptionId()));
        }
        if (id.getPath().endsWith("max_health")) {
            double hearts = Math.abs(e.amount()) / 2;
            return Component.translatable(hearts == 1 ? "nekorovitals.screen.effect.heart" : "nekorovitals.screen.effect.hearts",
                    sign + number(hearts));
        }
        return Component.translatable("nekorovitals.screen.effect.add", sign + number(Math.abs(e.amount())),
                Component.translatable(attribute.get().getDescriptionId()));
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        return rounded == Math.floor(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    /** Right column: the remembered meals, newest first, in rows of 9 like a chest. */
    private List<Component> renderMeals(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = left() + LEFT_W + GAP, y0 = 58;
        List<String> meals = ClientDiet.meals();
        g.drawString(font, Component.translatable("nekorovitals.screen.meals", meals.size(), ClientDiet.capacity()).withStyle(ChatFormatting.GRAY),
                x0, 46, 0xFFFFFF);
        int maxRows = Math.max(1, (height - 8 - y0) / SLOT);
        int shown = Math.min(meals.size(), maxRows * COLUMNS);
        String favorite = ClientDiet.favorite();
        List<Component> tooltip = null;
        int rows = Math.max(1, (Math.max(shown, 1) + COLUMNS - 1) / COLUMNS);
        for (int i = 0; i < rows * COLUMNS; i++) {
            int x = x0 + (i % COLUMNS) * SLOT, y = y0 + (i / COLUMNS) * SLOT;
            g.fill(x, y, x + SLOT - 1, y + SLOT - 1, 0xFF8B8B8B);
            g.fill(x + 1, y + 1, x + SLOT - 2, y + SLOT - 2, 0xFF373737);
            if (i >= shown) continue;
            String food = meals.get(i);
            boolean over = mouseX >= x && mouseX < x + SLOT - 1 && mouseY >= y && mouseY < y + SLOT - 1;
            if (food.isEmpty()) {
                g.fill(x + 1, y + 1, x + SLOT - 2, y + SLOT - 2, 0xFF401010);
                g.renderItem(new ItemStack(Items.SKELETON_SKULL), x + 1, y + 1);
                if (over) tooltip = List.of(Component.translatable("nekorovitals.screen.meal.empty").withStyle(ChatFormatting.DARK_RED));
                continue;
            }
            ItemStack stack = stack(food);
            if (food.equals(favorite)) g.renderOutline(x, y, SLOT - 1, SLOT - 1, 0xFFFFAA00);
            g.renderItem(stack, x + 1, y + 1);
            // the same frame as in the inventory (while frames are on): what eating it again would do now
            ClientDiet.renderFrame(g, stack, x + 1, y + 1);
            if (over) {
                List<Component> lines = new ArrayList<>();
                lines.add(stack.getHoverName());
                if (food.equals(favorite)) lines.add(Component.translatable("nekorovitals.diet.favorite_line").withStyle(ChatFormatting.GOLD));
                if (i == 0) lines.add(Component.translatable("nekorovitals.screen.meal.last").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("nekorovitals.screen.meal.times", ClientDiet.times(food)).withStyle(ChatFormatting.GRAY));
                tooltip = lines;
            }
        }
        if (meals.isEmpty()) {
            g.drawString(font, Component.translatable("nekorovitals.screen.meals.none"), x0 + 4, y0 + 5, 0x808080);
        }
        return tooltip;
    }

    private static ItemStack stack(String food) {
        ResourceLocation id = ResourceLocation.tryParse(food);
        var item = id == null ? java.util.Optional.<net.minecraft.world.item.Item>empty() : BuiltInRegistries.ITEM.getOptional(id);
        return item.map(ItemStack::new).orElseGet(() -> new ItemStack(Items.BARRIER));
    }

    /** How the mod works, in short paragraphs; only the parts that are on. */
    private void renderHelp(GuiGraphics g) {
        int x = left(), w = LEFT_W + GAP + COLUMNS * SLOT, y = 46;
        List<String> keys = new ArrayList<>(List.of("variety", "value", "tiers", "frames"));
        if (ClientVitals.thirstOn()) keys.add("thirst");
        if (ClientVitals.temperatureOn()) keys.add("temperature");
        g.fill(x - 4, y - 4, x + w + 4, height - 8, 0xC0101018);
        for (String key : keys) {
            for (FormattedCharSequence line : font.split(Component.translatable("nekorovitals.screen.help." + key), w)) {
                g.drawString(font, line, x, y, 0xE0E0E0);
                y += 10;
            }
            y += 4;
        }
    }
}
