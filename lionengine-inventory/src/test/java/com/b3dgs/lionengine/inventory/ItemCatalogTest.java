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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link ItemCatalog} and {@link ItemCatalogLoader}: the reference catalog file read, each refusal of a file
 * with its file, line and field, the catalog built in code and its refusals, the lookups (REQ-INV-001, REQ-DEF-001,
 * REQ-DEF-002, ADR-0170 decision 3, ADR-0173, ADR-0174).
 */
final class ItemCatalogTest
{
    /** Key of the reference catalog, a test resource copied from the one of the examples. */
    static final ResourceKey KEY = new ResourceKey("items.json");
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Opaque blue of the quality {@code magic}. */
    private static final int BLUE = 0xFF6969FF;
    /** Opaque yellow of the quality {@code rare}. */
    private static final int YELLOW = 0xFFFFFF64;
    /** Quality {@code magic}. */
    private static final String MAGIC = "magic";
    /** Error start of an unknown member. */
    private static final String UNKNOWN = "Unknown field";
    /** Error start of a value below 1. */
    private static final String BELOW_ONE = "Below the minimum 1: ";
    /** Error start of an empty text. */
    private static final String SHORTER = "Shorter than the minimum length 1: ";
    /** Error start of a malformed color. */
    private static final String COLOR = "Invalid color";
    /** Error start of a duplicate id. */
    private static final String TWICE = " id given twice: ";

    /**
     * Returns the resources of the reference catalog file.
     *
     * @return The resources over the test class path.
     */
    static Resources reference()
    {
        return new Resources(new ClassPathProvider(ItemCatalogTest.class.getClassLoader(),
                                                   "com/b3dgs/lionengine/inventory"));
    }

