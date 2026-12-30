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
import com.b3dgs.lionengine.inventory.DescriptionLine;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Tests of the tooltip of {@link InventoryUi}: the description lines of the item under the pointer in their colors on
 * the box of the theme, the box kept inside the frame at each edge, no description again while the pointer
 * stays on one item, a description again when the item or its content changes, the inspect mode, and no allocation per
 * frame with the tooltip shown (REQ-INV-014, ADR-0171 decision 8, ADR-0179).
 *
 * <p>
 * The reference backpack panel is at {@code (72, 14)}: the center of its cell {@code (c, r)} is at
 * {@code (88 + 16 c, 86 + 16 r)}. The short sword covers the cells {@code (0, 1)} to {@code (0, 3)}; its default
 * description has four lines: {@code Short sword} in the magic color, {@code Level: 4}, {@code Damage: 7} and
 * {@code A light blade.}, the widest line 14 characters of 6 pixels: its box is 88 by 36 pixels with the padding of 2.
 * </p>
 */
final class TooltipTest
{
    /** Layer of the first panel; the tooltip is drawn on the layer above. */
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
    /** Width of the box of the sword description. */
    private static final int BOX_WIDTH = 88;
    /** Height of the box of the sword description. */
    private static final int BOX_HEIGHT = 36;
    /** Padding of the default style. */
    private static final int PADDING = UiTheme.DEFAULT_PADDING;
    /** Horizontal center of the sword. */
    private static final double SWORD_X = 88.0;
    /** Vertical center of the top cell of the sword. */
    private static final double SWORD_Y = 102.0;
    /** Color of the box of the default theme. */
    private static final int BACKGROUND = UiTheme.DEFAULT_TOOLTIP_COLOR;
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
        return PANEL_X + ReferencePanel.GRID_X + column * CELL + CELL / 2.0;
    }

    /**
     * Returns the vertical center of a cell of the backpack.
     *
     * @param row The row.
     * @return The position, in pixels of the frame.
     */
    private static double cellY(int row)
    {
        return PANEL_Y + ReferencePanel.GRID_Y + row * CELL + CELL / 2.0;
    }

    /**
     * Counts the commands of a tint.
     *
     * @param commands The commands.
     * @param tint The tint.
     * @return The number of commands with that tint.
     */
    private static int count(List<RecordedCommand> commands, int tint)
    {
        int count = 0;
        for (final RecordedCommand command : commands)
        {
            if (command.getTint() == tint)
            {
                count++;
            }
        }
        return count;
    }

    /** The input of a step, reused. */
    private final UiInput input = new UiInput();
    /** The recording backend. */
    private RecordingBackend backend;
    /** The cache. */
    private ImageCache cache;
    /** The sheets of the fonts. */
    private SheetGroup sheets;
    /** The text font. */
    private BitmapFont font;
    /** The style. */
    private InventoryStyle style;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The backpack panel, at {@code (72, 14)}. */
    private InventoryPanel panel;
    /** The reference backpack, bound to the panel. */
    private Inventory backpack;
    /** The reference equipment, empty, bound to the panel. */
    private Equipment equipment;
    /** The short sword, in the backpack. */
    private Item sword;
    /** The buttons pressed. */
    private List<String> buttons;
    /** The screen, with the backpack panel. */
    private InventoryUi ui;
    /** The number of descriptions made by the counting describer. */
    private int described;

    /**
     * Creates the screen with the backpack panel and the text font.
     */
    @BeforeEach
    void setUp()
    {
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(ReferencePanel.images()), backend);
        sheets = new SheetGroup(cache);
        font = new BitmapFont(sheets.add(ReferencePanel.TEXT_FONT,
                                         ReferencePanel.TEXT_IMAGE,
                                         new SheetGrid(ReferencePanel.GLYPH, ReferencePanel.GLYPH)),
                              ReferencePanel.TEXT,
                              ReferencePanel.ADVANCE);
        style = new InventoryStyle(new UiTheme(font));
        commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        panel = new InventoryPanel(ReferencePanel.layout(), style, ReferencePanel.DEFINITIONS, cache);
        panel.setPosition(PANEL_X, PANEL_Y);
        backpack = ReferencePanel.fill();
        sword = backpack.getItemAt(0, 1);
        panel.bind(ReferencePanel.BACKPACK, backpack);
        equipment = ReferencePanel.equipment();
        panel.bind(equipment);
        buttons = new ArrayList<>();
        ui = createUi(style);
        ui.add(panel);
    }

    /**
     * Creates a screen without panel, whose listener writes the buttons pressed.
     *
     * @param look The style.
     * @return The screen, to close.
     */
    private InventoryUi createUi(InventoryStyle look)
    {
        return new InventoryUi(look, ReferencePanel.catalog(), new InventoryUiListener()
        {
            @Override
            public void onButtonPressed(InventoryPanel source, String button)
            {
                buttons.add(button);
            }
        }, cache, backend);
    }

    /**
     * Closes the panel and releases the font.
     */
    @AfterEach
    void tearDown()
    {
        ui.close();
        panel.close();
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
     * Updates the screen without a press, the pointer inside the frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void hover(double x, double y)
    {
        update(ui, x, y, true, false, false, false);
    }

    /**
     * Updates the screen with a primary press, the pointer inside the frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void press(double x, double y)
    {
        update(ui, x, y, true, true, false, false);
    }

    /**
     * Draws a frame in a frame size and presents it.
     *
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @return The commands of the frame on the layer of the tooltip, in presentation order.
     */
    private List<RecordedCommand> frame(int width, int height)
    {
        commands.clear();
        ui.render(commands, width, height, LAYER);
        backend.present(commands);
        final List<RecordedCommand> result = new ArrayList<>();
        for (final RecordedCommand command : backend.getLastFrame())
        {
            if (command.getLayer() == LAYER + 1)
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
     * Checks the background command of a box.
     *
     * @param command The command.
     * @param left The expected left edge.
     * @param top The expected top edge.
     */
    private void assertBox(RecordedCommand command, int left, int top)
    {
        assertEquals(1, command.getSourceWidth());
        assertEquals(1, command.getSourceHeight());
        assertEquals((float) left, command.getX());
        assertEquals((float) top, command.getY());
        assertEquals((float) BOX_WIDTH, command.getScaleX());
        assertEquals((float) BOX_HEIGHT, command.getScaleY());
        assertEquals(BACKGROUND, command.getTint());
    }

    /**
     * Checks a glyph command.
     *
     * @param command The command.
     * @param character The character.
     * @param x The expected left edge.
     * @param y The expected top edge.
     * @param tint The expected tint.
     */
    private void assertGlyph(RecordedCommand command, char character, int x, int y, int tint)
    {
        assertEquals(texture(ReferencePanel.TEXT_IMAGE), command.getTexture());
        assertEquals(ReferencePanel.TEXT.indexOf(character) * ReferencePanel.GLYPH, command.getSourceX());
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals(tint, command.getTint());
    }

    /**
     * Returns a describer counting its calls and giving the default lines.
     *
     * @return The describer.
     */
    private ItemDescriber counting()
    {
        final ItemDescriber describer = ItemDescriber.createDefault(ReferencePanel.catalog());
        return item ->
        {
            described++;
            return describer.describe(item);
        };
    }

    /**
     * The pointer over the sword with nothing held: its four lines, each in its color, inside the padding of a box of
     * the background color, right of the pointer, after the panel, on the layer above it.
     */
    @Test
    void testLines()
    {
        hover(SWORD_X, SWORD_Y);

        assertSame(sword, ui.getTooltipItem());
        final List<RecordedCommand> top = frame(WIDTH, HEIGHT);
        assertEquals(1 + 10 + 7 + 8 + 12, top.size());
        final int left = (int) SWORD_X + InventoryUi.TOOLTIP_GAP;
        assertBox(top.get(0), left, (int) SWORD_Y);
        final int textLeft = left + PADDING;
        final int textTop = (int) SWORD_Y + PADDING;
        assertGlyph(top.get(1), 'S', textLeft, textTop, ReferencePanel.MAGIC_COLOR);
        assertGlyph(top.get(2), 'H', textLeft + ReferencePanel.ADVANCE, textTop, ReferencePanel.MAGIC_COLOR);
        assertGlyph(top.get(11), 'L', textLeft, textTop + ReferencePanel.GLYPH, ReferencePanel.LEVEL_COLOR);
        assertGlyph(top.get(18), 'D', textLeft, textTop + 2 * ReferencePanel.GLYPH, ReferencePanel.DAMAGE_COLOR);
        assertGlyph(top.get(26), 'A', textLeft, textTop + 3 * ReferencePanel.GLYPH, ReferencePanel.DESCRIPTION_COLOR);
        assertEquals(10, count(top, ReferencePanel.MAGIC_COLOR));
        assertEquals(7, count(top, ReferencePanel.LEVEL_COLOR));
        assertEquals(8, count(top, ReferencePanel.DAMAGE_COLOR));
        assertEquals(12, count(top, ReferencePanel.DESCRIPTION_COLOR));
    }

    /**
     * The theme of the style sets the box color, the padding and the scale of the box and the lines.
     */
    @Test
    void testStyle()
    {
        ui.close();
        final UiTheme theme = new UiTheme(font).withTooltipColor(0x80102030).withPadding(1).withScale(2);
        ui = createUi(new InventoryStyle(theme));
        ui.add(panel);
        hover(SWORD_X, SWORD_Y);

        final List<RecordedCommand> top = frame(WIDTH, HEIGHT);
        final RecordedCommand box = top.get(0);
        assertEquals((float) (2 * 84 + 2), box.getScaleX());
        assertEquals((float) (4 * 16 + 2), box.getScaleY());
        assertEquals(0x80102030, box.getTint());
        assertEquals(2.0F, top.get(1).getScaleX());
        assertEquals(box.getX() + 1.0F, top.get(1).getX());
    }

    /**
     * The box moves to stay inside the frame: left of the pointer at the right edge, against the left edge when there
     * is no room on either side, against the bottom edge, and against the top edge when the frame is too low.
     */
    @Test
    void testEdges()
    {
        hover(SWORD_X, SWORD_Y);
        assertBox(frame(WIDTH, HEIGHT).get(0), (int) SWORD_X + Tooltip.GAP, (int) SWORD_Y);
        assertBox(frame(WIDTH, 120).get(0), (int) SWORD_X + Tooltip.GAP, 120 - BOX_HEIGHT);
        assertBox(frame(WIDTH, BOX_HEIGHT - 1).get(0), (int) SWORD_X + Tooltip.GAP, 0);
        assertBox(frame(170, HEIGHT).get(0), 0, (int) SWORD_Y);
        assertBox(frame(BOX_WIDTH - 1, HEIGHT).get(0), 0, (int) SWORD_Y);

        panel.setPosition(150, PANEL_Y);
        final double x = 150 + ReferencePanel.GRID_X + CELL / 2.0;
        hover(x, SWORD_Y);
        assertBox(frame(250, HEIGHT).get(0), (int) x - Tooltip.GAP - BOX_WIDTH, (int) SWORD_Y);
        assertBox(frame(WIDTH, HEIGHT).get(0), (int) x + Tooltip.GAP, (int) SWORD_Y);

        assertEquals(10, Tooltip.left(6, 10, 30));
        assertEquals(12, Tooltip.left(26, 10, 30));
        assertEquals(0, Tooltip.left(5, 10, 12));
        assertEquals(20, Tooltip.top(25, 10, 30));
        assertEquals(0, Tooltip.top(5, 40, 30));
    }

    /**
     * On a mirrored screen the panel is at the other side of the frame with its inside unchanged, a press picks what is
     * drawn under it, the box opens at the left of the pointer with its lines at its right, or at its right without
     * room; removing the mirror brings the panel back (REQ-UI-011).
     */
    @Test
    void testMirror()
    {
        final int place = PANEL_X - CELL;
        final double swordX = SWORD_X - CELL;
        panel.setPosition(place, PANEL_Y);
        final int shift = WIDTH - 2 * place - ReferencePanel.layout().width();
        ui.setMirror(WIDTH);
        assertTrue(ui.isMirrored());
        assertEquals(place, panel.getX());
        final int x = (int) swordX + shift;
        hover(x, SWORD_Y);
        assertSame(sword, ui.getTooltipItem());
        final List<RecordedCommand> top = frame(WIDTH, HEIGHT);
        final int right = x - Tooltip.GAP;
        assertBox(top.get(0), right - BOX_WIDTH, (int) SWORD_Y);
        final int line = right - PADDING - "Level: 4".length() * ReferencePanel.ADVANCE;
        final int lineTop = (int) SWORD_Y + PADDING + ReferencePanel.GLYPH;
        assertGlyph(top.get(11), 'L', line, lineTop, ReferencePanel.LEVEL_COLOR);
        assertEquals((float) (place + shift), backend.getLastFrame().get(0).getX());
        assertEquals(10, Tooltip.leftMirrored(6, 10, 30));
        assertEquals(12, Tooltip.leftMirrored(26, 10, 30));

        press(x, SWORD_Y);
        assertSame(sword, ui.getHeld());
        ui.cancel();
        ui.removeMirror();
        assertFalse(ui.isMirrored());
        hover(swordX, SWORD_Y);
        assertSame(sword, ui.getTooltipItem());
        assertBox(frame(WIDTH, HEIGHT).get(0), (int) swordX + Tooltip.GAP, (int) SWORD_Y);

        ui.setMirror(WIDTH);
        ui.remove(panel);
        assertEquals(place, panel.getShownX());
        ui.add(panel);
        assertEquals(place + shift, panel.getShownX());
        assertThrows(IllegalArgumentException.class, () -> ui.setMirror(0));
        assertTrue(ui.isMirrored());
    }

    /**
     * The lines are described once while the pointer moves over one item, again for another item, for the same item
     * after another one, and when the count, a number or a text of the item changes, or the describer is another one.
     */
    @Test
    void testRecomputation()
    {
        ui.setDescriber(counting());
        hover(SWORD_X, SWORD_Y);
        hover(SWORD_X - 6.0, SWORD_Y + 20.0);
        hover(SWORD_X + 5.0, SWORD_Y + 38.0);
        frame(WIDTH, HEIGHT);
        frame(WIDTH, HEIGHT);
        assertEquals(1, described);

        hover(cellX(6), cellY(0));
        assertEquals(2, described);
        hover(SWORD_X, SWORD_Y);
        assertEquals(3, described);

        sword.setAttribute(ReferencePanel.DAMAGE, 9.0);
        hover(SWORD_X, SWORD_Y);
        assertEquals(4, described);
        assertEquals(8, count(frame(WIDTH, HEIGHT), ReferencePanel.DAMAGE_COLOR));
        sword.setAttribute(ReferencePanel.LEVEL, "IV");
        hover(SWORD_X, SWORD_Y);
        assertEquals(5, described);
        sword.setAttribute(ReferencePanel.LEVEL, "V");
        hover(SWORD_X, SWORD_Y);
        assertEquals(6, described);
        hover(SWORD_X, SWORD_Y);
        assertEquals(6, described);

        final Item arrows = backpack.getItemAt(6, 0);
        hover(cellX(6), cellY(0));
        assertEquals(7, described);
        backpack.place(backpack.split(arrows, 1), 4, 3);
        hover(cellX(6), cellY(0));
        assertEquals(8, described);

        ui.setDescriber(counting());
        hover(cellX(6), cellY(0));
        assertEquals(9, described);
    }

    /**
     * No description with an item held, over a button, over a panel area without item, outside the panels and outside
     * the frame; the description of an equipped item in its slot; none once its panel is removed.
     */
    @Test
    void testHidden()
    {
        hover(SWORD_X, SWORD_Y);
        press(SWORD_X, SWORD_Y);
        assertSame(sword, ui.getHeld());
        assertNull(ui.getTooltipItem());
        assertEquals(0, count(frame(WIDTH, HEIGHT), BACKGROUND));
        press(SWORD_X, cellY(2));
        assertNull(ui.getHeld());
        assertSame(sword, backpack.getItemAt(0, 1));

        hover(PANEL_X + 24, PANEL_Y + 140);
        assertNull(ui.getTooltipItem());
        hover(cellX(4), cellY(3));
        assertNull(ui.getTooltipItem());
        hover(20.0, 20.0);
        assertNull(ui.getTooltipItem());
        update(ui, SWORD_X, SWORD_Y, false, false, false, false);
        assertNull(ui.getTooltipItem());
        assertTrue(frame(WIDTH, HEIGHT).isEmpty());

        backpack.remove(sword);
        equipment.equip(ReferencePanel.WEAPON, sword);
        hover(PANEL_X + 24, PANEL_Y + 32);
        assertSame(sword, ui.getTooltipItem());
        ui.remove(panel);
        assertNull(ui.getTooltipItem());
        assertTrue(frame(WIDTH, HEIGHT).isEmpty());
    }

    /**
     * In the inspect mode: no description follows the pointer; a press on an item shows its description beside the
     * place pressed and picks nothing; it stays while the pointer moves; a press on another item shows that one; a
     * press on the same item, a secondary press, a removal of the item, a hidden panel or a change of mode hide it; a
     * press on a button hides it and presses the button.
     */
    @Test
    void testInspect()
    {
        assertFalse(ui.isInspect());
        ui.setInspect(true);
        assertTrue(ui.isInspect());
        hover(SWORD_X, SWORD_Y);
        assertNull(ui.getTooltipItem());

        press(SWORD_X, SWORD_Y);
        assertSame(sword, ui.getTooltipItem());
        assertNull(ui.getHeld());
        assertSame(sword, backpack.getItemAt(0, 1));
        hover(200.0, 20.0);
        assertSame(sword, ui.getTooltipItem());
        assertBox(frame(WIDTH, HEIGHT).get(0), (int) SWORD_X + Tooltip.GAP, (int) SWORD_Y);

        final Item scrolls = backpack.getItemAt(8, 0);
        press(cellX(8), cellY(0));
        assertSame(scrolls, ui.getTooltipItem());
        press(cellX(8), cellY(0));
        assertNull(ui.getTooltipItem());

        press(SWORD_X, SWORD_Y);
        press(PANEL_X + 24, PANEL_Y + 140);
        assertNull(ui.getTooltipItem());
        assertEquals(List.of(ReferencePanel.SORT), buttons);

        press(SWORD_X, SWORD_Y);
        press(cellX(4), cellY(3));
        assertNull(ui.getTooltipItem());

        press(SWORD_X, SWORD_Y);
        update(ui, SWORD_X, SWORD_Y, true, false, true, false);
        assertNull(ui.getTooltipItem());

        press(SWORD_X, SWORD_Y);
        backpack.remove(sword);
        hover(SWORD_X, SWORD_Y);
        assertNull(ui.getTooltipItem());
        backpack.place(sword, 0, 1);

        press(SWORD_X, SWORD_Y);
        panel.setVisible(false);
        hover(SWORD_X, SWORD_Y);
        assertNull(ui.getTooltipItem());
        panel.setVisible(true);

        press(SWORD_X, SWORD_Y);
        ui.setInspect(false);
        assertNull(ui.getTooltipItem());
        hover(SWORD_X, SWORD_Y);
        assertSame(sword, ui.getTooltipItem());
    }

    /**
     * In the inspect mode, an item held before the mode was switched on is placed as usual, and a slot item is
     * inspected in its slot.
     */
    @Test
    void testInspectHeldAndSlot()
    {
        press(SWORD_X, SWORD_Y);
        ui.setInspect(true);
        press(cellX(6), cellY(2));
        assertNull(ui.getHeld());
        assertSame(sword, backpack.getItemAt(6, 1));

        backpack.remove(sword);
        equipment.equip(ReferencePanel.WEAPON, sword);
        press(PANEL_X + 24, PANEL_Y + 32);
        assertSame(sword, ui.getTooltipItem());
        assertSame(sword, equipment.getItem(ReferencePanel.WEAPON));
        equipment.unequip(ReferencePanel.WEAPON);
        hover(PANEL_X + 24, PANEL_Y + 32);
        assertNull(ui.getTooltipItem());
    }

    /**
     * A describer of the game replaces the default one; one that refuses an item, or gives no lines, is an
     * {@link IllegalArgumentException} of the update and no description is shown; an empty description draws nothing.
     */
    @Test
    void testDescriber()
    {
        assertThrows(IllegalArgumentException.class, () -> ui.setDescriber(null));
        final ItemDescriber custom = item -> List.of(new DescriptionLine("X", 0xFF123456));
        ui.setDescriber(custom);
        assertSame(custom, ui.getDescriber());
        hover(SWORD_X, SWORD_Y);
        final List<RecordedCommand> top = frame(WIDTH, HEIGHT);
        assertEquals(2, top.size());
        assertEquals((float) (ReferencePanel.ADVANCE + 2 * PADDING), top.get(0).getScaleX());
        assertEquals(0xFF123456, top.get(1).getTint());

        ui.setDescriber(item -> List.of());
        hover(SWORD_X, SWORD_Y);
        assertSame(sword, ui.getTooltipItem());
        assertTrue(frame(WIDTH, HEIGHT).isEmpty());

        ui.setDescriber(item ->
        {
            throw new IllegalArgumentException("Refused");
        });
        assertThrows(IllegalArgumentException.class, () -> hover(SWORD_X, SWORD_Y));
        assertNull(ui.getTooltipItem());
        ui.setDescriber(item -> null);
        assertThrows(IllegalArgumentException.class, () -> hover(SWORD_X, SWORD_Y));
        assertNull(ui.getTooltipItem());
    }

    /**
     * Updating with the pointer moving over the sword and drawing the frame with its tooltip allocates nothing
     * (ADR-0019): a round of {@value #STEPS} steps allocates less than {@value #ALLOCATION_TOLERANCE} bytes, where one
     * allocation per step would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        hover(SWORD_X, SWORD_Y);
        final int[] result = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                final double x = PANEL_X + ReferencePanel.GRID_X + i % CELL;
                final double y = PANEL_Y + ReferencePanel.GRID_Y + CELL + i % (3 * CELL);
                hover(x, y);
                commands.clear();
                ui.render(commands, WIDTH, HEIGHT, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
        assertSame(sword, ui.getTooltipItem());
    }
}
