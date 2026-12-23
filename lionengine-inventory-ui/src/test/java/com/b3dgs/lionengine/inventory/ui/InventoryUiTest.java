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
package com.b3dgs.lionengine.inventory.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.InventoryListener;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.NineSlice;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Tests of {@link InventoryUi}: one test per row of the pick and place table of {@code features/inventory-ui.md}, the
 * split, the cancel cases, two panels with an item carried from one to the other, the topmost panel taking the press,
 * the returned flag, the recorded commands of the highlight and of the held item, and no allocation per update and
 * frame (REQ-INV-013, REQ-INV-015, ADR-0171 decisions 5, 6, 7 and 9, ADR-0178).
 *
 * <p>
 * The reference backpack panel is at {@code (72, 14)}: the center of its cell {@code (c, r)} is at
 * {@code (88 + 16 c, 86 + 16 r)}. The pouch panel, 72 by 40 pixels with a 4 by 2 grid of cells of 16 pixels at
 * {@code (4, 4)} and nothing else, is at {@code (0, 0)} unless a test moves it.
 * </p>
 */
final class InventoryUiTest
{
    /** Layer of the first panel. */
    private static final int LAYER = 5;
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Left edge of the backpack panel. */
    private static final int PANEL_X = 72;
    /** Top edge of the backpack panel. */
    private static final int PANEL_Y = 14;
    /** Size of a cell. */
    private static final int CELL = ReferencePanel.CELL_SIZE;
    /** Left edge of the backpack grid on the frame. */
    private static final int GRID_LEFT = PANEL_X + ReferencePanel.GRID_X;
    /** Top edge of the backpack grid on the frame. */
    private static final int GRID_TOP = PANEL_Y + ReferencePanel.GRID_Y;
    /** Id of the pouch grid area. */
    private static final String POUCH = "pouch";
    /** Offset of the pouch grid in its panel. */
    private static final int POUCH_GRID = 4;
    /** Accept color of the default style. */
    private static final int ACCEPT = InventoryStyle.DEFAULT_ACCEPT_COLOR;
    /** Refuse color of the default style. */
    private static final int REFUSE = InventoryStyle.DEFAULT_REFUSE_COLOR;
    /** Update steps and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns the horizontal center of a cell of the backpack.
     *
     * @param column The column.
     * @return The position, in pixels of the frame.
     */
    private static double cellX(int column)
    {
        return GRID_LEFT + column * CELL + CELL / 2.0;
    }

    /**
     * Returns the vertical center of a cell of the backpack.
     *
     * @param row The row.
     * @return The position, in pixels of the frame.
     */
    private static double cellY(int row)
    {
        return GRID_TOP + row * CELL + CELL / 2.0;
    }

    /**
     * Returns the layout of the pouch panel.
     *
     * @return The layout: 72 by 40 pixels, the grid {@code pouch} at {@code (4, 4)}.
     */
    private static PanelLayout pouchLayout()
    {
        return new PanelLayout(72,
                               40,
                               null,
                               List.of(new GridArea(POUCH, POUCH_GRID, POUCH_GRID, CELL, CELL, null)),
                               List.of(),
                               List.of());
    }

    /** The input of a step, reused. */
    private final UiInput input = new UiInput();
    /** The recording backend. */
    private RecordingBackend backend;
    /** The cache. */
    private ImageCache cache;
    /** The sheets of the font. */
    private SheetGroup sheets;
    /** The font. */
    private BitmapFont font;
    /** The style. */
    private InventoryStyle style;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The backpack panel, at {@code (72, 14)}. */
    private InventoryPanel panel;
    /** The pouch panel, at {@code (0, 0)}, not added to the screen. */
    private InventoryPanel pouchPanel;
    /** The reference backpack, bound to the panel. */
    private Inventory backpack;
    /** The reference equipment, empty, bound to the panel. */
    private Equipment equipment;
    /** The listener. */
    private Recorder listener;
    /** The screen, with the backpack panel. */
    private InventoryUi ui;

