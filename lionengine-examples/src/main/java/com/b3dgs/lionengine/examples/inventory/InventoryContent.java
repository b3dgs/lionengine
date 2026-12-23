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
package com.b3dgs.lionengine.examples.inventory;

import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.InventoryStyle;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The font, the layouts and the backpack of {@link InventoryScene} (REQ-INV-014, REQ-DOC-001, ADR-0179).
 */
final class InventoryContent
{
    /** Key of the font file, a proportional BMFont (ADR-0195), also the id of its sheet. */
    static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Key of the layout of the heads-up panel. */
    static final ResourceKey HUD_LAYOUT = new ResourceKey("inventory/hud_panel.json");
    /** Key of the layout of the pouch panel. */
    static final ResourceKey POUCH_LAYOUT = new ResourceKey("inventory/pouch_panel.json");
    /** Columns of the backpack. */
    static final int COLUMNS = 10;
    /** Rows of the backpack. */
    static final int ROWS = 4;

    /** Health potion id. */
    private static final String POTION = "health_potion";
    /** Arrow id. */
    private static final String ARROW = "arrow";
    /** Scroll id. */
    private static final String SCROLL = "scroll";
    /** Round shield id. */
    private static final String SHIELD = "round_shield";
    /** The items of the backpack, in the row-major order of their cells: the reference backpack and a belt pouch. */
    private static final String[] IDS =
    {
        "leather_armor", SHIELD, POTION, ARROW, ARROW, SCROLL, POTION, "short_sword", SCROLL, SHIELD, "belt_pouch"
    };
    /** The count of each item. */
    private static final int[] COUNTS =
    {
        1, 1, 20, 39, 51, 2, 3, 1, 2, 1, 1
    };
    /** The column of each item. */
    private static final int[] ITEM_COLUMNS =
    {
        1, 3, 5, 6, 7, 8, 9, 0, 5, 8, 6
    };
    /** The row of each item. */
    private static final int[] ITEM_ROWS =
    {
        0, 0, 0, 0, 0, 0, 0, 1, 1, 2, 2
    };
    /** Potions in the pouch. */
    private static final int POUCH_POTIONS = 5;

    /**
     * Creates the style of the screen with the font of the demonstrator.
     *
     * @param resources The resources serving the font file and its page image.
     * @param sheets The sheets acquiring the font image, released by the scene.
     * @return The style: the default theme over the font, at scale 1, and the default highlight colors.
     */
    static InventoryStyle createStyle(Resources resources, SheetGroup sheets)
    {
        return new InventoryStyle(new UiTheme(new FontLoader(resources).load(sheets, FONT)));
    }

    /**
     * Fills the backpack with the items of the catalog: the reference backpack of {@link InventoryExample} and a belt
     * pouch at {@code (6, 2)} holding 5 health potions and a scroll.
     *
     * @param catalog The reference catalog.
     * @return The backpack.
     */
    static Inventory fill(ItemCatalog catalog)
    {
        final Inventory backpack = new Inventory(COLUMNS, ROWS);
        for (int i = 0; i < IDS.length; i++)
        {
            backpack.place(new Item(catalog.getDefinition(IDS[i]), COUNTS[i]), ITEM_COLUMNS[i], ITEM_ROWS[i]);
        }
        final Inventory pouch = backpack.getItemAt(ITEM_COLUMNS[IDS.length - 1], ITEM_ROWS[IDS.length - 1])
                                        .getContent();
        pouch.add(new Item(catalog.getDefinition(POTION), POUCH_POTIONS));
        pouch.add(new Item(catalog.getDefinition(SCROLL)));
        return backpack;
    }

    /**
     * Private constructor.
     */
    private InventoryContent()
    {
        throw new UnsupportedOperationException();
    }
}
