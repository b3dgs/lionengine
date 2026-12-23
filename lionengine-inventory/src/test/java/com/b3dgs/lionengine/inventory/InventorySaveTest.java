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
package com.b3dgs.lionengine.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Tests of {@link InventoryWriter} and {@link InventoryReader}: the stacks, the cells, the overridden attributes, the
 * pockets and the slots written and read back, the text written, the document embedded in the save of a game, the read
 * all or nothing and told as one change, and each refusal, which names what the catalog does not know (REQ-INV-001,
 * REQ-INV-004, REQ-INV-006, REQ-INV-008, ADR-0477).
 */
final class InventorySaveTest
{
    /** Name of the documents in the errors. */
    private static final String SOURCE = "save.json";
    /** The slot of the weapon. */
    private static final String WEAPON = "weapon";
    /** The slot of the pocket. */
    private static final String POCKET = "pocket";
    /** The text overriding a number. */
    private static final String BROKEN = "broken";
    /** Start of a document of one item, up to its members. */
    private static final String START = "{\"format\": \"lionengine.inventory\", \"version\": 1, \"items\": [{";
    /** End of a document of one item. */
    private static final String END = "}]}";

    /** The catalog of the reference items. */
    private final ItemCatalog catalog = createCatalog();
    /** The writer. */
    private final InventoryWriter writer = new InventoryWriter(catalog);
    /** The reader. */
    private final InventoryReader reader = new InventoryReader(catalog);
    /** The JSON writer. */
    private final JsonWriter json = new JsonWriter();
    /** The backpack saved. */
    private Inventory backpack;

    /**
     * Creates the catalog of the reference items.
     *
     * @return The catalog.
     */
    private static ItemCatalog createCatalog()
    {
        final List<ItemQuality> qualities = List.of(new ItemQuality("common", "Common", -1),
                                                    new ItemQuality("magic", "Magic", -1),
                                                    new ItemQuality("rare", "Rare", -1));
        final List<ItemAttribute> attributes = List.of(new ItemAttribute(ReferenceItems.LEVEL, "Level", -1),
                                                       new ItemAttribute(ReferenceItems.DAMAGE, "Damage", -1),
                                                       new ItemAttribute(ReferenceItems.ARMOR, "Armor", -1));
        final List<ItemDefinition> definitions = List.of(ReferenceItems.SHORT_SWORD,
                                                         ReferenceItems.ROUND_SHIELD,
                                                         ReferenceItems.LEATHER_ARMOR,
                                                         ReferenceItems.HEALTH_POTION,
                                                         ReferenceItems.SCROLL,
                                                         ReferenceItems.BELT_POUCH);
        return new ItemCatalog(qualities, attributes, -1, definitions);
    }