    /**
     * Returns the text of the reference catalog file, with Unix line endings whatever the checkout (Git converts them
     * on Windows), so that a replaced text spanning two lines is found.
     *
     * @return The text.
     */
    private static String referenceText()
    {
        final byte[] bytes = reference().readBytes(KEY, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        return new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /**
     * Loads the reference catalog with one text replaced.
     *
     * @param before The text to replace, present once in the reference file.
     * @param after The text put in its place.
     * @return The catalog.
     */
    private static ItemCatalog loadChanged(String before, String after)
    {
        final String text = referenceText();
        final int index = text.indexOf(before);
        assertTrue(index >= 0, before);
        assertEquals(index, text.lastIndexOf(before), before);
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(KEY, text.replace(before, after).getBytes(StandardCharsets.UTF_8));
        return new ItemCatalogLoader(new Resources(provider)).load(KEY);
    }

    /**
     * Returns the mistakes of a file and where they are reported.
     *
     * @return The cases: the text replaced, its replacement, the line, the field and the start of the message.
     */
    static Stream<Arguments> mistakes()
    {
        return Stream.of(Arguments.of("\"version\": 1", "\"version\": 2", 3, "version", "Unsupported version 2"),
                         Arguments.of("\"lionengine.items\"", "\"lionengine.sheet\"", 2, "format", "Unknown format lionengine.sheet"),
                         Arguments.of("\"descriptionColor\": \"#A0A0A0\",", "", 1, "descriptionColor", "Missing"),
                         Arguments.of("\"descriptionColor\"", "\"weight\": 3, \"descriptionColor\"", 15, "weight",
                                      UNKNOWN),
                         Arguments.of("\"Rare\",", "\"Rare\", \"glow\": true,", 8, "glow", UNKNOWN),
                         Arguments.of("\"Armor\",", "\"Armor\", \"max\": 9,", 13, "max", UNKNOWN),
                         Arguments.of("\"quality\": \"magic\",", "\"quality\": \"magic\", \"price\": 10,", 23,
                                      "price", UNKNOWN),
                         Arguments.of("\"paper\"]}", "\"paper\"], \"weight\": 1}", 85, "weight", UNKNOWN),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "{\"image\": \"a.png\", \"x\": 0, \"y\": 0, \"width\": 8, \"height\": 8, "
                                                                 + "\"frame\": 2}",
                                      66,
                                      "frame",
                                      UNKNOWN),
                         Arguments.of("{\"armor\": 5}", "{\"armor\": 5, \"comment\": \"tough\", \"speed\": 2}", 35,
                                      "speed", "Attribute not declared by the catalog: speed"),
                         Arguments.of("\"id\": \"round_shield\"", "\"id\": \"short_sword\"", 29, "id",
                                      "Item" + TWICE + "short_sword"),
                         Arguments.of("{\"id\": \"rare\"", "{\"id\": \"magic\"", 8, "id", "Quality" + TWICE + MAGIC),
                         Arguments.of("{\"id\": \"armor\"", "{\"id\": \"level\"", 13, "id",
                                      "Attribute" + TWICE + "level"),
                         Arguments.of("\"quality\": \"rare\"", "\"quality\": \"legendary\"", 45, "quality",
                                      "Quality not declared by the catalog: legendary"),
                         Arguments.of("\"damage\": 7}", "\"speed\": 7}", 24, "speed",
                                      "Attribute not declared by the catalog: speed"),
                         Arguments.of("{\"armor\": 5}", "{\"armor\": true}", 35, "armor",
                                      "Expected a number or a string, found a boolean"),
                         Arguments.of("\"width\": 1,", "\"width\": 0,", 21, "width", BELOW_ONE + "0"),
                         Arguments.of("\"height\": 3,\n      \"quality\": \"magic\"",
                                      "\"height\": -1,\n      \"quality\": \"magic\"",
                                      22,
                                      "height",
                                      BELOW_ONE + "-1"),
                         Arguments.of("\"maxStack\": 20", "\"maxStack\": 0", 54, "maxStack", BELOW_ONE + "0"),
                         Arguments.of("\"columns\": 4", "\"columns\": 0", 85, "columns", BELOW_ONE + "0"),
                         Arguments.of("\"columns\": 4, \"rows\": 2", "\"columns\": 100, \"rows\": 100", 85,
                                      "container", "Container grid above 4096 cells: 100 by 100"),
                         Arguments.of("\"maxStack\": 20,", "\"maxStack\": 20, \"container\": {\"columns\": 2, "
                                                           + "\"rows\": 2},",
                                      54, "container", "A container cannot be stackable"),
                         Arguments.of("\"#6969FF\"", "\"#6969F\"", 7, "color", COLOR),
                         Arguments.of("\"#80C0FF\"", "\"#80C0FG\"", 13, "color", COLOR),
                         Arguments.of("\"#A0A0A0\"", "\"A0A0A0\"", 15, "descriptionColor", COLOR),
                         Arguments.of("\"name\": \"Arrow\"", "\"name\": \"\"", 61, "name", SHORTER + "0"),
                         Arguments.of("\"paper\"]", "\"\"]", 85, "accepts", SHORTER + "0"),
                         Arguments.of("\"inventory/arrow.png\"", "3", 66, "icon",
                                      "Expected a string or an object, found an integer"),
                         Arguments.of("\"inventory/arrow.png\"", "\"\"", 66, "icon", SHORTER + "0"),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "\"inventory\\\\arrow.png\"",
                                      66,
                                      "icon",
                                      "Invalid resource key: inventory\\arrow.png"),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "{\"image\": \"/a.png\", \"x\": 0, \"y\": 0, \"width\": 1, \"height\": 1}",
                                      66,
                                      "image",
                                      "Invalid resource key: /a.png"),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "{\"image\": \"\", \"x\": 0, \"y\": 0, \"width\": 8, \"height\": 8}",
                                      66,
                                      "image",
                                      SHORTER + "0"),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "{\"image\": \"a.png\", \"x\": -1, \"y\": 0, \"width\": 8, \"height\": 8}",
                                      66,
                                      "x",
                                      "Below the minimum 0: -1"),
                         Arguments.of("\"inventory/arrow.png\"",
                                      "{\"image\": \"a.png\", \"x\": 0, \"y\": 0, \"width\": 0, \"height\": 8}",
                                      66,
                                      "width",
                                      BELOW_ONE + "0"));
    }

    /**
     * Creates the test.
     */
    ItemCatalogTest()
    {
        super();
    }

    /**
     * The reference catalog file gives the qualities, the attributes, the description color and the seven items of
     * the reference content, in the order of the file.
     */
    @Test
    void testReference()
    {
        final ItemCatalog catalog = new ItemCatalogLoader(reference()).load(KEY);

        assertEquals(List.of(new ItemQuality("common", "Common", WHITE),
                             new ItemQuality(MAGIC, "Magic", BLUE),
                             new ItemQuality("rare", "Rare", YELLOW)),
                     catalog.getQualities());
        assertEquals(List.of(new ItemAttribute(ReferenceItems.LEVEL, "Level", WHITE),
                             new ItemAttribute(ReferenceItems.DAMAGE, "Damage", 0xFFFF8040),
                             new ItemAttribute(ReferenceItems.ARMOR, "Armor", 0xFF80C0FF)),
                     catalog.getAttributes());
        assertEquals(0xFFA0A0A0, catalog.getDescriptionColor());
        final List<String> ids = new ArrayList<>();
        final List<ItemDefinition> definitions = catalog.getDefinitions();
        for (int i = 0; i < definitions.size(); i++)
        {
            ids.add(definitions.get(i).getId());
        }
        assertEquals(List.of("short_sword",
                             "round_shield",
                             "leather_armor",
                             "health_potion",
                             "arrow",
                             "scroll",
                             "belt_pouch"),
                     ids);
    }

    /**
     * The items of the reference file have the sizes, stacks, categories, qualities, attributes and description line
     * of the reference content.
     */
    @Test
    void testReferenceItems()
    {
        final ItemCatalog catalog = new ItemCatalogLoader(reference()).load(KEY);

        final ItemDefinition sword = catalog.getDefinition("short_sword");
        assertEquals("Short sword", sword.getName());
        assertEquals("weapon", sword.getCategory());
        assertEquals(1, sword.getWidth());
        assertEquals(3, sword.getHeight());
        assertFalse(sword.isStackable());
        assertEquals(MAGIC, sword.getQuality());
        assertEquals(List.of(ReferenceItems.LEVEL, ReferenceItems.DAMAGE), sword.getAttributeIds());
        assertEquals(4.0, sword.getNumber(ReferenceItems.LEVEL));
        assertEquals(7.0, sword.getNumber(ReferenceItems.DAMAGE));
        assertEquals(List.of("A light blade, quick in the hand."), sword.getDescription());
        assertEquals(new ItemIcon(new ResourceKey("inventory/short_sword.png")), sword.getIcon());

        final ItemDefinition scroll = catalog.getDefinition("scroll");
        assertEquals(1, scroll.getWidth());
        assertEquals(2, scroll.getHeight());
        assertEquals(10, scroll.getMaxStack());
        assertTrue(scroll.getAttributeIds().isEmpty());
        assertEquals(99, catalog.getDefinition("arrow").getMaxStack());
        assertEquals(20, catalog.getDefinition("health_potion").getMaxStack());
        assertEquals(12.0, catalog.getDefinition("leather_armor").getNumber(ReferenceItems.ARMOR));
        assertEquals(5.0, catalog.getDefinition("round_shield").getNumber(ReferenceItems.ARMOR));
    }

    /**
     * The belt pouch of the reference file is a container of 4 by 2 cells accepting potions and papers; every item has
     * the icon {@code inventory/<id>.png} and one description line.
     */
    @Test
    void testReferencePouchAndIcons()
    {
        final ItemCatalog catalog = new ItemCatalogLoader(reference()).load(KEY);

        final ItemDefinition pouch = catalog.getDefinition("belt_pouch");
        assertEquals(ReferenceItems.COMMON, pouch.getQuality());
        assertEquals("pocket", pouch.getCategory());
        assertTrue(pouch.isContainer());
        assertEquals(4, pouch.getContainerColumns());
        assertEquals(2, pouch.getContainerRows());
        assertEquals(List.of("potion", "paper"), pouch.getContainerAccepts());
        for (final ItemDefinition definition : catalog.getDefinitions())
        {
            assertEquals("inventory/" + definition.getId() + ".png", definition.getIcon().key().path());
            assertFalse(definition.getIcon().hasArea());
            assertEquals(1, definition.getDescription().size());
        }
    }

    /**
     * Optional members: an icon rectangle, a text attribute, a container accepting every category, comments, colors
     * with alpha and empty arrays.
     */
    @Test
    void testOptionalMembers()
    {
        final ItemCatalog catalog = loadChanged("\"inventory/arrow.png\"",
                                                "{\"image\": \"inventory/items.png\", \"x\": 16, \"y\": 0, "
                                                                           + "\"width\": 16, \"height\": 32, "
                                                                           + "\"comment\": \"second icon\"}");
        final ItemDefinition arrow = catalog.getDefinition("arrow");
        assertEquals(new ItemIcon(new ResourceKey("inventory/items.png"), 16, 0, 16, 32), arrow.getIcon());

        final ItemCatalog text = loadChanged("{\"armor\": 5}", "{\"armor\": \"unknown\"}");
        assertEquals("unknown", text.getDefinition("round_shield").getText(ReferenceItems.ARMOR));

        final ItemCatalog open = loadChanged(", \"accepts\": [\"potion\", \"paper\"]", ", \"comment\": \"any\"");
        assertFalse(open.getDefinition("belt_pouch").hasContainerAccepts());

        final ItemCatalog alpha = loadChanged("\"#A0A0A0\"", "\"#80a0a0a0\"");
        assertEquals(0x80A0A0A0, alpha.getDescriptionColor());

        final ItemCatalog empty = new ItemCatalog(List.of(), List.of(), 0, List.of());
        assertTrue(empty.getDefinitions().isEmpty());
        assertTrue(empty.getQualities().isEmpty());
        assertTrue(empty.getAttributes().isEmpty());
    }

    /**
     * Each mistake of a file is refused with the key of the file, the line and the field.
     *
     * @param before The text replaced.
     * @param after The text put in its place.
     * @param line The line of the error.
     * @param field The field of the error.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("mistakes")
    void testMistake(String before, String after, int line, String field, String message)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loadChanged(before, after));

        assertEquals(KEY.path(), error.getSource());
        assertEquals(line, error.getLine(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * The JSON path of a refusal locates the value in the file.
     */
    @Test
    void testMistakePath()
    {
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> loadChanged("\"quality\": \"rare\"",
                                                                         "\"quality\": \"legendary\""));

        assertEquals("$.items[2].quality", error.getPath());
        assertEquals("Quality not declared by the catalog: legendary (items.json:45:18, $.items[2].quality, quality)",
                     error.getMessage());
    }

    /**
     * A file that is missing, too large or not JSON is refused by the loader.
     */
    @Test
    void testLoaderErrors()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ItemCatalogLoader loader = new ItemCatalogLoader(new Resources(provider));
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        provider.put(KEY, "{\"format\": ".getBytes(StandardCharsets.UTF_8));
        assertThrows(DefinitionException.class, () -> loader.load(KEY));

        final ItemCatalogLoader small = new ItemCatalogLoader(reference(), new JsonReader(32, 8, 32));
        assertThrows(DefinitionException.class, () -> small.load(KEY));
    }

    /**
     * The loader and the reader refuse a {@code null} argument.
     */
    @Test
    void testNullArguments()
    {
        final Resources resources = reference();
        final ItemCatalogLoader loader = new ItemCatalogLoader(resources);

        assertThrows(IllegalArgumentException.class, () -> new ItemCatalogLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalogLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> ItemCatalog.read(null));
    }

    /**
     * A catalog built in code keeps the order of its lists, copies them, and finds each entry by id; an unknown id is
     * refused.
     */
    @Test
    void testBuiltInCode()
    {
        final ItemQuality common = new ItemQuality(ReferenceItems.COMMON, "Common", WHITE);
        final ItemQuality magic = new ItemQuality(MAGIC, "Magic", BLUE);
        final ItemAttribute level = new ItemAttribute(ReferenceItems.LEVEL, "Level", WHITE);
        final ItemAttribute damage = new ItemAttribute(ReferenceItems.DAMAGE, "Damage", WHITE);
        final ItemAttribute armor = new ItemAttribute(ReferenceItems.ARMOR, "Armor", WHITE);
        final List<ItemDefinition> definitions = new ArrayList<>(Arrays.asList(ReferenceItems.SHORT_SWORD,
                                                                               ReferenceItems.ARROW));
        final ItemCatalog catalog = new ItemCatalog(List.of(common, magic),
                                                    List.of(level, damage, armor),
                                                    YELLOW,
                                                    definitions);
        definitions.clear();

        assertEquals(List.of(ReferenceItems.SHORT_SWORD, ReferenceItems.ARROW), catalog.getDefinitions());
        assertSame(ReferenceItems.ARROW, catalog.getDefinition("arrow"));
        assertTrue(catalog.hasDefinition("arrow"));
        assertFalse(catalog.hasDefinition("scroll"));
        assertSame(magic, catalog.getQuality(MAGIC));
        assertTrue(catalog.hasQuality(MAGIC));
        assertFalse(catalog.hasQuality("rare"));
        assertSame(damage, catalog.getAttribute(ReferenceItems.DAMAGE));
        assertTrue(catalog.hasAttribute(ReferenceItems.ARMOR));
        assertFalse(catalog.hasAttribute("speed"));
        assertEquals(YELLOW, catalog.getDescriptionColor());
        final List<ItemDefinition> read = catalog.getDefinitions();
        assertThrows(UnsupportedOperationException.class, read::clear);

        assertThrows(IllegalArgumentException.class, () -> catalog.getDefinition("scroll"));
        assertThrows(IllegalArgumentException.class, () -> catalog.getQuality("rare"));
        assertThrows(IllegalArgumentException.class, () -> catalog.getAttribute("speed"));
        assertThrows(IllegalArgumentException.class, () -> catalog.getDefinition(null));
        assertThrows(IllegalArgumentException.class, () -> catalog.hasDefinition(null));
        assertThrows(IllegalArgumentException.class, () -> catalog.hasQuality(null));
        assertThrows(IllegalArgumentException.class, () -> catalog.hasAttribute(null));
    }

    /**
     * A catalog built in code refuses a {@code null} list or element, an id given twice, and a definition naming a
     * quality or an attribute it does not declare.
     */
    @Test
    void testBuiltInCodeRefused()
    {
        final List<ItemQuality> qualities = List.of(new ItemQuality(ReferenceItems.COMMON, "Common", WHITE),
                                                    new ItemQuality(MAGIC, "Magic", BLUE));
        final List<ItemAttribute> attributes = List.of(new ItemAttribute(ReferenceItems.LEVEL, "Level", WHITE),
                                                       new ItemAttribute(ReferenceItems.DAMAGE, "Damage", WHITE));
        final List<ItemDefinition> sword = List.of(ReferenceItems.SHORT_SWORD);
        final List<ItemQuality> withNull = Arrays.asList(qualities.get(0), null);
        final List<ItemQuality> twoCommon = List.of(qualities.get(0), qualities.get(0));
        final List<ItemAttribute> twoLevels = List.of(attributes.get(0), attributes.get(0));
        final List<ItemDefinition> twoSwords = List.of(ReferenceItems.SHORT_SWORD, ReferenceItems.SHORT_SWORD);
        final List<ItemDefinition> shield = List.of(ReferenceItems.ROUND_SHIELD);
        final List<ItemQuality> commonOnly = List.of(qualities.get(0));

        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(null, attributes, 0, sword));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(qualities, null, 0, sword));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(qualities, attributes, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(withNull, attributes, 0, sword));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(twoCommon, attributes, 0, sword));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(qualities, twoLevels, 0, sword));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(qualities, attributes, 0, twoSwords));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(qualities, attributes, 0, shield));
        assertThrows(IllegalArgumentException.class, () -> new ItemCatalog(commonOnly, attributes, 0, sword));
    }

    /**
     * A quality and an attribute declaration refuse a {@code null} or empty text.
     */
    @Test
    void testDeclarationsRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new ItemQuality(null, "Common", WHITE));
        assertThrows(IllegalArgumentException.class, () -> new ItemQuality("", "Common", WHITE));
        assertThrows(IllegalArgumentException.class, () -> new ItemQuality(ReferenceItems.COMMON, "", WHITE));
        assertThrows(IllegalArgumentException.class, () -> new ItemAttribute(null, "Level", WHITE));
        assertThrows(IllegalArgumentException.class, () -> new ItemAttribute(ReferenceItems.LEVEL, null, WHITE));
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = ItemCatalog.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
