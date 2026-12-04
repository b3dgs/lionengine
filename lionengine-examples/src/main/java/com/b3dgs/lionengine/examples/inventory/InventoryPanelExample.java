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

import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;
import com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader;
import com.b3dgs.lionengine.inventory.ui.UiStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws the reference backpack in a panel: its background, its cells, the icons of its items with the counts of the
 * stacks, and the short sword equipped in the weapon slot (REQ-INV-011, REQ-INV-012, ADR-0171, ADR-0177).
 *
 * <p>
 * The layout of the panel is read from the definition file {@link #LAYOUT} by a {@link PanelLayoutLoader}: a panel of
 * 176 by 152 pixels, the backpack grid of cells of 16 pixels, the slots {@code weapon}, {@code armor} and
 * {@code shield}, and two buttons, which do nothing until the screen of the interface reports them. The
 * {@link InventoryPanel} acquires its images when it is created (the background, the cell image and the icon of each
 * reference definition, {@code inventory/<id>.png}) and releases them when it is closed; the font of the counts, the
 * ten digits, stays owned by the example, and the image cache by the game. The backpack is the one of
 * {@link InventoryExample#fill()}; its sword is taken out and equipped in the equipment of
 * {@link PocketExample#createEquipment()}. The panel is drawn once, at {@code (72, 14)} on the layer {@value #LAYER},
 * as render commands: no window is opened, so the example runs headless and its test reads the commands.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryPanelExample
{
    /** Key of the layout of the backpack panel, in the data of the examples. */
    public static final ResourceKey LAYOUT = new ResourceKey("inventory/backpack_panel.json");
    /** Key of the font image: the ten digits, 8 by 8 pixels each, in one row. */
    public static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/digits.png");
    /** Id of the font sheet. */
    public static final ResourceKey FONT = new ResourceKey("sheets/digits");
    /** Characters of the font cells, in cell order. */
    public static final String DIGITS = "0123456789";
    /** Id of the grid area of the backpack. */
    public static final String BACKPACK = "backpack";
    /** Left edge of the panel, in pixels of the frame. */
    public static final int X = 72;
    /** Top edge of the panel, in pixels of the frame. */
    public static final int Y = 14;
    /** Layer of the panel, above the game. */
    public static final int LAYER = 10;
    /** The reference definitions, whose icons the panel acquires. */
    public static final List<ItemDefinition> DEFINITIONS = List.of(InventoryExample.SHORT_SWORD,
                                                                   InventoryExample.ROUND_SHIELD,
                                                                   InventoryExample.LEATHER_ARMOR,
                                                                   InventoryExample.HEALTH_POTION,
                                                                   InventoryExample.ARROW,
                                                                   InventoryExample.SCROLL,
                                                                   InventoryExample.BELT_POUCH);

    /** Size of a glyph cell, in pixels. */
    private static final int GLYPH = 8;
    /** Horizontal advance of a character, in pixels. */
    private static final int ADVANCE = 6;

    /**
     * Private constructor.
     */
    private InventoryPanelExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the font of the counts: the ten digits of {@link #FONT_IMAGE}, 8 by 8 pixels each, advancing 6 pixels.
     *
     * @param sheets The sheets of the example, released by the caller.
     * @return The font.
     */
    static BitmapFont createFont(SheetGroup sheets)
    {
        return new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)), DIGITS, ADVANCE);
    }

    /**
     * Draws one frame of the panel, then closes it and releases the font: every image it acquired is released.
     *
     * @param resources The resources holding {@link #LAYOUT}.
     * @param cache The image cache of the game, whose resources hold {@link #FONT_IMAGE} and the images of the panel
     *            (the background, the cell image and the icons).
     * @param commands The command buffer of the frame.
     * @return The number of commands added.
     */
    public static int run(Resources resources, ImageCache cache, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final BitmapFont font = createFont(sheets);
        final PanelLayout layout = new PanelLayoutLoader(resources).load(LAYOUT);

        final Inventory backpack = InventoryExample.fill();
        final Item sword = backpack.getItemAt(0, 1);
        backpack.remove(sword);
        final Equipment equipment = PocketExample.createEquipment();
        equipment.equip(PocketExample.WEAPON, sword);

        final int before = commands.size();
        try (InventoryPanel panel = new InventoryPanel(layout, new UiStyle(font), DEFINITIONS, cache))
        {
            panel.setPosition(X, Y);
            panel.bind(BACKPACK, backpack);
            panel.bind(equipment);
            panel.render(commands, LAYER);
        }
        sheets.release();
        return commands.size() - before;
    }
}
