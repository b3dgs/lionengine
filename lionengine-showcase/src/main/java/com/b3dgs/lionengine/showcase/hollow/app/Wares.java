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
import com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader;
import com.b3dgs.lionengine.inventory.ui.UiStyle;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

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

    /**
     * Loads the catalog and creates the panels.
     *
     * @param resources The resources.
     * @param cache The image cache.
     * @param font The font of the counts and of the tooltips.
     * @return The wares.
     */
    static Wares load(Resources resources, ImageCache cache, BitmapFont font)
    {
        return new Wares(resources, cache, font);
    }

    /** The catalog of the items. */
    private final ItemCatalog catalog;
    /** The style of the inventory screen. */
    private final UiStyle style;
    /** The panels: the backpack, the belt and the bag button. */
    private final InventoryPanel[] panels = new InventoryPanel[LAYOUTS.length];

    /**
     * Loads the catalog and creates the panels.
     *
     * @param resources The resources.
     * @param cache The image cache.
     * @param font The font of the counts and of the tooltips.
     */
    private Wares(Resources resources, ImageCache cache, BitmapFont font)
    {
        catalog = new ItemCatalogLoader(resources).load(ITEMS);
        style = new UiStyle(font);
        final PanelLayoutLoader layouts = new PanelLayoutLoader(resources);
        for (int i = 0; i < LAYOUTS.length; i++)
        {
            panels[i] = new InventoryPanel(layouts.load(LAYOUTS[i]), style, catalog.getDefinitions(), cache);
        }
    }

    /**
     * Closes the panels, which releases their images.
     */
    void release()
    {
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
     * Returns the style of the inventory screen.
     *
     * @return The style.
     */
    UiStyle getStyle()
    {
        return style;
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