    /**
     * Creates the screen with the backpack panel, and the pouch panel.
     */
    @BeforeEach
    void setUp()
    {
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(ReferencePanel.images()), backend);
        sheets = new SheetGroup(cache);
        font = new BitmapFont(sheets.add(ReferencePanel.FONT,
                                         ReferencePanel.FONT_IMAGE,
                                         new SheetGrid(ReferencePanel.GLYPH, ReferencePanel.GLYPH)),
                              ReferencePanel.DIGITS,
                              ReferencePanel.ADVANCE);
        style = new InventoryStyle(new UiTheme(font));
        commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        panel = new InventoryPanel(ReferencePanel.layout(), style, ReferencePanel.DEFINITIONS, cache);
        panel.setPosition(PANEL_X, PANEL_Y);
        backpack = ReferencePanel.fill();
        panel.bind(ReferencePanel.BACKPACK, backpack);
        equipment = ReferencePanel.equipment();
        panel.bind(equipment);
        pouchPanel = new InventoryPanel(pouchLayout(), style, ReferencePanel.DEFINITIONS, cache);
        listener = new Recorder();
        ui = new InventoryUi(style, ReferencePanel.catalog(), listener, cache, backend);
        ui.add(panel);
    }

    /**
     * Closes the panels and releases the font.
     */
    @AfterEach
    void tearDown()
    {
        ui.close();
        panel.close();
        pouchPanel.close();
        sheets.release();
        assertEquals(0, cache.size());
    }

    /**
     * Updates a screen with the pointer and the presses of a step.
     *
     * @param screen The screen.
     * @param x The horizontal position of the pointer.
     * @param y The vertical position of the pointer.
     * @param inside {@code true} if the pointer is inside the frame.
     * @param primary {@code true} for a primary press.
     * @param secondary {@code true} for a secondary press.
     * @param split {@code true} while the split action is held.
     * @return The result of the update.
     */
    private boolean update(InventoryUi screen,
                           double x,
                           double y,
                           boolean inside,
                           boolean primary,
                           boolean secondary,
                           boolean split)
    {
        input.setPointer(x, y, inside, true);
        input.setPrimary(primary, primary, false);
        input.setSecondaryPressed(secondary);
        return screen.update(input, split);
    }

    /**
     * Updates the screen with a primary press, the pointer inside the frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The result of the update.
     */
    private boolean press(double x, double y)
    {
        return update(ui, x, y, true, true, false, false);
    }

    /**
     * Updates the screen without a press, the pointer inside the frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The result of the update.
     */
    private boolean move(double x, double y)
    {
        return update(ui, x, y, true, false, false, false);
    }

    /**
     * Picks the item of a cell of the backpack.
     *
     * @param column The column.
     * @param row The row.
     * @return The item held.
     */
    private Item pick(int column, int row)
    {
        assertTrue(press(cellX(column), cellY(row)));
        return ui.getHeld();
    }

    /**
     * Draws a frame and presents it.
     *
     * @return The commands of the frame on a layer, in presentation order.
     * @param layer The layer.
     */
    private List<RecordedCommand> frame(int layer)
    {
        commands.clear();
        ui.render(commands, WIDTH, HEIGHT, LAYER);
        backend.present(commands);
        final List<RecordedCommand> result = new ArrayList<>();
        for (final RecordedCommand command : backend.getLastFrame())
        {
            if (command.getLayer() == layer)
            {
                result.add(command);
            }
        }
        return result;
    }

    /**
     * Returns the texture of an image of the cache.
     *
     * @param key The key of the image.
     * @return The texture.
     */
    private int texture(ResourceKey key)
    {
        final Image image = cache.acquire(key, ImageCache.DECODED);
        final int texture = image.getTexture();
        image.release();
        return texture;
    }

    /**
     * Returns a nine-slice of an image, with borders of one pixel.
     *
     * @param key The key of the image.
     * @return The nine-slice.
     */
    private static NineSlice slice(ResourceKey key)
    {
        return new NineSlice(key, 1, 1, 1, 1);
    }

    /**
     * Checks a highlight command.
     *
     * @param command The command.
     * @param rectangle The expected rectangle: left, top, width, height.
     * @param tint The expected tint.
     */
    private void assertHighlight(RecordedCommand command, int[] rectangle, int tint)
    {
        assertEquals(0, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(1, command.getSourceWidth());
        assertEquals(1, command.getSourceHeight());
        assertEquals((float) rectangle[0], command.getX());
        assertEquals((float) rectangle[1], command.getY());
        assertEquals((float) rectangle[2], command.getScaleX());
        assertEquals((float) rectangle[3], command.getScaleY());
        assertEquals(tint, command.getTint());
    }

    /**
     * Checks a command of an image drawn at its own size.
     *
     * @param command The command.
     * @param key The key of the image.
     * @param source The expected source rectangle: left, top, width, height.
     * @param x The expected left edge.
     * @param y The expected top edge.
     */
    private void assertImage(RecordedCommand command, ResourceKey key, int[] source, int x, int y)
    {
        assertEquals(texture(key), command.getTexture());
        assertEquals(source[0], command.getSourceX());
        assertEquals(source[1], command.getSourceY());
        assertEquals(source[2], command.getSourceWidth());
        assertEquals(source[3], command.getSourceHeight());
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(1.0F, command.getScaleY());
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        assertEquals(1.0F, command.getAlpha());
    }

    /**
     * Row "nothing held, primary on an item": the item is picked, it leaves its cells; the press is reported as taken.
     */
    @Test
    void testPick()
    {
        final Item arrows = backpack.getItemAt(6, 0);

        assertSame(arrows, pick(6, 0));

        assertEquals(39, arrows.getCount());
        assertNull(backpack.getItemAt(6, 0));
        assertFalse(backpack.getItems().contains(arrows));
        assertNull(arrows.getInventory());
        assertTrue(listener.isEmpty());
    }

    /**
     * Row "nothing held, primary on a button area": the listener is told the panel and the id; an empty part of a
     * panel and an empty cell do nothing.
     */
    @Test
    void testButton()
    {
        assertTrue(press(PANEL_X + 8 + 16, PANEL_Y + 132 + 8));
        assertEquals(List.of(ReferencePanel.SORT), listener.buttons);
        assertSame(panel, listener.panels.get(0));

        assertTrue(press(PANEL_X + 160 + 4, PANEL_Y + 132 + 8));
        assertEquals(List.of(ReferencePanel.SORT, ReferencePanel.CLOSE), listener.buttons);

        assertTrue(press(PANEL_X + 60, PANEL_Y + 2));
        assertTrue(press(cellX(6), cellY(1)));
        assertEquals(2, listener.buttons.size());
        assertNull(ui.getHeld());
    }

    /**
     * Row "nothing held, secondary on an item": the listener is told the item used, which stays where it is; in a slot
     * too; nothing for an empty cell, with an item held, or when the primary is pressed in the same step.
     */
    @Test
    void testUse()
    {
        final Item potions = backpack.getItemAt(5, 0);

        assertTrue(update(ui, cellX(5), cellY(0), true, false, true, false));

        assertEquals(List.of(potions), listener.used);
        assertSame(panel, listener.panels.get(0));
        assertSame(potions, backpack.getItemAt(5, 0));

        final Item sword = new Item(ReferencePanel.SHORT_SWORD);
        equipment.equip(ReferencePanel.WEAPON, sword);
        assertTrue(update(ui, PANEL_X + 24, PANEL_Y + 32, true, false, true, false));
        assertEquals(List.of(potions, sword), listener.used);

        assertTrue(update(ui, cellX(6), cellY(1), true, false, true, false));
        final Item arrows = pick(6, 0);
        assertTrue(update(ui, cellX(5), cellY(0), true, false, true, false));
        assertSame(arrows, ui.getHeld());
        assertTrue(ui.cancel());
        assertTrue(update(ui, cellX(5), cellY(0), true, true, true, false));
        assertEquals(2, listener.used.size());
    }

    /**
     * Row "an item held, primary on free cells of a grid": the item is placed, nothing is held.
     */
    @Test
    void testPlace()
    {
        final Item arrows = pick(6, 0);

        assertTrue(press(cellX(6), cellY(2)));

        assertNull(ui.getHeld());
        assertSame(arrows, backpack.getItemAt(6, 2));
        assertNull(backpack.getItemAt(6, 0));
    }

    /**
     * Row "an item held, primary on one stack of the same definition": the held stack is poured; the whole of it, or
     * the part that fits, the rest staying held.
     */
    @Test
    void testPour()
    {
        final Item arrows = backpack.getItemAt(6, 0);
        final Item more = pick(7, 0);

        assertTrue(press(cellX(6), cellY(0)));

        assertNull(ui.getHeld());
        assertEquals(90, arrows.getCount());
        assertFalse(backpack.getItems().contains(more));

        final Item potions = backpack.getItemAt(9, 0);
        final Item held = pick(5, 0);
        assertTrue(press(cellX(9), cellY(0)));

        assertSame(held, ui.getHeld());
        assertEquals(3, held.getCount());
        assertEquals(20, potions.getCount());
    }

    /**
     * Row "an item held, primary on a full stack of the same definition": a refusal of the model, nothing changes.
     */
    @Test
    void testFullStack()
    {
        final Item potions = backpack.getItemAt(5, 0);
        final Item held = pick(9, 0);

        assertTrue(press(cellX(5), cellY(0)));

        assertSame(held, ui.getHeld());
        assertEquals(3, held.getCount());
        assertEquals(20, potions.getCount());
    }

    /**
     * Row "an item held, primary on one other item": the two are exchanged. The sword, 1 by 3, aims at the cells
     * {@code (3, 0)} to {@code (3, 2)} from the center of {@code (3, 1)}: the shield at {@code (3, 0)} and a free cell.
     */
    @Test
    void testExchange()
    {
        final Item shield = backpack.getItemAt(3, 0);
        final Item sword = pick(0, 1);

        assertTrue(press(cellX(3), cellY(1)));

        assertSame(shield, ui.getHeld());
        assertSame(sword, backpack.getItemAt(3, 0));
        assertSame(sword, backpack.getItemAt(3, 2));
        assertNull(backpack.getItemAt(4, 0));
        assertNull(shield.getInventory());
    }

    /**
     * A listener that fills the cells an exchange frees, a legal use of it, cannot make the held item disappear: the
     * exchange is one change of the inventory, reported once it is complete (KIT-10, ADR-0467).
     */
    @Test
    void testExchangeListenerFills()
    {
        final Item shield = backpack.getItemAt(3, 0);
        final Item sword = pick(0, 1);
        backpack.addListener(new InventoryListener()
        {
            @Override
            public void onItemRemoved(Inventory inventory, Item item, int column, int row)
            {
                inventory.place(new Item(ReferencePanel.ARROW, 1), column, row);
            }
        });

        assertTrue(press(cellX(3), cellY(1)));

        assertSame(shield, ui.getHeld());
        assertSame(backpack, sword.getInventory());
        assertSame(sword, backpack.getItemAt(3, 0));
        assertNull(shield.getInventory());
    }

    /**
     * Row "an item held, primary on two items or more": nothing changes. The sword aims at the potions and the scrolls
     * of the column 5.
     */
    @Test
    void testSeveralItems()
    {
        final Item potions = backpack.getItemAt(5, 0);
        final Item sword = pick(0, 1);

        assertTrue(press(cellX(5), cellY(1)));

        assertSame(sword, ui.getHeld());
        assertSame(potions, backpack.getItemAt(5, 0));
    }

    /**
     * Row "an item held, primary on cells outside the grid": nothing changes. The sword aimed from the last row covers
     * the rows 2 to 4 of a grid of 4 rows.
     */
    @Test
    void testOutsideGrid()
    {
        final Item sword = pick(0, 1);

        assertTrue(press(cellX(6), cellY(3)));

        assertSame(sword, ui.getHeld());
        assertNull(backpack.getItemAt(6, 2));
    }

    /**
     * Row "an item held, primary refused by the model": the content of a pocket refuses a pocket, on free cells and in
     * an exchange, which puts the other item back at its cell.
     */
    @Test
    void testFilterRefusal()
    {
        final Item pouch = new Item(ReferencePanel.BELT_POUCH);
        assertTrue(backpack.place(pouch, 6, 1));
        final Item arrows = new Item(ReferencePanel.ARROW, 5);
        assertTrue(pouch.getContent().place(arrows, 0, 0));
        pouchPanel.bind(POUCH, pouch.getContent());
        ui.add(pouchPanel);
        assertSame(pouch, pick(6, 1));

        assertTrue(press(POUCH_GRID + 48, POUCH_GRID + 16));
        assertSame(pouch, ui.getHeld());
        assertEquals(1, pouch.getContent().getItems().size());

        assertTrue(press(POUCH_GRID + 16, POUCH_GRID + 16));
        assertSame(pouch, ui.getHeld());
        assertSame(arrows, pouch.getContent().getItemAt(0, 0));
        assertEquals(5, arrows.getCount());
    }

    /**
     * An exchange the filter refuses is decided beforehand (ADR-0180): highlighted in the refuse color, and the press
     * changes nothing, the listeners of the inventory seeing no removal and no addition; an exchange the filter
     * accepts is highlighted in the accept color.
     */
    @Test
    void testRefusedExchange()
    {
        final Item pouch = new Item(ReferencePanel.BELT_POUCH);
        assertTrue(backpack.place(pouch, 6, 1));
        final Item arrows = new Item(ReferencePanel.ARROW, 5);
        assertTrue(pouch.getContent().place(arrows, 0, 0));
        final int[] events = new int[1];
        pouch.getContent().addListener(new InventoryListener()
        {
            @Override
            public void onItemAdded(Inventory inventory, Item item)
            {
                events[0]++;
            }

            @Override
            public void onItemRemoved(Inventory inventory, Item item, int column, int row)
            {
                events[0]++;
            }
        });
        pouchPanel.bind(POUCH, pouch.getContent());
        ui.add(pouchPanel);
        assertSame(pouch, pick(6, 1));

        move(POUCH_GRID + 16, POUCH_GRID + 16);
        final List<RecordedCommand> top = frame(LAYER + 2);

        assertHighlight(top.get(0), new int[]
        {
            POUCH_GRID, POUCH_GRID, 2 * CELL, 2 * CELL
        }, REFUSE);
        assertTrue(press(POUCH_GRID + 16, POUCH_GRID + 16));
        assertSame(pouch, ui.getHeld());
        assertSame(arrows, pouch.getContent().getItemAt(0, 0));
        assertEquals(0, events[0]);

        assertTrue(press(cellX(6), cellY(1)));
        assertNull(ui.getHeld());
        final Item potions = pick(9, 0);
        assertSame(ReferencePanel.HEALTH_POTION, potions.getDefinition());
        move(cellX(0), cellY(1));
        assertHighlight(frame(LAYER + 2).get(0), new int[]
        {
            GRID_LEFT, GRID_TOP + CELL, CELL, CELL
        }, ACCEPT);
    }

    /**
     * Row "an item held, primary on a slot area that accepts it": equipped; the replaced item becomes held; a slot that
     * refuses the item changes nothing; nothing held, a primary press on an equipped item picks it.
     */
    @Test
    void testSlot()
    {
        final double slotX = PANEL_X + 8 + 16;
        final double slotY = PANEL_Y + 8 + 24;
        final Item worn = new Item(ReferencePanel.SHORT_SWORD);
        equipment.equip(ReferencePanel.WEAPON, worn);
        final Item sword = pick(0, 1);

        assertTrue(press(slotX, slotY));

        assertSame(sword, equipment.getItem(ReferencePanel.WEAPON));
        assertSame(worn, ui.getHeld());

        assertTrue(press(slotX + 64, slotY));
        assertSame(worn, ui.getHeld());
        assertNull(equipment.getItem(ReferencePanel.ARMOR));

        assertTrue(press(cellX(0), cellY(2)));
        assertNull(ui.getHeld());
        assertTrue(press(slotX, slotY));
        assertSame(sword, ui.getHeld());
        assertNull(equipment.getItem(ReferencePanel.WEAPON));
        assertTrue(press(slotX, slotY));
        assertNull(ui.getHeld());
        assertSame(sword, equipment.getItem(ReferencePanel.WEAPON));
    }

    /**
     * Row "an item held, primary outside every visible panel": the listener is asked to take it; it stays held when
     * declined, and is no longer held when taken; outside the frame, nothing is offered.
     */
    @Test
    void testOffered()
    {
        final Item arrows = pick(6, 0);

        assertTrue(press(20.0, 170.0));
        assertEquals(List.of(arrows), listener.offered);
        assertSame(arrows, ui.getHeld());

        assertTrue(update(ui, 20.0, 170.0, false, true, false, false));
        assertEquals(1, listener.offered.size());

        listener.take = true;
        assertFalse(press(20.0, 170.0));
        assertEquals(2, listener.offered.size());
        assertNull(ui.getHeld());
        assertFalse(backpack.getItems().contains(arrows));
    }

    /**
     * The split flag picks half of a stack, rounded up, the rest staying; a single item is picked whole.
     */
    @Test
    void testSplit()
    {
        final Item arrows = backpack.getItemAt(6, 0);

        assertTrue(update(ui, cellX(6), cellY(0), true, true, false, true));

        assertEquals(20, ui.getHeld().getCount());
        assertEquals(19, arrows.getCount());
        assertSame(ReferencePanel.ARROW, ui.getHeld().getDefinition());
        assertSame(arrows, backpack.getItemAt(6, 0));

        assertTrue(press(cellX(6), cellY(2)));
        final Item potions = backpack.getItemAt(9, 0);
        assertTrue(update(ui, cellX(9), cellY(0), true, true, false, true));
        assertEquals(2, ui.getHeld().getCount());
        assertEquals(1, potions.getCount());

        assertTrue(press(cellX(6), cellY(3)));
        final Item sword = backpack.getItemAt(0, 1);
        assertTrue(update(ui, cellX(0), cellY(1), true, true, false, true));
        assertSame(sword, ui.getHeld());
    }

    /**
     * A cancel puts the item back at its cell, or merges a split stack back, or places an exchanged item anywhere in
     * its inventory; with nothing held it does nothing and succeeds.
     */
    @Test
    void testCancel()
    {
        assertTrue(ui.cancel());

        final Item arrows = pick(6, 0);
        assertTrue(ui.cancel());
        assertNull(ui.getHeld());
        assertSame(arrows, backpack.getItemAt(6, 0));

        assertTrue(update(ui, cellX(6), cellY(0), true, true, false, true));
        assertTrue(ui.cancel());
        assertNull(ui.getHeld());
        assertEquals(39, arrows.getCount());

        final Item shield = backpack.getItemAt(3, 0);
        pick(0, 1);
        assertTrue(press(cellX(3), cellY(1)));
        assertSame(shield, ui.getHeld());
        assertTrue(ui.cancel());
        assertNull(ui.getHeld());
        assertSame(backpack, shield.getInventory());
    }

    /**
     * A cancel keeps the item held when its cell is taken and its inventory has no room, and returns {@code false}.
     */
    @Test
    void testCancelNoRoom()
    {
        final Inventory small = new Inventory(1, 1);
        final Item arrows = new Item(ReferencePanel.ARROW, 39);
        small.add(arrows);
        panel.bind(ReferencePanel.BACKPACK, small);
        assertSame(arrows, pick(0, 0));
        assertTrue(small.place(new Item(ReferencePanel.HEALTH_POTION), 0, 0));

        assertFalse(ui.cancel());

        assertSame(arrows, ui.getHeld());
        assertEquals(39, arrows.getCount());
    }

    /**
     * A cancel puts an item picked from a slot back in its slot, and keeps it held when the slot is taken.
     */
    @Test
    void testCancelSlot()
    {
        final double slotX = PANEL_X + 8 + 16;
        final double slotY = PANEL_Y + 8 + 24;
        final Item sword = new Item(ReferencePanel.SHORT_SWORD);
        equipment.equip(ReferencePanel.WEAPON, sword);
        assertTrue(press(slotX, slotY));
        assertSame(sword, ui.getHeld());

        assertTrue(ui.cancel());
        assertSame(sword, equipment.getItem(ReferencePanel.WEAPON));

        assertTrue(press(slotX, slotY));
        final Item other = new Item(ReferencePanel.SHORT_SWORD);
        equipment.equip(ReferencePanel.WEAPON, other);
        assertFalse(ui.cancel());
        assertSame(sword, ui.getHeld());
    }

    /**
     * An update with an item held and no visible panel cancels and handles no press; when the cancel fails, the item
     * stays held and the update returns {@code true}.
     */
    @Test
    void testCancelHidden()
    {
        final Item arrows = pick(6, 0);
        panel.setVisible(false);

        assertFalse(press(cellX(6), cellY(0)));

        assertNull(ui.getHeld());
        assertSame(arrows, backpack.getItemAt(6, 0));
        assertTrue(listener.isEmpty());

        panel.setVisible(true);
        final Inventory small = new Inventory(1, 1);
        small.add(new Item(ReferencePanel.ARROW, 39));
        panel.bind(ReferencePanel.BACKPACK, small);
        final Item held = pick(0, 0);
        assertTrue(small.place(new Item(ReferencePanel.HEALTH_POTION), 0, 0));
        panel.setVisible(false);
        assertTrue(press(20.0, 170.0));
        assertSame(held, ui.getHeld());
        assertTrue(listener.isEmpty());
    }

    /**
     * An item is carried from the backpack panel to the pouch panel, and back.
     */
    @Test
    void testTwoPanels()
    {
        final Item pouch = new Item(ReferencePanel.BELT_POUCH);
        pouchPanel.bind(POUCH, pouch.getContent());
        ui.add(pouchPanel);
        assertEquals(List.of(panel, pouchPanel), ui.getPanels());
        final Item arrows = pick(6, 0);

        assertTrue(press(POUCH_GRID + 24, POUCH_GRID + 24));

        assertNull(ui.getHeld());
        assertSame(arrows, pouch.getContent().getItemAt(1, 1));
        assertNull(backpack.getItemAt(6, 0));

        assertTrue(press(POUCH_GRID + 24, POUCH_GRID + 24));
        assertTrue(press(cellX(6), cellY(2)));
        assertSame(arrows, backpack.getItemAt(6, 2));
        assertTrue(pouch.getContent().getItems().isEmpty());
    }

    /**
     * The topmost visible panel under the pointer takes the press, even on a part without an area; once it is hidden,
     * the panel below takes it.
     */
    @Test
    void testTopmost()
    {
        final Item pouch = new Item(ReferencePanel.BELT_POUCH);
        final Item arrows = new Item(ReferencePanel.ARROW, 5);
        assertTrue(pouch.getContent().place(arrows, 1, 0));
        pouchPanel.bind(POUCH, pouch.getContent());
        pouchPanel.setPosition(GRID_LEFT - POUCH_GRID, GRID_TOP - POUCH_GRID);
        ui.add(pouchPanel);
        final Item armor = backpack.getItemAt(1, 0);
        final Item shield = backpack.getItemAt(4, 0);

        assertSame(arrows, pick(1, 0));
        assertTrue(ui.cancel());
        assertSame(armor, backpack.getItemAt(1, 0));

        assertTrue(press(GRID_LEFT + 4 * CELL + 2, cellY(0)));
        assertNull(ui.getHeld());
        assertSame(shield, backpack.getItemAt(4, 0));

        pouchPanel.setVisible(false);
        assertSame(shield, pick(4, 0));
    }

    /**
     * The update returns whether the pointer was over a visible panel or an item is held: a hidden panel takes no
     * press; outside the frame the pointer is over nothing.
     */
    @Test
    void testReturned()
    {
        assertTrue(move(cellX(0), cellY(0)));
        assertTrue(move(PANEL_X, PANEL_Y));
        assertFalse(move(PANEL_X - 0.5, PANEL_Y));
        assertFalse(move(20.0, 170.0));
        assertFalse(update(ui, cellX(6), cellY(0), false, true, false, false));
        assertNull(ui.getHeld());

        pick(6, 0);
        assertTrue(move(20.0, 170.0));
        assertTrue(ui.cancel());

        panel.setVisible(false);
        assertFalse(press(cellX(6), cellY(0)));
        assertNull(ui.getHeld());
    }

    /**
     * The highlight of free cells in the accept color and the held stack under the pointer with its count, on the
     * layer above the panel.
     */
    @Test
    void testRenderHeld()
    {
        pick(6, 0);
        move(cellX(6), cellY(2));

        final List<RecordedCommand> top = frame(LAYER + 1);

        assertEquals(4, top.size());
        assertHighlight(top.get(0), new int[]
        {
            GRID_LEFT + 6 * CELL, GRID_TOP + 2 * CELL, CELL, CELL
        }, ACCEPT);
        final int left = (int) cellX(6) - ReferencePanel.ARROW_SIZE / 2;
        final int iconTop = (int) cellY(2) - ReferencePanel.ARROW_SIZE / 2;
        assertImage(top.get(1), ReferencePanel.icon("arrow"), new int[]
        {
            0, 0, ReferencePanel.ARROW_SIZE, ReferencePanel.ARROW_SIZE
        }, left, iconTop);
        final int glyph = ReferencePanel.GLYPH;
        final int right = left + ReferencePanel.ARROW_SIZE;
        assertImage(top.get(2), ReferencePanel.FONT_IMAGE, new int[]
        {
            3 * glyph, 0, glyph, glyph
        }, right - 2 * ReferencePanel.ADVANCE, iconTop);
        assertImage(top.get(3), ReferencePanel.FONT_IMAGE, new int[]
        {
            9 * glyph, 0, glyph, glyph
        }, right - ReferencePanel.ADVANCE, iconTop);
    }

    /**
     * The highlight in the refuse color over two items; a single item has no count; the atlas source rectangle of the
     * potion icon; the highlight of a slot area that accepts the item; no highlight outside the panels, and no held
     * item outside the frame.
     */
    @Test
    void testRenderHighlight()
    {
        assertSame(ReferencePanel.SHORT_SWORD, pick(0, 1).getDefinition());
        move(cellX(5), cellY(1));

        List<RecordedCommand> top = frame(LAYER + 1);

        assertEquals(2, top.size());
        assertHighlight(top.get(0), new int[]
        {
            GRID_LEFT + 5 * CELL, GRID_TOP, CELL, 3 * CELL
        }, REFUSE);
        assertImage(top.get(1), ReferencePanel.icon("short_sword"), new int[]
        {
            0, 0, CELL, 3 * CELL
        }, (int) cellX(5) - CELL / 2, (int) cellY(1) - 3 * CELL / 2);

        move(PANEL_X + 8 + 16, PANEL_Y + 8 + 24);
        top = frame(LAYER + 1);
        assertHighlight(top.get(0), new int[]
        {
            PANEL_X + 8, PANEL_Y + 8, 32, 48
        }, ACCEPT);

        move(20.0, 170.0);
        top = frame(LAYER + 1);
        assertEquals(1, top.size());
        assertImage(top.get(0), ReferencePanel.icon("short_sword"), new int[]
        {
            0, 0, CELL, 3 * CELL
        }, 20 - CELL / 2, 170 - 3 * CELL / 2);

        update(ui, 20.0, 170.0, false, false, false, false);
        assertTrue(frame(LAYER + 1).isEmpty());

        assertTrue(press(cellX(0), cellY(2)));
        pick(9, 0);
        move(cellX(9), cellY(2));
        top = frame(LAYER + 1);
        assertEquals(3, top.size());
        assertImage(top.get(1), ReferencePanel.ATLAS, new int[]
        {
            ReferencePanel.POTION_X, 0, CELL, CELL
        }, (int) cellX(9) - CELL / 2, (int) cellY(2) - CELL / 2);
    }

    /**
     * Each panel on its own layer from the base, the highlight and the held item on the layer above the last panel;
     * nothing on that layer with nothing held; a highlight of a panel hidden after the update is not drawn.
     */
    @Test
    void testRenderLayers()
    {
        pouchPanel.setPosition(0, 120);
        pouchPanel.bind(POUCH, new Inventory(4, 2));
        ui.add(pouchPanel);

        assertTrue(frame(LAYER + 2).isEmpty());
        assertEquals(1 + 40 + 10 + 9, frame(LAYER).size());

        pick(6, 0);
        move(POUCH_GRID + 8, 120 + POUCH_GRID + 8);
        final List<RecordedCommand> top = frame(LAYER + 2);
        assertEquals(4, top.size());
        assertHighlight(top.get(0), new int[]
        {
            POUCH_GRID, 120 + POUCH_GRID, CELL, CELL
        }, ACCEPT);

        pouchPanel.setVisible(false);
        assertEquals(3, frame(LAYER + 2).size());
    }

    /**
     * A held item whose icon no panel acquired is refused before any command is added; a removed panel is forgotten.
     */
    @Test
    void testRenderMissingIcon()
    {
        pouchPanel.close();
        pouchPanel = new InventoryPanel(pouchLayout(), style, List.of(ReferencePanel.SCROLL), cache);
        ui.add(pouchPanel);
        pick(6, 0);
        ui.remove(panel);
        assertEquals(List.of(pouchPanel), ui.getPanels());
        move(POUCH_GRID + 8, POUCH_GRID + 8);

        commands.clear();
        assertThrows(IllegalStateException.class, () -> ui.render(commands, WIDTH, HEIGHT, LAYER));
        assertEquals(0, commands.size());
        assertTrue(ui.cancel());
    }

    /**
     * The arguments refused.
     */
    @Test
    void testArguments()
    {
        final ItemCatalog catalog = ReferencePanel.catalog();
        assertThrows(IllegalArgumentException.class, () -> new InventoryUi(null, catalog, listener, cache, backend));
        assertThrows(IllegalArgumentException.class, () -> new InventoryUi(style, null, listener, cache, backend));
        assertThrows(IllegalArgumentException.class, () -> new InventoryUi(style, catalog, null, cache, backend));
        assertThrows(IllegalArgumentException.class, () -> new InventoryUi(style, catalog, listener, null, backend));
        assertThrows(IllegalArgumentException.class, () -> new InventoryUi(style, catalog, listener, cache, null));
        assertThrows(IllegalArgumentException.class, () -> ui.update(null, false));
        assertThrows(IllegalArgumentException.class, () -> ui.add(null));
        assertThrows(IllegalArgumentException.class, () -> ui.add(panel));
        assertThrows(IllegalArgumentException.class, () -> ui.remove(null));
        assertThrows(IllegalArgumentException.class, () -> ui.remove(pouchPanel));
        assertThrows(IllegalArgumentException.class, () -> ui.render(null, WIDTH, HEIGHT, LAYER));
        assertThrows(IllegalArgumentException.class, () -> ui.render(commands, 0, HEIGHT, LAYER));
        assertThrows(IllegalArgumentException.class, () -> ui.render(commands, WIDTH, 0, LAYER));
        final List<InventoryPanel> panels = ui.getPanels();
        assertThrows(UnsupportedOperationException.class, panels::clear);
        assertSame(style, ui.getStyle());
    }

    /**
     * The default listener takes nothing and does nothing.
     */
    @Test
    void testDefaultListener()
    {
        final InventoryUiListener nothing = new InventoryUiListener()
        {
            // The default methods
        };
        try (InventoryUi plain = new InventoryUi(style, ReferencePanel.catalog(), nothing, cache, backend))
        {
            plain.add(panel);
            assertTrue(update(plain, PANEL_X + 24, PANEL_Y + 140, true, true, false, false));
            assertTrue(update(plain, cellX(5), cellY(0), true, false, true, false));
            assertTrue(update(plain, cellX(6), cellY(0), true, true, false, false));
            assertTrue(update(plain, 20.0, 170.0, true, true, false, false));
            assertSame(ReferencePanel.ARROW, plain.getHeld().getDefinition());
            assertTrue(plain.cancel());
        }
    }

    /**
     * The tooltip image of the theme is acquired by the screen and released at its close; a closed screen is neither
     * updated nor drawn; an image missing leaves nothing behind (ADR-0477).
     */
    @Test
    void testClose()
    {
        final UiTheme theme = style.getTheme();
        final InventoryStyle imaged = new InventoryStyle(theme.withTooltipImage(slice(ReferencePanel.TEXT_IMAGE)));
        final InventoryStyle missing = new InventoryStyle(theme.withTooltipImage(slice(new ResourceKey("no.png"))));
        final ItemCatalog catalog = ReferencePanel.catalog();
        final int before = cache.size();
        assertThrows(ResourceException.class, () -> new InventoryUi(missing, catalog, listener, cache, backend));
        assertEquals(before, cache.size());

        final InventoryUi screen = new InventoryUi(imaged, catalog, listener, cache, backend);
        assertEquals(before + 1, cache.size());
        screen.close();
        screen.close();
        assertEquals(before, cache.size());
        assertThrows(IllegalStateException.class, () -> screen.update(input, false));
        assertThrows(IllegalStateException.class, () -> screen.render(commands, WIDTH, HEIGHT, LAYER));
    }

    /**
     * Updating with an item held and the pointer moving over the grid, then drawing the frame, allocates nothing
     * (ADR-0019): a round of {@value #STEPS} steps allocates less than {@value #ALLOCATION_TOLERANCE} bytes, the bytes
     * the JVM may allocate once while it compiles the code, where one allocation per step would be at least 16 bytes
     * per step.
     */
    @Test
    void testNoAllocation()
    {
        pick(6, 0);
        final int[] result = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                final double x = GRID_LEFT + i % (10 * CELL);
                final double y = GRID_TOP + i % (4 * CELL);
                if (update(ui, x, y, true, false, false, false))
                {
                    result[0]++;
                }
                commands.clear();
                ui.render(commands, WIDTH, HEIGHT, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
        assertTrue(ui.cancel());
    }

    /**
     * A listener recording its calls.
     */
    private static final class Recorder implements InventoryUiListener
    {
        /** The panels of the calls. */
        private final List<InventoryPanel> panels = new ArrayList<>();
        /** The buttons pressed. */
        private final List<String> buttons = new ArrayList<>();
        /** The items used. */
        private final List<Item> used = new ArrayList<>();
        /** The items offered. */
        private final List<Item> offered = new ArrayList<>();
        /** {@code true} to take the items offered. */
        private boolean take;

        /**
         * Creates the recorder.
         */
        Recorder()
        {
            super();
        }

        /**
         * Tells whether nothing was called.
         *
         * @return {@code true} if no call was recorded.
         */
        boolean isEmpty()
        {
            return panels.isEmpty() && offered.isEmpty();
        }

        @Override
        public void onButtonPressed(InventoryPanel panel, String button)
        {
            panels.add(panel);
            buttons.add(button);
        }

        @Override
        public void onItemUsed(InventoryPanel panel, Item item)
        {
            panels.add(panel);
            used.add(item);
        }

        @Override
        public boolean onItemOffered(Item item)
        {
            offered.add(item);
            return take;
        }
    }
}
