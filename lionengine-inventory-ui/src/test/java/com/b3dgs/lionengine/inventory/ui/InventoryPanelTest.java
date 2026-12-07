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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDefinitionBuilder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link InventoryPanel}: the recorded commands of the reference backpack, a hidden panel, the images released
 * at the close, the bindings and their refusals, and no allocation per frame (REQ-INV-011, REQ-INV-012, ADR-0171
 * decisions 4 and 7, ADR-0177).
 */
final class InventoryPanelTest
{
    /** Layer of the panel. */
    private static final int LAYER = 5;
    /** Layer of the font before the panel draws. */
    private static final int FONT_LAYER = 9;
    /** Left edge of the panel. */
    private static final int PANEL_X = 72;
    /** Top edge of the panel. */
    private static final int PANEL_Y = 14;
    /** Left edge of the grid on the frame. */
    private static final int GRID_LEFT = PANEL_X + ReferencePanel.GRID_X;
    /** Top edge of the grid on the frame. */
    private static final int GRID_TOP = PANEL_Y + ReferencePanel.GRID_Y;
    /** Commands of a background and the 40 cells. */
    private static final int BACKGROUND_AND_CELLS = 41;
    /** Commands of the reference frame: background, 40 cells, 10 icons, 9 digits, 1 equipped item. */
    private static final int FRAME = 61;
    /** Frames drawn by a round of the allocation test. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per frame. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** A definition whose icon image is missing. */
    private static final ItemDefinition RING = new ItemDefinitionBuilder("ring").name("Ring")
                                                                                .category("ring")
                                                                                .quality("common")
                                                                                .icon("inventory/ring.png")
                                                                                .build();

    /** The recording backend. */
    private RecordingBackend backend;
    /** The cache. */
    private ImageCache cache;
    /** The sheets of the font. */
    private SheetGroup sheets;
    /** The font. */
    private BitmapFont font;
    /** The style. */
    private UiStyle style;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The panel of the reference backpack, at {@code (72, 14)}. */
    private InventoryPanel panel;
    /** The reference backpack, bound to the panel. */
    private Inventory backpack;
    /** The reference equipment, bound to the panel, a short sword in its weapon slot. */
    private Equipment equipment;

    /**
     * Creates the panel of the reference backpack.
     */
    @BeforeEach
    void setUp()
    {
        final FakeResourceProvider provider = ReferencePanel.images();
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
        sheets = new SheetGroup(cache);
        font = new BitmapFont(sheets.add(ReferencePanel.FONT,
                                         ReferencePanel.FONT_IMAGE,
                                         new SheetGrid(ReferencePanel.GLYPH, ReferencePanel.GLYPH)),
                              ReferencePanel.DIGITS,
                              ReferencePanel.ADVANCE);
        font.setLayer(FONT_LAYER);
        style = new UiStyle(font);
        commands = new CommandBuffer(320, 180, 8);
        panel = new InventoryPanel(ReferencePanel.layout(), style, ReferencePanel.DEFINITIONS, cache);
        panel.setPosition(PANEL_X, PANEL_Y);
        backpack = ReferencePanel.fill();
        panel.bind(ReferencePanel.BACKPACK, backpack);
        equipment = ReferencePanel.equipment();
        equipment.equip(ReferencePanel.WEAPON, new Item(ReferencePanel.SHORT_SWORD));
        panel.bind(equipment);
    }

    /**
     * Closes the panel and releases the font.
     */
    @AfterEach
    void tearDown()
    {
        panel.close();
        sheets.release();
    }

    /**
     * Returns the texture of an image acquired by the panel.
     *
     * @param key The key of the image.
     * @return The texture.
     */
    private int texture(String key)
    {
        final Image image = cache.acquire(new ResourceKey(key), ImageCache.DECODED);
        final int texture = image.getTexture();
        image.release();
        return texture;
    }

