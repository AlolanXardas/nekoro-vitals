package dev.xardas.nekorovitals.client;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A flat button in the look of the Nekoro screens (dark box, thin outline, lighter when pointed at) instead of the
 * gray vanilla button. With an icon it shows the item instead of the text, and the text becomes its tooltip.
 * The same class is copied into every Nekoro mod that has screens.
 */
public class FlatButton extends AbstractButton {
    public static final int BG = 0xC0181820, BG_HOVER = 0xC0303040, BG_SELECTED = 0xC0404058;
    public static final int EDGE = 0xFF404050, EDGE_HOVER = 0xFF8080A0, EDGE_SELECTED = 0xFFC0A0FF;

    private final Consumer<FlatButton> action;
    private ItemStack icon = ItemStack.EMPTY;
    /** 0 = no frame, otherwise a frame of this color around the icon (switches that are on). */
    private int iconFrame;
    public boolean selected;

    public FlatButton(int x, int y, int width, int height, Component text, Consumer<FlatButton> action) {
        super(x, y, width, height, text);
        this.action = action;
    }

    /** A square button with an item picture; the text shows when pointing at it. */
    public static FlatButton icon(int x, int y, int size, ItemStack icon, Component text, Consumer<FlatButton> action) {
        FlatButton b = new FlatButton(x, y, size, size, text, action);
        b.icon = icon;
        b.setTooltip(Tooltip.create(text));
        return b;
    }

    /** A square button with a short symbol ("X", "?"); the tooltip tells what it does. */
    public static FlatButton symbol(int x, int y, int size, String symbol, Component tooltip, Consumer<FlatButton> action) {
        FlatButton b = new FlatButton(x, y, size, size, Component.literal(symbol), action);
        b.setTooltip(Tooltip.create(tooltip));
        return b;
    }

    /**
     * The x of the i-th square button counted from the right (0 = the rightmost, where the close button goes), for
     * a row that ends at right. Every Nekoro screen puts its small buttons in one row at the top right.
     */
    public static int fromRight(int right, int i, int size) {
        return right - size - i * (size + 2);
    }

    public void setIconFrame(int color) {
        this.iconFrame = color;
    }

    /** New text; for an icon button also the tooltip. */
    public void setText(Component text) {
        setMessage(text);
        if (!icon.isEmpty()) setTooltip(Tooltip.create(text));
    }

    @Override
    public void onPress() {
        action.accept(this);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hover = active && isHovered();
        int x = getX(), y = getY();
        g.fill(x, y, x + width, y + height, selected ? BG_SELECTED : hover ? BG_HOVER : BG);
        g.renderOutline(x, y, width, height, selected ? EDGE_SELECTED : hover ? EDGE_HOVER : EDGE);
        if (!icon.isEmpty()) {
            int ix = x + (width - 16) / 2, iy = y + (height - 16) / 2;
            g.renderItem(icon, ix, iy);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (iconFrame != 0) g.renderOutline(ix, iy, 16, 16, iconFrame);
            // a button that cannot be used now is dimmed
            if (!active) g.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xA0101018);
            g.pose().popPose();
            return;
        }
        var font = Minecraft.getInstance().font;
        g.drawCenteredString(font, getMessage(), x + width / 2, y + (height - 8) / 2, active ? 0xFFFFFF : 0x707070);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
