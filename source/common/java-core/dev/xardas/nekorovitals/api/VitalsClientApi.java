package dev.xardas.nekorovitals.api;

import dev.xardas.nekorolibrary.client.NekoroMenus;

import net.minecraft.client.gui.screens.Screen;

import dev.xardas.nekorovitals.client.ClientDiet;

/**
 * Client side only: what other Nekoro mods (the settings screen of Nekoro Quality of Life) may switch, through
 * reflection. Keep the names stable.
 */
public final class VitalsClientApi {
    private VitalsClientApi() { }

    /** Whether the food frames in inventories are on. */
    public static boolean foodFrames() {
        return ClientDiet.frames();
    }

    public static void setFoodFrames(boolean on) {
        ClientDiet.setFrames(on);
    }

    /** The Vitals menu (for the side buttons of the other Nekoro menus); Escape goes back to parent. */
    public static Screen menu(Screen parent) {
        return dev.xardas.nekorovitals.client.ClientDiet.menu(parent);
    }

    /** The inventory dot in the Nekoro menus' dot list: a color, or 0 when there is nothing to show. */
    public static int dotColor() {
        return ClientDiet.dotColor();
    }

    public static java.util.List<net.minecraft.network.chat.Component> dotTooltip() {
        return ClientDiet.dotTooltip();
    }

    /** Adds this mod's menu to the Nekoro menus (Nekoro Library); called from the client setup. */
    public static void register() {
        NekoroMenus.register(NekoroMenus.Menu.of("vitals", 20, VitalsClientApi::menu).dot(VitalsClientApi::dotColor, VitalsClientApi::dotTooltip));
    }
}
