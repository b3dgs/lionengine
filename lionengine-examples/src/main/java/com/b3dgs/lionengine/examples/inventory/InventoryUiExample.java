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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryStyle;
import com.b3dgs.lionengine.inventory.ui.InventoryUi;
import com.b3dgs.lionengine.inventory.ui.InventoryUiListener;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;
import com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * Picks and places items of the reference backpack with the pointer: the sword is picked and exchanged with the
 * shield, the shield put down, a stack of arrows poured into the other one, then the {@code sort} button is pressed
 * (REQ-INV-013, REQ-INV-015, ADR-0171, ADR-0178, ADR-0477).
 *
 * <p>
 * The backpack panel of {@link InventoryPanelExample} is added to an {@link InventoryUi}, the screen that holds the
 * item picked and handles the presses. A game fills one {@link UiInput} per update step from its
 * own actions, as for a menu ({@link com.b3dgs.lionengine.ui.UiActions}, then
 * {@link UiInput#setSecondaryPressed(boolean)}), and hands it to {@link InventoryUi#update(UiInput, boolean)} with the
 * state of its split action ({@link InventoryScene}); here the steps are scripted, the pointer at the center of a cell
 * of the panel at {@code (72, 14)}, or at the corner shared by four cells to aim a shield of 2 by 2 cells at them, so
 * the example runs headless. The game's {@link InventoryUiListener} sorts the
 * backpack when its {@code sort} button is pressed. After the exchange, one frame is drawn while the shield is held
 * over the free cells where it goes: the panel on the layer {@value #LAYER}, then, on the layer above, the highlight of
 * the aimed cells in the accept color and the shield under the pointer.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryUiExample
{
    /** Layer of the panel; the highlight and the held item are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Id of the sort button of the layout. */
    public static final String SORT = "sort";
    /** Width of the frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    public static final int HEIGHT = 180;

    /** Size of a cell of the backpack, in pixels. */
    private static final int CELL = 16;
    /** Left edge of the backpack grid on the frame: the panel at 72, the grid at 8 in the panel. */
    private static final int GRID_LEFT = 80;
    /** Top edge of the backpack grid on the frame: the panel at 14, the grid at 64 in the panel. */
    private static final int GRID_TOP = 78;
    /** Horizontal center of the sort button on the frame. */
    private static final double SORT_X = 96.0;
    /** Vertical center of the sort button on the frame. */
    private static final double SORT_Y = 154.0;
    /** Column of the sword. */
    private static final int SWORD_COLUMN = 0;
    /** Column of the shield exchanged with the sword. */
    private static final int SHIELD_COLUMN = 3;
    /** Column of the stack of 39 arrows. */
    private static final int ARROWS_COLUMN = 6;
    /** Column of the stack of 51 arrows. */
    private static final int MORE_ARROWS_COLUMN = 7;

    /**
     * Private constructor.
     */
    private InventoryUiExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the horizontal center of a cell of the backpack.
     *
     * @param column The column.
     * @return The position, in pixels of the frame.
     */
    private static double cellX(int column)
    {
        final int left = GRID_LEFT + column * CELL;
        return left + CELL / 2.0;
    }

    /**
     * Returns the vertical center of a cell of the backpack.
     *
     * @param row The row.
     * @return The position, in pixels of the frame.
     */
    private static double cellY(int row)
    {
        final int top = GRID_TOP + row * CELL;
        return top + CELL / 2.0;
    }

    /**
     * Plays one update step, the pointer inside the frame.
     *
     * @param ui The screen.
     * @param x The horizontal position of the pointer.
     * @param y The vertical position of the pointer.
     * @param pressed {@code true} for a primary press.
     */
    private static void step(InventoryUi ui, double x, double y, boolean pressed)
    {
        final UiInput input = new UiInput();
        input.setPointer(x, y, true, true);
        input.setPrimary(pressed, pressed, false);
        ui.update(input, false);
    }

    /**
     * Plays the script on the reference backpack, draws one frame while the shield is held, then closes the screen and
     * the panel and releases the font: every image acquired is released.
     *
     * @param resources The resources holding {@link InventoryPanelExample#LAYOUT} and
     *            {@link ItemCatalogExample#CATALOG}, whose default describer the screen keeps for its tooltip.
     * @param cache The image cache of the game, whose resources hold {@link InventoryPanelExample#FONT_IMAGE} and the
     *            images of the panel.
     * @param textures The texture store of the render backend of the cache, for the fills of the screen.
     * @param commands The command buffer of the frame.
     * @return The backpack at the end of the script: sorted, as {@link InventorySortExample} sorts it.
     */
    public static Inventory run(Resources resources,
                                ImageCache cache,
                                TextureStore textures,
                                CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final InventoryStyle style = DigitsStyle.create(sheets);
        final PanelLayout layout = new PanelLayoutLoader(resources).load(InventoryPanelExample.LAYOUT);
        final Inventory backpack = InventoryExample.fill();

        try (InventoryPanel panel = new InventoryPanel(layout, style, InventoryPanelExample.DEFINITIONS, cache);
             InventoryUi ui = new InventoryUi(style,
                                              ItemCatalogExample.load(resources),
                                              new SortButton(backpack),
                                              cache,
                                              textures))
        {
            panel.setPosition(InventoryPanelExample.X, InventoryPanelExample.Y);
            panel.bind(InventoryPanelExample.BACKPACK, backpack);
            panel.bind(PocketExample.createEquipment());
            ui.add(panel);

            final int cornerX = GRID_LEFT + (ARROWS_COLUMN + 1) * CELL;
            final int cornerY = GRID_TOP + 2 * CELL;
            step(ui, cellX(SWORD_COLUMN), cellY(1), true);
            step(ui, cellX(SHIELD_COLUMN), cellY(1), true);
            step(ui, cornerX, cornerY, false);
            ui.render(commands, WIDTH, HEIGHT, LAYER);
            step(ui, cornerX, cornerY, true);
            step(ui, cellX(MORE_ARROWS_COLUMN), cellY(0), true);
            step(ui, cellX(ARROWS_COLUMN), cellY(0), true);
            step(ui, SORT_X, SORT_Y, true);
        }
        sheets.release();
        return backpack;
    }

    /**
     * The listener of the game: the {@code sort} button sorts the backpack.
     */
    private static final class SortButton implements InventoryUiListener
    {
        /** The backpack. */
        private final Inventory backpack;

        /**
         * Creates the listener.
         *
         * @param backpack The backpack.
         */
        SortButton(Inventory backpack)
        {
            super();

            this.backpack = backpack;
        }

        @Override
        public void onButtonPressed(InventoryPanel panel, String button)
        {
            if (SORT.equals(button))
            {
                backpack.sort();
            }
        }
    }
}
