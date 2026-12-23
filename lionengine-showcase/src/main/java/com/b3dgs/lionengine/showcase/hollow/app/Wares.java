/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemCatalogLoader;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryStyle;
import com.b3dgs.lionengine.inventory.ui.InventoryUi;
import com.b3dgs.lionengine.inventory.ui.InventoryUiListener;
import com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The catalog of the items and the panels of the inventory screen, loaded with the images of the game and released
 * with them.
 *
 * <p>
 * The catalog names every item of the game: its size in cells, its category, which decides the slot or the grid that
 * takes it, its icon and its attributes (the damage and the effort of a weapon, the armor of a thing worn, what a
 * flask gives back). The three panels come from layout files: the backpack with the slots of the things worn, the
 * belt of flasks and the button of the bag. A panel acquires its images when it is created, so the panels are created
 * here, on the thread that owns the cache.
 * </p>
 */
final class Wares
{
    /** Catalog of the items. */
    private static final ResourceKey ITEMS = new ResourceKey("inventory/items.json");
    /** Layouts of the panels: the backpack, the belt and the bag button. */
    private static final ResourceKey[] LAYOUTS =
    {
        new ResourceKey("inventory/backpack_panel.json"), new ResourceKey("inventory/belt_panel.json"),
        new ResourceKey("inventory/bag_panel.json")
    };

    /** Color of the tooltip box: translucent black. */
    private static final int TOOLTIP_COLOR = 0xC0000000;

    /**
     * Loads the catalog and creates the panels.
     *
     * @param resources The resources.
     * @param cache The image cache.
     * @param textures The texture store of the render backend.
     * @param font The font of the counts and of the tooltips.
     * @return The wares.
     */
    static Wares load(Resources resources, ImageCache cache, TextureStore textures, BitmapFont font)
    {
        return new Wares(resources, cache, textures, font);
    }

    /** The catalog of the items. */
    private final ItemCatalog catalog;
    /** The style of the inventory screen. */
    private final InventoryStyle style;
    /** The image cache, for the screen. */
    private final ImageCache cache;
    /** The texture store, for the screen. */
    private final TextureStore textures;
    /** The panels: the backpack, the belt and the bag button. */
    private final InventoryPanel[] panels = new InventoryPanel[LAYOUTS.length];
    /** The screen of the current hunt, {@code null} before the first one. */
    private InventoryUi ui;

    /**
     * Loads the catalog and creates the panels.
     *
     * @param resources The resources.
     * @param cache The image cache.
     * @param textures The texture store of the render backend.
     * @param font The font of the counts and of the tooltips.
     */
    private Wares(Resources resources, ImageCache cache, TextureStore textures, BitmapFont font)
    {
        this.cache = cache;
        this.textures = textures;
        catalog = new ItemCatalogLoader(resources).load(ITEMS);
        style = new InventoryStyle(new UiTheme(font).withTooltipColor(TOOLTIP_COLOR));
        final PanelLayoutLoader layouts = new PanelLayoutLoader(resources);
        for (int i = 0; i < LAYOUTS.length; i++)
        {
            panels[i] = new InventoryPanel(layouts.load(LAYOUTS[i]), style, catalog.getDefinitions(), cache);
        }
    }

    /**
     * Creates the inventory screen, without panel, in place of the previous one, which is closed.
     *
     * @param listener What the screen asks of the game.
     * @return The screen, closed with the wares.
     */
    InventoryUi createScreen(InventoryUiListener listener)
    {
        closeScreen();
        ui = new InventoryUi(style, catalog, listener, cache, textures);
        return ui;
    }

    /**
     * Closes the inventory screen, if any.
     */
    private void closeScreen()
    {
        if (ui != null)
        {
            ui.close();
        }
    }

    /**
     * Closes the inventory screen and the panels, which releases their images.
     */
    void release()
    {
        closeScreen();
        for (final InventoryPanel panel : panels)
        {
            panel.close();
        }
    }

    /**
     * Returns the catalog of the items.
     *
     * @return The catalog.
     */
    ItemCatalog getCatalog()
    {
        return catalog;
    }

    /**
     * Returns the backpack panel: the things worn and the grid of the backpack.
     *
     * @return The panel.
     */
    InventoryPanel getBackpackPanel()
    {
        return panels[0];
    }

    /**
     * Returns the belt panel.
     *
     * @return The panel.
     */
    InventoryPanel getBeltPanel()
    {
        return panels[1];
    }

    /**
     * Returns the panel of the bag button.
     *
     * @return The panel.
     */
    InventoryPanel getBagPanel()
    {
        return panels[2];
    }
}
