package dev.xardas.nekorovitals.client;

import dev.xardas.nekorolibrary.client.FlatButton;
import dev.xardas.nekorolibrary.client.NekoroMenu;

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
public final class VitalsScreen extends NekoroMenu implements NekoroMenu.Root {
    private static final int SLOT = 18, COLUMNS = 10, LEFT_W = 200, MIN_LEFT_W = 150, GAP = 12, ROW = 20;
    /** Where the tiers and meals start below the score bar. */
    private static final int LISTS = 12;

    private FlatButton framesButton;
    private boolean help;

    VitalsScreen(Screen parent) {
        super(Component.translatable("nekorovitals.screen.title"), "vitals", parent);
    }


    @Override
    protected void initMenu() {
        FlatButton helpButton = addTopButton(FlatButton.symbol(0, 0, BUTTON, "?",
                Component.translatable("nekorovitals.screen.help"), b -> {
                    help = !help;
                    b.selected = help;
                    scroll = 0;
                }));
        helpButton.selected = help;
        framesButton = addTopButton(topIcon(new ItemStack(Items.BREAD), framesText(), b -> {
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
    protected Component header() {
        if (!ClientDiet.known()) return Component.empty();
        double score = ClientDiet.score();
        return Component.translatable("nekorovitals.diet.score", ClientDiet.tierName(ClientDiet.tier()), Math.round(score) + "%")
                .withStyle(s -> s.withColor(ClientDiet.color(score)));
    }

    /** The tiers column; the meals stand to its right, or below it when the screen is narrow. */
    private int leftW() {
        int w = contentWidth() - GAP - COLUMNS * SLOT;
        return w >= MIN_LEFT_W ? Math.min(LEFT_W, w) : contentWidth();
    }

    private boolean stacked() {
        return contentWidth() - GAP - COLUMNS * SLOT < MIN_LEFT_W;
    }

    private int tiersHeight() {
        int h = 12 + ClientDiet.tiers().size() * ROW + 4;
        if (ClientVitals.thirstOn()) h += 11;
        if (ClientVitals.temperatureOn()) h += ClientVitals.temperature() != 0 ? 22 : 11;
        return h;
    }

    private int mealsHeight() {
        int rows = Math.max(1, (ClientDiet.meals().size() + COLUMNS - 1) / COLUMNS);
        return 12 + rows * SLOT;
    }

    private List<FormattedCharSequence> helpLines() {
        List<String> keys = new ArrayList<>(List.of("variety", "value", "tiers", "frames"));
        if (ClientVitals.thirstOn()) keys.add("thirst");
        if (ClientVitals.temperatureOn()) keys.add("temperature");
        List<FormattedCharSequence> out = new ArrayList<>();
        for (String key : keys) {
            out.addAll(font.split(Component.translatable("nekorovitals.screen.help." + key), contentWidth()));
            out.add(FormattedCharSequence.EMPTY);
        }
        return out;
    }

    @Override
    protected int contentHeight() {
        if (!ClientDiet.known()) return 0;
        if (help) return LISTS + helpLines().size() * 10;
        return LISTS + (stacked() ? tiersHeight() + 8 + mealsHeight() : Math.max(tiersHeight(), mealsHeight()));
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int top = contentTop() - scroll;
        if (!ClientDiet.known()) {
            g.drawCenteredString(font, Component.translatable("nekorovitals.screen.off"), contentLeft() + contentWidth() / 2,
                    contentTop() + 4, 0xAAAAAA);
            return;
        }
        double score = ClientDiet.score();
        int color = ClientDiet.color(score);
        int barW = contentWidth(), barX = contentLeft(), barY = top;
        g.fill(barX, barY, barX + barW, barY + 4, 0xFF202020);
        g.fill(barX, barY, barX + (int) Math.round(barW * Math.min(100, score) / 100), barY + 4, 0xFF000000 | color);
        for (ClientDiet.TierInfo t : ClientDiet.tiers()) {
            if (t.from() <= 0 || t.from() >= 100) continue;
            int x = barX + barW * t.from() / 100;
            g.fill(x, barY - 1, x + 1, barY + 5, 0xFFFFFFFF);
        }
        if (help) {
            int y = top + LISTS;
            for (FormattedCharSequence line : helpLines()) {
                g.drawString(font, line, contentLeft(), y, 0xE0E0E0);
                y += 10;
            }
            return;
        }
        renderTiers(g, contentLeft(), top + LISTS);
        int mealsX = stacked() ? contentLeft() : contentLeft() + leftW() + GAP;
        int mealsY = stacked() ? top + LISTS + tiersHeight() + 8 : top + LISTS;
        List<Component> tooltip = renderMeals(g, mealsX, mealsY, mouseX, mouseY);
        if (tooltip != null) tooltip(tooltip);
    }

    /** Left column: the tiers, the one the player is in marked; below them thirst and temperature. */
    private void renderTiers(GuiGraphics g, int x, int y) {
        int w = leftW();
        g.drawString(font, Component.translatable("nekorovitals.screen.tiers").withStyle(ChatFormatting.GRAY), x, y, 0xFFFFFF);
        y += 12;
        String current = ClientDiet.tier();
        for (ClientDiet.TierInfo t : ClientDiet.tiers()) {
            boolean now = t.name().equals(current);
            if (now) g.fill(x - 2, y - 2, x + w, y + ROW - 3, 0x40FFFFFF);
            int color = ClientDiet.color(t.from());
            g.drawString(font, ClientDiet.tierName(t.name()), x, y, color);
            String from = t.from() + "%";
            g.drawString(font, from, x + w - 4 - font.width(from), y, 0xAAAAAA);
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

    /** The remembered meals, newest first, in rows of 10. */
    private List<Component> renderMeals(GuiGraphics g, int x0, int top, int mouseX, int mouseY) {
        List<String> meals = ClientDiet.meals();
        g.drawString(font, Component.translatable("nekorovitals.screen.meals", meals.size(), ClientDiet.capacity()).withStyle(ChatFormatting.GRAY),
                x0, top, 0xFFFFFF);
        int y0 = top + 12;
        int shown = meals.size();
        String favorite = ClientDiet.favorite();
        List<Component> tooltip = null;
        boolean mouseIn = inContent(mouseX, mouseY);
        int rows = Math.max(1, (Math.max(shown, 1) + COLUMNS - 1) / COLUMNS);
        for (int i = 0; i < rows * COLUMNS; i++) {
            int x = x0 + (i % COLUMNS) * SLOT, y = y0 + (i / COLUMNS) * SLOT;
            g.fill(x, y, x + SLOT - 1, y + SLOT - 1, 0xFF8B8B8B);
            g.fill(x + 1, y + 1, x + SLOT - 2, y + SLOT - 2, 0xFF373737);
            if (i >= shown) continue;
            String food = meals.get(i);
            boolean over = mouseIn && mouseX >= x && mouseX < x + SLOT - 1 && mouseY >= y && mouseY < y + SLOT - 1;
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
}
