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

import java.util.List;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemAttribute;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDefinitionBuilder;
import com.b3dgs.lionengine.inventory.ItemQuality;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The reference backpack of {@code features/inventory.md} for the tests of the interface: the definitions of the
 * reference content built in code, the backpack filled as {@code InventoryExample} fills it, the equipment with the
 * slots {@code weapon}, {@code shield} and {@code armor}, the layout of {@code backpack.json} built in code, and its
 * images written in memory.
 *
 * <p>
 * The images are test data chosen to cover each drawing rule: the background is half the size of the panel and the
 * cell image half the size of a cell (both drawn at scale 2), the arrow icon is 8 by 8 pixels (scale 2 in a cell of
 * 16), the potion icon is the rectangle {@code (16, 0, 16, 16)} of an atlas, and the other icons have the size of
 * their cells. The font has the ten digits, 8 by 8 pixels, advancing 6 pixels; the text font of the tooltip tests has
 * the characters of {@link #TEXT}, 8 by 8 pixels, advancing 6 pixels.
 * </p>
 *
 * <p>
 * The short sword is magic, with the level 4, the damage 7 and one description line; the other items are common,
 * without attributes or description. The catalog declares the qualities {@code common} (white) and {@code magic}, the
 * attributes {@code level}, {@code damage} and {@code armor}, and the description color.
 * </p>
 *
 * <p>
 * The backpack holds, in the row-major order of the items: the leather armor at {@code (1, 0)}, a round shield at
 * {@code (3, 0)}, 20 potions at {@code (5, 0)}, 39 arrows at {@code (6, 0)}, 51 arrows at {@code (7, 0)}, 2 scrolls at
 * {@code (8, 0)}, 3 potions at {@code (9, 0)}, the short sword at {@code (0, 1)}, 2 scrolls at {@code (5, 1)} and a
 * round shield at {@code (8, 2)}.
 * </p>
 */
final class ReferencePanel
{
    /** Columns of the backpack. */
    static final int COLUMNS = 10;
    /** Rows of the backpack. */
    static final int ROWS = 4;
    /** Width of the panel. */
    static final int WIDTH = 176;
    /** Height of the panel. */
    static final int HEIGHT = 152;
    /** Left edge of the grid area in the panel. */
    static final int GRID_X = 8;
    /** Top edge of the grid area in the panel. */
    static final int GRID_Y = 64;
    /** Size of a cell. */
    static final int CELL_SIZE = 16;
    /** Id of the grid area. */
    static final String BACKPACK = "backpack";
    /** Slot of the weapon. */
    static final String WEAPON = "weapon";
    /** Slot of the armor. */
    static final String ARMOR = "armor";
    /** Slot of the shield. */
    static final String SHIELD = "shield";
    /** Button of the sort. */
    static final String SORT = "sort";
    /** Button of the close. */
    static final String CLOSE = "close";
    /** Key of the background image. */
    static final String BACKGROUND = "inventory/backpack_panel.png";
    /** Key of the cell image. */
    static final String CELL = "inventory/cell.png";
    /** Key of the atlas holding the potion icon. */
    static final String ATLAS = "inventory/items.png";
    /** Key of the font image. */
    static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/digits.png");
    /** Id of the font sheet. */
    static final ResourceKey FONT = new ResourceKey("sheets/digits");
    /** Characters of the font. */
    static final String DIGITS = "0123456789";
    /** Key of the text font image. */
    static final ResourceKey TEXT_IMAGE = new ResourceKey("fonts/text.png");
    /** Id of the text font sheet. */
    static final ResourceKey TEXT_FONT = new ResourceKey("sheets/text");
    /** Characters of the text font: the letters, the digits and the punctuation of the descriptions. */
    static final String TEXT = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:._";
    /** Color of the magic quality. */
    static final int MAGIC_COLOR = 0xFF6969FF;
    /** Color of the level attribute. */
    static final int LEVEL_COLOR = 0xFFFFFFFF;
    /** Color of the damage attribute. */
    static final int DAMAGE_COLOR = 0xFFFF8040;
    /** Color of the description lines. */
    static final int DESCRIPTION_COLOR = 0xFFA0A0A0;
    /** Level attribute. */
    static final String LEVEL = "level";
    /** Damage attribute. */
    static final String DAMAGE = "damage";
    /** Description line of the short sword. */
    static final String SWORD_DESCRIPTION = "A light blade.";
    /** Size of a glyph. */
    static final int GLYPH = 8;
    /** Advance of a character. */
    static final int ADVANCE = 6;
    /** Left edge of the potion icon in the atlas. */
    static final int POTION_X = 16;
    /** Size of the arrow icon. */
    static final int ARROW_SIZE = 8;
    /** Short sword: weapon, 1 by 3, magic, level 4, damage 7, one description line. */
    static final ItemDefinition SHORT_SWORD = new ItemDefinitionBuilder("short_sword").name("Short sword")
                                                                                     .category("weapon")
                                                                                     .quality("magic")
                                                                                     .icon(icon("short_sword"))
                                                                                     .size(1, 3)
                                                                                     .attribute(LEVEL, 4.0)
                                                                                     .attribute(DAMAGE, 7.0)
                                                                                     .description(SWORD_DESCRIPTION)
                                                                                     .build();
    /** Round shield: shield, 2 by 2. */
    static final ItemDefinition ROUND_SHIELD = builder("round_shield", SHIELD).size(2, 2).build();
    /** Leather armor: armor, 2 by 3. */
    static final ItemDefinition LEATHER_ARMOR = builder("leather_armor", ARMOR).size(2, 3).build();
    /** Health potion: potion, stacks of 20, its icon a rectangle of the atlas. */
    static final ItemDefinition HEALTH_POTION = new ItemDefinitionBuilder("health_potion").name("Health potion")
                                                                                         .category("potion")
                                                                                         .quality("common")
                                                                                         .icon(ATLAS,
                                                                                               POTION_X,
                                                                                               0,
                                                                                               CELL_SIZE,
                                                                                               CELL_SIZE)
                                                                                         .maxStack(20)
                                                                                         .build();
    /** Arrow: ammunition, stacks of 99. */
    static final ItemDefinition ARROW = builder("arrow", "ammunition").maxStack(99).build();
    /** Scroll: paper, 1 by 2, stacks of 10. */
    static final ItemDefinition SCROLL = builder("scroll", "paper").size(1, 2).maxStack(10).build();
    /** Belt pouch: pocket, 2 by 2, not in the backpack. */
    static final ItemDefinition BELT_POUCH = builder("belt_pouch", "pocket").size(2, 2).container(4, 2).build();
    /** The reference definitions. */
    static final List<ItemDefinition> DEFINITIONS = List.of(SHORT_SWORD,
                                                            ROUND_SHIELD,
                                                            LEATHER_ARMOR,
                                                            HEALTH_POTION,
                                                            ARROW,
                                                            SCROLL,
                                                            BELT_POUCH);

    /**
     * Returns a builder of a reference definition, its icon the whole image {@code inventory/<id>.png}.
     *
     * @param id The id.
     * @param category The category.
     * @return The builder.
     */
    private static ItemDefinitionBuilder builder(String id, String category)
    {
        return new ItemDefinitionBuilder(id).name(id).category(category).quality("common").icon(icon(id));
    }

    /**
     * Returns the icon key of a reference item.
     *
     * @param id The id of the item.
     * @return The key {@code inventory/<id>.png}.
     */
    static String icon(String id)
    {
        return "inventory/" + id + ".png";
    }

    /**
     * Builds the catalog of the reference definitions.
     *
     * @return The catalog: the qualities {@code common} and {@code magic}, the attributes {@code level},
     *         {@code damage} and {@code armor}, the description color and {@link #DEFINITIONS}.
     */
    static ItemCatalog catalog()
    {
        return new ItemCatalog(List.of(new ItemQuality("common", "Common", 0xFFFFFFFF),
                                       new ItemQuality("magic", "Magic", MAGIC_COLOR)),
                               List.of(new ItemAttribute(LEVEL, "Level", LEVEL_COLOR),
                                       new ItemAttribute(DAMAGE, "Damage", DAMAGE_COLOR),
                                       new ItemAttribute("armor", "Armor", 0xFF80C0FF)),
                               DESCRIPTION_COLOR,
                               DEFINITIONS);
    }

    /**
     * Builds the layout of {@code backpack.json} in code.
     *
     * @return The layout.
     */
    static PanelLayout layout()
    {
        return new PanelLayout(WIDTH,
                               HEIGHT,
                               BACKGROUND,
                               List.of(new GridArea(BACKPACK, GRID_X, GRID_Y, CELL_SIZE, CELL_SIZE, CELL)),
                               List.of(new PanelArea(WEAPON, 8, 8, 32, 48),
                                       new PanelArea(ARMOR, 72, 8, 32, 48),
                                       new PanelArea(SHIELD, 136, 8, 32, 48)),
                               List.of(new PanelArea(SORT, 8, 132, 32, 16), new PanelArea(CLOSE, 136, 132, 32, 16)));
    }

    /**
     * Fills the backpack as {@code InventoryExample.fill()} does.
     *
     * @return The backpack.
     */
    static Inventory fill()
    {
        final Inventory backpack = new Inventory(COLUMNS, ROWS);
        final Item sword = new Item(SHORT_SWORD);
        backpack.add(sword);
        backpack.add(new Item(LEATHER_ARMOR));
        backpack.add(new Item(ROUND_SHIELD));
        backpack.add(new Item(HEALTH_POTION, 15));
        backpack.add(new Item(ARROW, 80));
        backpack.add(new Item(ARROW, 70));
        final Item scrolls = new Item(SCROLL, 4);
        backpack.add(scrolls);
        backpack.place(new Item(ROUND_SHIELD), 8, 2);
        backpack.add(new Item(HEALTH_POTION, 8));
        backpack.take(ARROW, 60);
        backpack.place(backpack.split(scrolls, 2), 5, 1);
        backpack.move(sword, 0, 1);
        return backpack;
    }

    /**
     * Creates the reference equipment, empty.
     *
     * @return The equipment with the slots {@code weapon}, {@code shield} and {@code armor}, each accepting the category
     *         of its name.
     */
    static Equipment equipment()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot(WEAPON, List.of(WEAPON));
        equipment.addSlot(SHIELD, List.of(SHIELD));
        equipment.addSlot(ARMOR, List.of(ARMOR));
        return equipment;
    }

    /**
     * Writes the images of the reference panel in memory.
     *
     * @return The provider holding the background, the cell, the atlas, every icon and the two fonts.
     */
    static FakeResourceProvider images()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        put(provider, BACKGROUND, WIDTH / 2, HEIGHT / 2);
        put(provider, CELL, CELL_SIZE / 2, CELL_SIZE / 2);
        put(provider, ATLAS, 64, CELL_SIZE);
        put(provider, icon("short_sword"), CELL_SIZE, 48);
        put(provider, icon("round_shield"), 32, 32);
        put(provider, icon("leather_armor"), 32, 48);
        put(provider, icon("arrow"), ARROW_SIZE, ARROW_SIZE);
        put(provider, icon("scroll"), CELL_SIZE, 32);
        put(provider, icon("belt_pouch"), 32, 32);
        put(provider, FONT_IMAGE.path(), GLYPH * DIGITS.length(), GLYPH);
        put(provider, TEXT_IMAGE.path(), GLYPH * TEXT.length(), GLYPH);
        return provider;
    }

    /**
     * Writes a transparent image in memory.
     *
     * @param provider The provider.
     * @param key The key of the image.
     * @param width The width.
     * @param height The height.
     */
    private static void put(FakeResourceProvider provider, String key, int width, int height)
    {
        provider.put(new ResourceKey(key), PngWriter.rgba(width, height, new int[width * height]).write());
    }

    /**
     * Private constructor.
     */
    private ReferencePanel()
    {
        throw new UnsupportedOperationException();
    }
}