    /**
     * Creates an equipment with the slots of the test.
     *
     * @return The equipment, empty.
     */
    private static Equipment createEquipment()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot(WEAPON, List.of(WEAPON));
        equipment.addSlot("spare", List.of(WEAPON));
        equipment.addSlot(POCKET, List.of(POCKET));
        return equipment;
    }

    /**
     * Parses a document.
     *
     * @param text The JSON text.
     * @return The root.
     */
    private static JsonValue parse(String text)
    {
        return new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), SOURCE);
    }

    /**
     * Returns the document of an inventory.
     *
     * @param inventory The inventory.
     * @return The JSON text.
     */
    private String save(Inventory inventory)
    {
        json.reset();
        writer.write(json, inventory);
        return new String(json.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Fills a backpack with a sword that overrides two attributes, a stack of potions and a pouch that holds a scroll
     * and potions.
     */
    @BeforeEach
    void setUp()
    {
        backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        sword.setAttribute(ReferenceItems.LEVEL, 9.5);
        sword.setAttribute(ReferenceItems.DAMAGE, BROKEN);
        assertTrue(backpack.place(sword, 4, 1));
        assertTrue(backpack.place(new Item(ReferenceItems.HEALTH_POTION, 12), 0, 3));
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        assertTrue(backpack.place(pouch, 7, 0));
        assertTrue(pouch.getContent().place(new Item(ReferenceItems.SCROLL, 2), 1, 0));
        assertTrue(pouch.getContent().place(new Item(ReferenceItems.HEALTH_POTION), 3, 1));
    }

    /**
     * An inventory read back has the same items at the same cells, with their counts, attributes and content, and gives
     * the same text again.
     */
    @Test
    void testRoundTrip()
    {
        final String text = save(backpack);
        final Inventory read = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        reader.read(parse(text), read);

        assertArrayEquals(ReferenceItems.cells(backpack), ReferenceItems.cells(read));
        assertEquals(text, save(read));
        final Item sword = read.getItemAt(4, 1);
        assertSame(ReferenceItems.SHORT_SWORD, sword.getDefinition());
        assertEquals(9.5, sword.getNumber(ReferenceItems.LEVEL), 0.0);
        assertEquals(BROKEN, sword.getText(ReferenceItems.DAMAGE));
        assertEquals(12, read.getItemAt(0, 3).getCount());
        final Inventory content = read.getItemAt(7, 0).getContent();
        assertEquals(2, content.getItemAt(1, 0).getCount());
        assertEquals(1, content.getItemAt(3, 1).getCount());
    }

    /**
     * The text has the header, and only the members that differ from a new item.
     */
    @Test
    void testText()
    {
        final Inventory inventory = new Inventory(4, 4);
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        inventory.place(pouch, 0, 1);
        pouch.getContent().place(new Item(ReferenceItems.SCROLL, 2), 1, 0);
        inventory.place(new Item(ReferenceItems.SHORT_SWORD), 3, 0);

        assertEquals(String.join("\n",
                                 "{",
                                 "  \"format\": \"lionengine.inventory\",",
                                 "  \"version\": 1,",
                                 "  \"items\": [",
                                 "    {",
                                 "      \"item\": \"short_sword\",",
                                 "      \"column\": 3,",
                                 "      \"row\": 0",
                                 "    },",
                                 "    {",
                                 "      \"item\": \"belt_pouch\",",
                                 "      \"column\": 0,",
                                 "      \"row\": 1,",
                                 "      \"content\": [",
                                 "        {",
                                 "          \"item\": \"scroll\",",
                                 "          \"column\": 1,",
                                 "          \"row\": 0,",
                                 "          \"count\": 2",
                                 "        }",
                                 "      ]",
                                 "    }",
                                 "  ]",
                                 "}"),
                     save(inventory).strip());
    }

    /**
     * An equipment and an inventory are two members of the save of a game, each read back by itself; an empty slot
     * stays empty.
     */
    @Test
    void testEquipmentEmbedded()
    {
        final Equipment equipment = createEquipment();
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        pouch.getContent().place(new Item(ReferenceItems.SCROLL, 3), 0, 0);
        equipment.equip(POCKET, pouch);
        equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD));
        json.beginObject().name("bag");
        writer.write(json, backpack);
        json.name("worn");
        writer.write(json, equipment);
        json.endObject();

        final JsonValue root = new JsonReader().read(json.toBytes(), SOURCE);
        final Equipment read = createEquipment();
        reader.read(root.asObject().get("worn"), read);
        final Inventory bag = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        reader.read(root.asObject().get("bag"), bag);

        final Item sword = read.getItem(WEAPON);
        assertSame(ReferenceItems.SHORT_SWORD, sword.getDefinition());
        assertSame(read, sword.getEquipment());
        assertEquals(WEAPON, sword.getSlot());
        assertNull(read.getItem("spare"));
        assertEquals(3, read.getItem(POCKET).getContent().getItemAt(0, 0).getCount());
        assertEquals(3, bag.getItems().size());
    }

    /**
     * The listeners are told once every item is in place, in the order of the items; the items belong to the inventory
     * and to the equipment filled.
     */
    @Test
    void testListeners()
    {
        final Inventory read = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final List<Integer> sizes = new ArrayList<>();
        read.addListener(new InventoryListener()
        {
            @Override
            public void onItemAdded(Inventory inventory, Item item)
            {
                assertSame(read, item.getInventory());
                sizes.add(Integer.valueOf(inventory.getItems().size()));
            }
        });
        reader.read(parse(save(backpack)), read);
        final Integer all = Integer.valueOf(3);
        assertEquals(List.of(all, all, all), sizes);

        final Equipment equipment = createEquipment();
        final List<String> slots = new ArrayList<>();
        equipment.addListener(new EquipmentListener()
        {
            @Override
            public void onItemAdded(Equipment source, String slot, Item item)
            {
                slots.add(slot + (source.getItem(POCKET) != null));
            }
        });
        reader.read(parse("{\"format\": \"lionengine.inventory\", \"version\": 1, \"items\": ["
                          + "{\"item\": \"short_sword\", \"slot\": \"weapon\"}, "
                          + "{\"item\": \"belt_pouch\", \"slot\": \"pocket\"}]}"),
                    equipment);
        assertEquals(List.of("weapontrue", "pockettrue"), slots);
    }

    /**
     * An item in a grid of another size is read as long as it fits.
     */
    @Test
    void testOtherGrid()
    {
        final Inventory larger = new Inventory(ReferenceItems.COLUMNS + 2, ReferenceItems.ROWS + 1);
        reader.read(parse(save(backpack)), larger);
        assertEquals(3, larger.getItems().size());

        final Inventory smaller = new Inventory(ReferenceItems.COLUMNS - 2, ReferenceItems.ROWS);
        final JsonValue root = parse(save(backpack));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> reader.read(root, smaller));
        assertTrue(exception.getMessage().contains(SavedItem.ERROR_FIT + "belt_pouch"), exception.getMessage());
        assertTrue(smaller.getItems().isEmpty());
    }

    /**
     * What an inventory refuses is located and named, and nothing is changed.
     *
     * @param item The members of the saved item, {@code '} for the double quotes.
     * @param expected The end of the message of the error, with its name.
     * @param path The JSON path of the error.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value =
    {
        "'item': 'axe', 'column': 0, 'row': 0 | Item not declared by the catalog: axe | $.items[0].item",
        "'item': 'scroll', 'column': 0, 'row': 0, 'count': 11 | Count above the maximum stack of scroll: 11"
                                                                   + " | $.items[0].count",
        "'item': 'short_sword', 'column': 0, 'row': 0, 'attributes': {'armor': 1} | Attribute not declared by the"
                                                                   + " item: armor | $.items[0].attributes.armor",
        "'item': 'scroll', 'column': 0, 'row': 0, 'attributes': {'level': 1} | A stackable item overrides no"
                                                                   + " attribute: scroll | $.items[0].attributes",
        "'item': 'scroll', 'column': 0, 'row': 0, 'content': [] | Item is not a container: scroll"
                                                                   + " | $.items[0].content",
        "'item': 'scroll', 'column': 9, 'row': 3 | Cells taken or outside the grid for the item: scroll"
                                                                   + " | $.items[0].column",
        "'item': 'round_shield', 'column': 0, 'row': 0 | Item refused by the filter of the inventory: round_shield"
                                                                   + " | $.items[0].item",
        "'item': 'scroll', 'slot': 'weapon' | An item of an inventory has a column and a row, no slot"
                                                                   + " | $.items[0].slot",
        "'item': 'belt_pouch', 'column': 0, 'row': 0, 'content': [{'item': 'short_sword', 'column': 0, 'row': 0}]"
                                                                   + " | Item refused by the filter of the inventory:"
                                                                   + " short_sword | $.items[0].content[0].item",
        "'item': 'scroll', 'column': 0, 'row': 0}, {'item': 'scroll', 'column': 0, 'row': 1"
                                                                   + " | Cells taken or outside the grid for the item:"
                                                                   + " scroll | $.items[1].column",
        "'item': 'scroll', 'column': 0, 'row': 0, 'quantity': 2 | nknown | $.items[0].quantity"
    })
    void testRefused(String item, String expected, String path)
    {
        final Inventory inventory = new Inventory(ReferenceItems.COLUMNS,
                                                  ReferenceItems.ROWS,
                                                  definition -> definition != ReferenceItems.ROUND_SHIELD);
        final JsonValue root = parse(START + item.replace('\'', '"') + END);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> reader.read(root, inventory));

        assertTrue(exception.getMessage().contains(expected), exception.getMessage());
        assertEquals(path, exception.getPath());
        assertEquals(SOURCE, exception.getSource());
        assertTrue(inventory.getItems().isEmpty());
    }

    /**
     * What an equipment refuses is located and named, and nothing is changed.
     *
     * @param item The members of the saved item, {@code '} for the double quotes.
     * @param expected The end of the message of the error, with its name.
     * @param path The JSON path of the error.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value =
    {
        "'item': 'short_sword', 'slot': 'ring' | Slot not declared by the equipment: ring | $.items[0].slot",
        "'item': 'scroll', 'slot': 'weapon' | Category refused by the slot: paper | $.items[0].slot",
        "'item': 'short_sword', 'slot': 'weapon'}, {'item': 'short_sword', 'slot': 'weapon' | Slot given twice: weapon"
                                                                   + " | $.items[1].slot",
        "'item': 'short_sword', 'column': 0, 'row': 0 | An item of an equipment has a slot, no column nor row"
                                                                   + " | $.items[0].column"
    })
    void testRefusedSlot(String item, String expected, String path)
    {
        final Equipment equipment = createEquipment();
        final JsonValue root = parse(START + item.replace('\'', '"') + END);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> reader.read(root, equipment));

        assertTrue(exception.getMessage().contains(expected), exception.getMessage());
        assertEquals(path, exception.getPath());
        assertNull(equipment.getItem(WEAPON));
    }

    /**
     * Only an empty inventory and an empty equipment are filled.
     */
    @Test
    void testNotEmpty()
    {
        final JsonValue root = parse(save(backpack));
        assertThrows(IllegalArgumentException.class, () -> reader.read(root, backpack));

        final Equipment equipment = createEquipment();
        equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD));
        assertThrows(IllegalArgumentException.class, () -> reader.read(root, equipment));
    }

    /**
     * An item that is not of the catalog, or holds one, is refused by name before anything is written.
     */
    @Test
    void testWriteUnknown()
    {
        final Inventory inventory = new Inventory(4, 4);
        inventory.add(new Item(ReferenceItems.ARROW));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> writer.write(json, inventory));
        assertTrue(exception.getMessage().endsWith("arrow"), exception.getMessage());

        final ItemDefinition copy = ReferenceItems.builder("scroll", "Scroll", "paper", "common").build();
        final Equipment equipment = new Equipment();
        equipment.addSlot(POCKET, List.of(POCKET));
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        pouch.getContent().add(new Item(copy));
        equipment.equip(POCKET, pouch);
        assertThrows(IllegalArgumentException.class, () -> writer.write(json, equipment));

        json.nullValue();
        assertEquals("null", new String(json.toBytes(), StandardCharsets.UTF_8).strip());
    }

    /**
     * A number that is not finite is refused, naming the attribute and the item.
     */
    @Test
    void testWriteNotFinite()
    {
        backpack.getItemAt(4, 1).setAttribute(ReferenceItems.LEVEL, Double.NaN);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> writer.write(json, backpack));

        assertEquals("Attribute level of item short_sword is not finite: NaN", exception.getMessage());
    }

    /**
     * A {@code null} argument is refused.
     */
    @Test
    void testNull()
    {
        final Equipment equipment = new Equipment();
        final JsonValue root = JsonValue.of(0L);
        assertThrows(IllegalArgumentException.class, () -> new InventoryWriter(null));
        assertThrows(IllegalArgumentException.class, () -> new InventoryReader(null));
        assertThrows(IllegalArgumentException.class, () -> writer.write(null, backpack));
        assertThrows(IllegalArgumentException.class, () -> writer.write(json, (Inventory) null));
        assertThrows(IllegalArgumentException.class, () -> writer.write(null, equipment));
        assertThrows(IllegalArgumentException.class, () -> writer.write(json, (Equipment) null));
        assertThrows(IllegalArgumentException.class, () -> reader.read(null, backpack));
        assertThrows(IllegalArgumentException.class, () -> reader.read(root, (Inventory) null));
        assertThrows(IllegalArgumentException.class, () -> reader.read(null, equipment));
        assertThrows(IllegalArgumentException.class, () -> reader.read(root, (Equipment) null));
    }
}