    /**
     * Draws a frame and presents it.
     *
     * @return The commands of the frame, in presentation order.
     */
    private List<RecordedCommand> frame()
    {
        commands.clear();
        panel.render(commands, LAYER);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Checks a recorded command.
     *
     * @param command The command.
     * @param texture The expected texture.
     * @param source The expected source rectangle: left, top, width, height.
     * @param x The expected left edge.
     * @param y The expected top edge.
     * @param scale The expected scale, on both axes.
     */
    private static void assertCommand(RecordedCommand command, int texture, int[] source, int x, int y, float scale)
    {
        assertEquals(texture, command.getTexture());
        assertEquals(source[0], command.getSourceX());
        assertEquals(source[1], command.getSourceY());
        assertEquals(source[2], command.getSourceWidth());
        assertEquals(source[3], command.getSourceHeight());
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals(scale, command.getScaleX());
        assertEquals(scale, command.getScaleY());
        assertEquals(0.0F, command.getPivotX());
        assertEquals(0.0F, command.getPivotY());
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        assertEquals(LAYER, command.getLayer());
    }

    /**
     * Checks the icon of an item of the backpack.
     *
     * @param command The command.
     * @param key The key of the icon image.
     * @param column The column of the item.
     * @param row The row of the item.
     * @param size The size of the source rectangle: width, then height.
     * @param scale The expected scale.
     */
    private void assertIcon(RecordedCommand command, String key, int column, int row, int[] size, float scale)
    {
        final int cell = ReferencePanel.CELL_SIZE;
        assertCommand(command, texture(key), new int[]
        {
            0, 0, size[0], size[1]
        }, GRID_LEFT + column * cell, GRID_TOP + row * cell, scale);
    }

    /**
     * Checks the glyph of a digit.
     *
     * @param command The command.
     * @param digit The digit.
     * @param x The expected left edge.
     * @param y The expected top edge.
     */
    private void assertDigit(RecordedCommand command, int digit, int x, int y)
    {
        final int glyph = ReferencePanel.GLYPH;
        assertCommand(command, texture(ReferencePanel.FONT_IMAGE.path()), new int[]
        {
            digit * glyph, 0, glyph, glyph
        }, x, y, 1.0F);
    }

    /**
     * The reference backpack: the background scaled over the panel, the 40 cells scaled to their cells row by row, the
     * ten icons in the order of the items at their cells, the counts of the six stacks of more than one at the
     * bottom-right of their cells, then the sword centered in the weapon slot; every command on the layer of the
     * panel, the layer of the font restored.
     */
    @Test
    void testReferenceFrame()
    {
        final List<RecordedCommand> frame = frame();

        assertEquals(FRAME, frame.size());
        assertCommand(frame.get(0), texture(ReferencePanel.BACKGROUND), new int[]
        {
            0, 0, ReferencePanel.WIDTH / 2, ReferencePanel.HEIGHT / 2
        }, PANEL_X, PANEL_Y, 2.0F);
        final int cell = ReferencePanel.CELL_SIZE;
        for (int i = 0; i < ReferencePanel.COLUMNS * ReferencePanel.ROWS; i++)
        {
            final int column = i % ReferencePanel.COLUMNS;
            final int row = i / ReferencePanel.COLUMNS;
            assertCommand(frame.get(1 + i), texture(ReferencePanel.CELL), new int[]
            {
                0, 0, cell / 2, cell / 2
            }, GRID_LEFT + column * cell, GRID_TOP + row * cell, 2.0F);
        }

        final int[] armor =
        {
            32, 48
        };
        final int[] shield =
        {
            32, 32
        };
        final int[] arrow =
        {
            ReferencePanel.ARROW_SIZE, ReferencePanel.ARROW_SIZE
        };
        final int[] scroll =
        {
            16, 32
        };
        int rank = BACKGROUND_AND_CELLS;
        assertIcon(frame.get(rank++), ReferencePanel.icon("leather_armor"), 1, 0, armor, 1.0F);
        assertIcon(frame.get(rank++), ReferencePanel.icon("round_shield"), 3, 0, shield, 1.0F);
        assertPotion(frame.get(rank++), 5, 0);
        assertIcon(frame.get(rank++), ReferencePanel.icon("arrow"), 6, 0, arrow, 2.0F);
        assertIcon(frame.get(rank++), ReferencePanel.icon("arrow"), 7, 0, arrow, 2.0F);
        assertIcon(frame.get(rank++), ReferencePanel.icon("scroll"), 8, 0, scroll, 1.0F);
        assertPotion(frame.get(rank++), 9, 0);
        assertIcon(frame.get(rank++), ReferencePanel.icon("short_sword"), 0, 1, new int[]
        {
            16, 48
        }, 1.0F);
        assertIcon(frame.get(rank++), ReferencePanel.icon("scroll"), 5, 1, scroll, 1.0F);
        assertIcon(frame.get(rank++), ReferencePanel.icon("round_shield"), 8, 2, shield, 1.0F);

        assertDigit(frame.get(rank++), 2, 164, 86);
        assertDigit(frame.get(rank++), 0, 170, 86);
        assertDigit(frame.get(rank++), 3, 180, 86);
        assertDigit(frame.get(rank++), 9, 186, 86);
        assertDigit(frame.get(rank++), 5, 196, 86);
        assertDigit(frame.get(rank++), 1, 202, 86);
        assertDigit(frame.get(rank++), 2, 218, 102);
        assertDigit(frame.get(rank++), 3, 234, 86);
        assertDigit(frame.get(rank++), 2, 170, 118);

        assertCommand(frame.get(rank), texture(ReferencePanel.icon("short_sword")), new int[]
        {
            0, 0, 16, 48
        }, 88, 22, 1.0F);
        assertEquals(FONT_LAYER, font.getLayer());
    }

    /**
     * Checks the icon of a potion: the rectangle of the atlas.
     *
     * @param command The command.
     * @param column The column of the item.
     * @param row The row of the item.
     */
    private void assertPotion(RecordedCommand command, int column, int row)
    {
        final int cell = ReferencePanel.CELL_SIZE;
        assertCommand(command, texture(ReferencePanel.ATLAS), new int[]
        {
            ReferencePanel.POTION_X, 0, cell, cell
        }, GRID_LEFT + column * cell, GRID_TOP + row * cell, 1.0F);
    }

    /**
     * A count is drawn at the scale of the style, its right and bottom edges on those of the cells of its item.
     */
    @Test
    void testCountScale()
    {
        style.setScale(2);

        final List<RecordedCommand> frame = frame();

        final RecordedCommand first = frame.get(BACKGROUND_AND_CELLS + 10);
        assertEquals(176 - 4 * ReferencePanel.ADVANCE, first.getX());
        assertEquals(94 - 2 * ReferencePanel.GLYPH, first.getY());
        assertEquals(2.0F, first.getScaleX());
    }

    /**
     * A hidden panel draws nothing; shown again, it draws its frame.
     */
    @Test
    void testHidden()
    {
        assertTrue(panel.isVisible());
        panel.setVisible(false);

        assertFalse(panel.isVisible());
        assertTrue(frame().isEmpty());

        panel.setVisible(true);
        assertEquals(FRAME, frame().size());
    }

    /**
     * The close releases every image of the panel, its white pixel included, and leaves the font; a second close is
     * harmless; a closed panel is neither drawn nor bound, nor gives its white pixel.
     */
    @Test
    void testClose()
    {
        final int background = texture(ReferencePanel.BACKGROUND);
        final int cell = texture(ReferencePanel.CELL);
        final int sword = texture(ReferencePanel.icon("short_sword"));
        final int pouch = texture(ReferencePanel.icon("belt_pouch"));
        final int atlas = texture(ReferencePanel.ATLAS);
        final int white = panel.getWhiteTexture();
        assertEquals(11, cache.size());

        panel.close();

        assertEquals(1, cache.size());
        assertFalse(backend.isAlive(white));
        assertFalse(backend.isAlive(background));
        assertFalse(backend.isAlive(cell));
        assertFalse(backend.isAlive(sword));
        assertFalse(backend.isAlive(pouch));
        assertFalse(backend.isAlive(atlas));
        assertTrue(backend.isAlive(texture(ReferencePanel.FONT_IMAGE.path())));
        panel.close();
        assertEquals(1, cache.size());
        assertThrows(IllegalStateException.class, () -> panel.render(commands, LAYER));
        assertThrows(IllegalStateException.class, () -> panel.bind(ReferencePanel.BACKPACK, backpack));
        assertThrows(IllegalStateException.class, () -> panel.bind(equipment));
        assertThrows(IllegalStateException.class, () -> panel.getWhiteTexture());
    }

    /**
     * The white pixel is one opaque white image of the cache, shared by the panels of the cache: the close of one panel
     * keeps it for the other, the close of the last one releases it (ADR-0178).
     */
    @Test
    void testWhitePixel()
    {
        final ResourceKey key = new ResourceKey("lionengine/inventory-ui/white-pixel");
        assertTrue(cache.has(key, "white"));
        final Image image = cache.acquire(key, "white");
        assertEquals(1, image.getWidth());
        assertEquals(1, image.getHeight());
        assertEquals(0xFFFFFFFF, image.copyToBuffer().getPixel(0, 0));
        assertEquals(image.getTexture(), panel.getWhiteTexture());
        image.release();
        final InventoryPanel other = new InventoryPanel(ReferencePanel.layout(), style, List.of(), cache);
        assertEquals(panel.getWhiteTexture(), other.getWhiteTexture());

        panel.close();

        assertTrue(backend.isAlive(other.getWhiteTexture()));
        final int texture = other.getWhiteTexture();
        other.close();
        assertFalse(cache.has(key, "white"));
        assertFalse(backend.isAlive(texture));
    }

    /**
     * A panel that cannot acquire one of its images releases those it acquired.
     */
    @Test
    void testCreationFailure()
    {
        final PanelLayout layout = ReferencePanel.layout();
        final List<ItemDefinition> definitions = List.of(ReferencePanel.ARROW, RING);
        final int before = cache.size();

        assertThrows(ResourceException.class, () -> new InventoryPanel(layout, style, definitions, cache));
        assertEquals(before, cache.size());
    }

    /**
     * An inventory bound to a grid area replaces the one bound before; an unknown area, a grid that does not fit in
     * the panel and a {@code null} argument are refused, the binding unchanged.
     */
    @Test
    void testBindInventory()
    {
        assertSame(backpack, panel.getInventory(ReferencePanel.BACKPACK));
        final Inventory chest = new Inventory(ReferencePanel.COLUMNS, ReferencePanel.ROWS + 1);

        panel.bind(ReferencePanel.BACKPACK, chest);

        assertSame(chest, panel.getInventory(ReferencePanel.BACKPACK));
        final Inventory wide = new Inventory(ReferencePanel.COLUMNS + 1, 1);
        assertThrows(IllegalArgumentException.class, () -> panel.bind(ReferencePanel.BACKPACK, wide));
        final Inventory tall = new Inventory(1, ReferencePanel.ROWS + 2);
        assertThrows(IllegalArgumentException.class, () -> panel.bind(ReferencePanel.BACKPACK, tall));
        assertThrows(IllegalArgumentException.class, () -> panel.bind(ReferencePanel.WEAPON, backpack));
        assertThrows(IllegalArgumentException.class, () -> panel.bind(null, backpack));
        assertThrows(IllegalArgumentException.class, () -> panel.bind(ReferencePanel.BACKPACK, null));
        assertThrows(IllegalArgumentException.class, () -> panel.getInventory("chest"));
        assertSame(chest, panel.getInventory(ReferencePanel.BACKPACK));
    }

    /**
     * An equipment bound replaces the one bound before; one that lacks the slot of a slot area is refused, one with
     * more slots is taken.
     */
    @Test
    void testBindEquipment()
    {
        assertSame(equipment, panel.getEquipment());
        final Equipment partial = new Equipment();
        partial.addSlot(ReferencePanel.WEAPON, List.of(ReferencePanel.WEAPON));
        partial.addSlot(ReferencePanel.ARMOR, List.of(ReferencePanel.ARMOR));

        assertThrows(IllegalArgumentException.class, () -> panel.bind(partial));
        assertThrows(IllegalArgumentException.class, () -> panel.bind((Equipment) null));
        assertSame(equipment, panel.getEquipment());

        partial.addSlot(ReferencePanel.SHIELD, List.of(ReferencePanel.SHIELD));
        partial.addSlot("ring", List.of("ring"));
        panel.bind(partial);
        assertSame(partial, panel.getEquipment());
        assertEquals(BACKGROUND_AND_CELLS + 10 + 9, frame().size());
    }

    /**
     * A panel without background, cell image, inventory or equipment draws nothing; a bound grid without cell image
     * draws its items only.
     */
    @Test
    void testPlainLayout()
    {
        final PanelLayout layout = new PanelLayout(ReferencePanel.WIDTH,
                                                   ReferencePanel.HEIGHT,
                                                   null,
                                                   List.of(new GridArea(ReferencePanel.BACKPACK,
                                                                        ReferencePanel.GRID_X,
                                                                        ReferencePanel.GRID_Y,
                                                                        ReferencePanel.CELL_SIZE,
                                                                        ReferencePanel.CELL_SIZE,
                                                                        null)),
                                                   List.of(),
                                                   List.of());
        try (InventoryPanel plain = new InventoryPanel(layout, style, ReferencePanel.DEFINITIONS, cache))
        {
            assertNull(plain.getInventory(ReferencePanel.BACKPACK));
            assertNull(plain.getEquipment());
            assertSame(layout, plain.getLayout());
            assertSame(style, plain.getStyle());
            commands.clear();
            plain.render(commands, LAYER);
            assertEquals(0, commands.size());

            plain.bind(ReferencePanel.BACKPACK, backpack);
            plain.bind(new Equipment());
            plain.render(commands, LAYER);
            assertEquals(10 + 9, commands.size());
        }
    }

    /**
     * An equipped stack is drawn as its icon only, at its own size, centered in its slot area, the edges rounded down.
     */
    @Test
    void testEquippedStack()
    {
        final PanelLayout layout = new PanelLayout(40,
                                                   40,
                                                   null,
                                                   List.of(),
                                                   List.of(new PanelArea("quiver", 3, 4, 13, 15)),
                                                   List.of());
        final Equipment quiver = new Equipment();
        quiver.addSlot("quiver", List.of("ammunition"));
        quiver.equip("quiver", new Item(ReferencePanel.ARROW, 30));
        try (InventoryPanel slot = new InventoryPanel(layout, style, List.of(ReferencePanel.ARROW), cache))
        {
            slot.bind(quiver);
            slot.setPosition(10, 20);
            assertEquals(10, slot.getX());
            assertEquals(20, slot.getY());
            commands.clear();

            slot.render(commands, LAYER);

            assertEquals(1, commands.size());
            assertEquals(10 + 3 + 2, commands.getX(0));
            assertEquals(20 + 4 + 3, commands.getY(0));
            assertEquals(1.0F, commands.getScaleX(0));
        }
    }

    /**
     * An item whose icon the panel did not acquire, or a released font, is refused before any command is added.
     */
    @Test
    void testNotDrawable()
    {
        final List<ItemDefinition> definitions = List.of(ReferencePanel.SHORT_SWORD);
        try (InventoryPanel swords = new InventoryPanel(ReferencePanel.layout(), style, definitions, cache))
        {
            swords.bind(ReferencePanel.BACKPACK, backpack);
            commands.clear();
            assertThrows(IllegalStateException.class, () -> swords.render(commands, LAYER));
            assertEquals(0, commands.size());

            swords.bind(ReferencePanel.BACKPACK, new Inventory(1, 1));
            swords.bind(equipment);
            swords.render(commands, LAYER);
            assertEquals(BACKGROUND_AND_CELLS - ReferencePanel.COLUMNS * ReferencePanel.ROWS + 1 + 1, commands.size());

            final Equipment armor = ReferencePanel.equipment();
            armor.equip(ReferencePanel.ARMOR, new Item(ReferencePanel.LEATHER_ARMOR));
            swords.bind(armor);
            commands.clear();
            assertThrows(IllegalStateException.class, () -> swords.render(commands, LAYER));
            assertEquals(0, commands.size());
        }
        sheets.release();
        assertThrows(IllegalStateException.class, () -> panel.render(commands, LAYER));
        assertEquals(0, commands.size());
    }

    /**
     * The constructor and the drawing refuse a {@code null} argument.
     */
    @Test
    void testArguments()
    {
        final PanelLayout layout = ReferencePanel.layout();
        final List<ItemDefinition> definitions = ReferencePanel.DEFINITIONS;
        final List<ItemDefinition> holed = Arrays.asList(ReferencePanel.ARROW, null);
        assertThrows(IllegalArgumentException.class, () -> new InventoryPanel(null, style, definitions, cache));
        assertThrows(IllegalArgumentException.class, () -> new InventoryPanel(layout, null, definitions, cache));
        assertThrows(IllegalArgumentException.class, () -> new InventoryPanel(layout, style, null, cache));
        assertThrows(IllegalArgumentException.class, () -> new InventoryPanel(layout, style, holed, cache));
        assertThrows(IllegalArgumentException.class, () -> new InventoryPanel(layout, style, definitions, null));
        assertThrows(IllegalArgumentException.class, () -> panel.render(null, LAYER));
    }

    /**
     * Drawing a frame of the reference backpack allocates nothing (ADR-0019): a round of {@value #FRAMES} frames
     * allocates less than {@value #ALLOCATION_TOLERANCE} bytes, the bytes the JVM may allocate once while it compiles
     * the drawing, where one allocation per frame would be at least 16 bytes per frame.
     */
    @Test
    void testNoAllocation()
    {
        final int[] result = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                commands.clear();
                panel.render(commands, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }

    /**
     * A panel over packed images draws the frame of the reference panel, each image from its page at its place: the
     * same entries, each source moved by the place of its image (ADR-0228, REQ-ATLAS-002).
     */
    @Test
    void testPacked()
    {
        final List<String> keys = new ArrayList<>(List.of(ReferencePanel.BACKGROUND,
                                                          ReferencePanel.CELL,
                                                          ReferencePanel.ATLAS));
        for (final String id : List.of("short_sword", "round_shield", "leather_armor", "arrow", "scroll", "belt_pouch"))
        {
            keys.add(ReferencePanel.icon(id));
        }
        final Map<Integer, ResourceKey> plainKeys = new HashMap<>();
        final List<ResourceKey> resources = new ArrayList<>();
        for (final String key : keys)
        {
            plainKeys.put(Integer.valueOf(texture(key)), new ResourceKey(key));
            resources.add(new ResourceKey(key));
        }
        final List<RecordedCommand> expected = frame();
        final ImageCache packedCache = new ImageCache(new Resources(ReferencePanel.images()), backend);
        final ImageAtlas atlas = packedCache.pack(resources);
        final InventoryPanel packed = new InventoryPanel(ReferencePanel.layout(),
                                                         style,
                                                         ReferencePanel.DEFINITIONS,
                                                         packedCache);
        try
        {
            packed.setPosition(PANEL_X, PANEL_Y);
            packed.bind(ReferencePanel.BACKPACK, backpack);
            packed.bind(equipment);
            commands.clear();
            packed.render(commands, LAYER);
            backend.present(commands);
            final List<RecordedCommand> actual = backend.getLastFrame();

            assertEquals(1, atlas.getPageCount());
            assertEquals(expected.size(), actual.size());
            for (int rank = 0; rank < expected.size(); rank++)
            {
                final RecordedCommand plain = expected.get(rank);
                final RecordedCommand command = actual.get(rank);
                final ResourceKey key = plainKeys.get(Integer.valueOf(plain.getTexture()));
                final Image image = key == null ? null : atlas.get(key);
                final int dx = image == null ? 0 : image.getTextureX();
                final int dy = image == null ? 0 : image.getTextureY();
                assertTrue(image == null || image.getTexture() == command.getTexture());
                assertEquals(plain.getSourceX() + dx, command.getSourceX());
                assertEquals(plain.getSourceY() + dy, command.getSourceY());
                assertEquals(plain.getSourceWidth(), command.getSourceWidth());
                assertEquals(plain.getSourceHeight(), command.getSourceHeight());
                assertEquals(plain.getX(), command.getX());
                assertEquals(plain.getY(), command.getY());
                assertEquals(plain.getScaleX(), command.getScaleX());
            }
        }
        finally
        {
            packed.close();
            atlas.release();
        }
        assertEquals(0, packedCache.size());
    }
}
