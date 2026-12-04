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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ItemDefinition} and its builder: the defaults, the reference definitions, the container, the
 * attributes, the description, the icon, and each refusal (REQ-INV-001, ADR-0170, ADR-0172).
 */
final class ItemDefinitionTest
{
    /** Attribute absent from every definition. */
    private static final String ABSENT = "absent";
    /** Text attribute. */
    private static final String MATERIAL = "material";
    /** Category {@code potion}. */
    private static final String POTION = "potion";
    /** Category {@code paper}. */
    private static final String PAPER = "paper";

    /**
     * Returns a builder of a minimal definition.
     *
     * @return The builder with the required values set.
     */
    private static ItemDefinitionBuilder minimal()
    {
        return ReferenceItems.builder("stone", "Stone", "junk", ReferenceItems.COMMON);
    }

    /**
     * Creates the test.
     */
    ItemDefinitionTest()
    {
        super();
    }

    /**
     * A minimal definition takes the defaults: 1 by 1, not stackable, no container, no attribute, no description, the
     * whole image as icon.
     */
    @Test
    void testDefaults()
    {
        final ItemDefinition definition = minimal().build();

        assertEquals("stone", definition.getId());
        assertEquals("Stone", definition.getName());
        assertEquals("junk", definition.getCategory());
        assertEquals(ReferenceItems.COMMON, definition.getQuality());
        assertEquals(ItemDefinition.DEFAULT_WIDTH, definition.getWidth());
        assertEquals(ItemDefinition.DEFAULT_HEIGHT, definition.getHeight());
        assertEquals(ItemDefinition.DEFAULT_MAX_STACK, definition.getMaxStack());
        assertEquals(1, definition.getWidth());
        assertEquals(1, definition.getHeight());
        assertEquals(1, definition.getMaxStack());
        assertFalse(definition.isStackable());
        assertFalse(definition.isContainer());
        assertFalse(definition.hasContainerAccepts());
        assertNull(definition.getContainerAccepts());
        assertTrue(definition.getAttributeIds().isEmpty());
        assertTrue(definition.getDescription().isEmpty());
        assertEquals(ReferenceItems.ICON, definition.getIcon());
        assertFalse(definition.hasIconArea());
        assertThrows(IllegalStateException.class, definition::getContainerColumns);
        assertThrows(IllegalStateException.class, definition::getContainerRows);
        assertThrows(IllegalStateException.class, definition::getIconX);
        assertThrows(IllegalStateException.class, definition::getIconY);
        assertThrows(IllegalStateException.class, definition::getIconWidth);
        assertThrows(IllegalStateException.class, definition::getIconHeight);
    }

    /**
     * The reference definitions keep the sizes, stacks, categories, qualities and attributes of the page.
     */
    @Test
    void testReference()
    {
        final ItemDefinition sword = ReferenceItems.SHORT_SWORD;
        assertEquals("short_sword", sword.getId());
        assertEquals("weapon", sword.getCategory());
        assertEquals(1, sword.getWidth());
        assertEquals(3, sword.getHeight());
        assertEquals("magic", sword.getQuality());
        assertEquals(List.of(ReferenceItems.LEVEL, ReferenceItems.DAMAGE), sword.getAttributeIds());
        assertEquals(4.0, sword.getNumber(ReferenceItems.LEVEL));
        assertEquals(7.0, sword.getNumber(ReferenceItems.DAMAGE));

        final ItemDefinition armor = ReferenceItems.LEATHER_ARMOR;
        assertEquals(2, armor.getWidth());
        assertEquals(3, armor.getHeight());
        assertEquals("rare", armor.getQuality());
        assertEquals(12.0, armor.getNumber(ReferenceItems.ARMOR));

        assertEquals(99, ReferenceItems.ARROW.getMaxStack());
        assertTrue(ReferenceItems.ARROW.isStackable());
        assertEquals(20, ReferenceItems.HEALTH_POTION.getMaxStack());
        assertEquals(2, ReferenceItems.SCROLL.getHeight());
        assertEquals(10, ReferenceItems.SCROLL.getMaxStack());
        assertFalse(ReferenceItems.ROUND_SHIELD.isStackable());
    }

    /**
     * A container holds its grid size and its accepted categories: absent accepts every category, an empty list
     * accepts none, and a later call replaces an earlier one.
     */
    @Test
    void testContainer()
    {
        final ItemDefinitionBuilder builder = minimal().size(2, 2).container(4, 2, List.of(POTION, PAPER));
        final ItemDefinition pouch = builder.build();

        assertTrue(pouch.isContainer());
        assertEquals(4, pouch.getContainerColumns());
        assertEquals(2, pouch.getContainerRows());
        assertTrue(pouch.hasContainerAccepts());
        assertEquals(List.of(POTION, PAPER), pouch.getContainerAccepts());
        final List<String> accepts = pouch.getContainerAccepts();
        assertThrows(UnsupportedOperationException.class, () -> accepts.add("weapon"));

        final ItemDefinition open = builder.container(3, 1).build();
        assertTrue(open.isContainer());
        assertEquals(3, open.getContainerColumns());
        assertEquals(1, open.getContainerRows());
        assertFalse(open.hasContainerAccepts());
        assertNull(open.getContainerAccepts());

        final ItemDefinition closed = builder.container(1, 1, List.of()).build();
        assertTrue(closed.hasContainerAccepts());
        assertTrue(closed.getContainerAccepts().isEmpty());

        final ItemDefinition largest = builder.container(64, 64).build();
        assertEquals(Inventory.MAX_CELLS, largest.getContainerColumns() * largest.getContainerRows());
    }

    /**
     * The categories given to a container are copied.
     */
    @Test
    void testContainerCopy()
    {
        final List<String> categories = new ArrayList<>(List.of(POTION));
        final ItemDefinition pouch = minimal().container(2, 2, categories).build();
        categories.add(PAPER);

        assertEquals(List.of(POTION), pouch.getContainerAccepts());
    }

    /**
     * A container grid follows the rules of an inventory grid, and its categories are given and not empty; a refused
     * call changes nothing.
     */
    @Test
    void testContainerRefusals()
    {
        final ItemDefinitionBuilder builder = minimal();
        final List<String> nullCategory = Arrays.asList(POTION, null);
        final List<String> emptyCategory = List.of(POTION, "");
        final List<String> potions = List.of(POTION);

        assertThrows(IllegalArgumentException.class, () -> builder.container(0, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.container(1, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.container(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> builder.container(4097, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.container(65, 64));
        assertThrows(IllegalArgumentException.class, () -> builder.container(Integer.MAX_VALUE, 2));
        assertThrows(IllegalArgumentException.class, () -> builder.container(2, 2, null));
        assertThrows(IllegalArgumentException.class, () -> builder.container(2, 2, nullCategory));
        assertThrows(IllegalArgumentException.class, () -> builder.container(2, 2, emptyCategory));
        assertThrows(IllegalArgumentException.class, () -> builder.container(0, 2, potions));
        assertFalse(builder.build().isContainer());
    }

    /**
     * A definition both stackable and a container is refused when it is built.
     */
    @Test
    void testStackableContainer()
    {
        final ItemDefinitionBuilder stackable = minimal().maxStack(2).container(2, 2);
        final ItemDefinitionBuilder container = minimal().container(2, 2).maxStack(5);

        assertThrows(IllegalStateException.class, stackable::build);
        assertThrows(IllegalStateException.class, container::build);
        assertTrue(container.maxStack(1).build().isContainer());
    }

    /**
     * The name, the category, the quality and the icon are required.
     */
    @Test
    void testRequired()
    {
        final ItemDefinitionBuilder noName = new ItemDefinitionBuilder("a").category("c").quality("q").icon("i");
        final ItemDefinitionBuilder noCategory = new ItemDefinitionBuilder("a").name("n").quality("q").icon("i");
        final ItemDefinitionBuilder noQuality = new ItemDefinitionBuilder("a").name("n").category("c").icon("i");
        final ItemDefinitionBuilder noIcon = new ItemDefinitionBuilder("a").name("n").category("c").quality("q");

        assertThrows(IllegalStateException.class, noName::build);
        assertThrows(IllegalStateException.class, noCategory::build);
        assertThrows(IllegalStateException.class, noQuality::build);
        assertThrows(IllegalStateException.class, noIcon::build);
        assertEquals("a", noIcon.icon("i").build().getId());
    }

    /**
     * The texts that name something are given and not empty; a description line and a text value may be empty but
     * not {@code null}.
     */
    @Test
    void testTextRefusals()
    {
        final ItemDefinitionBuilder builder = minimal();

        assertThrows(IllegalArgumentException.class, () -> new ItemDefinitionBuilder(null));
        assertThrows(IllegalArgumentException.class, () -> new ItemDefinitionBuilder(""));
        assertThrows(IllegalArgumentException.class, () -> builder.name(null));
        assertThrows(IllegalArgumentException.class, () -> builder.name(""));
        assertThrows(IllegalArgumentException.class, () -> builder.category(null));
        assertThrows(IllegalArgumentException.class, () -> builder.category(""));
        assertThrows(IllegalArgumentException.class, () -> builder.quality(null));
        assertThrows(IllegalArgumentException.class, () -> builder.quality(""));
        assertThrows(IllegalArgumentException.class, () -> builder.icon(null));
        assertThrows(IllegalArgumentException.class, () -> builder.icon(""));
        assertThrows(IllegalArgumentException.class, () -> builder.icon(null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.attribute(null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> builder.attribute("", 1.0));
        assertThrows(IllegalArgumentException.class, () -> builder.attribute(null, "text"));
        assertThrows(IllegalArgumentException.class, () -> builder.attribute(MATERIAL, null));
        assertThrows(IllegalArgumentException.class, () -> builder.description(null));

        final ItemDefinition definition = builder.attribute(MATERIAL, "").description("").build();
        assertEquals("Stone", definition.getName());
        assertEquals("", definition.getText(MATERIAL));
        assertEquals(List.of(""), definition.getDescription());
    }

    /**
     * A size and a maximum stack below 1 are refused and change nothing.
     */
    @Test
    void testSizeRefusals()
    {
        final ItemDefinitionBuilder builder = minimal().size(3, 2).maxStack(4);

        assertThrows(IllegalArgumentException.class, () -> builder.size(0, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.size(1, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.size(-1, -1));
        assertThrows(IllegalArgumentException.class, () -> builder.maxStack(0));
        assertThrows(IllegalArgumentException.class, () -> builder.maxStack(-5));

        final ItemDefinition definition = builder.build();
        assertEquals(3, definition.getWidth());
        assertEquals(2, definition.getHeight());
        assertEquals(4, definition.getMaxStack());
    }

    /**
     * Attributes are numbers or texts, kept in the order of their first call; a later call replaces the value in
     * place.
     */
    @Test
    void testAttributes()
    {
        final ItemDefinition definition = minimal().attribute(ReferenceItems.LEVEL, 2.0)
                                                   .attribute(MATERIAL, "stone")
                                                   .attribute(ReferenceItems.ARMOR, 1.5)
                                                   .attribute(ReferenceItems.LEVEL, "high")
                                                   .attribute(MATERIAL, 3.25)
                                                   .build();

        assertEquals(List.of(ReferenceItems.LEVEL, MATERIAL, ReferenceItems.ARMOR), definition.getAttributeIds());
        assertTrue(definition.hasAttribute(ReferenceItems.LEVEL));
        assertFalse(definition.isNumber(ReferenceItems.LEVEL));
        assertEquals("high", definition.getText(ReferenceItems.LEVEL));
        assertTrue(definition.isNumber(MATERIAL));
        assertEquals(3.25, definition.getNumber(MATERIAL));
        assertEquals(1.5, definition.getNumber(ReferenceItems.ARMOR));
        final List<String> ids = definition.getAttributeIds();
        assertThrows(UnsupportedOperationException.class, () -> ids.add(ABSENT));
    }

    /**
     * Reading an attribute of the wrong kind, an absent one or a {@code null} id is refused.
     */
    @Test
    void testAttributeRefusals()
    {
        final ItemDefinition definition = minimal().attribute(ReferenceItems.LEVEL, 2.0)
                                                   .attribute(MATERIAL, "stone")
                                                   .build();

        assertFalse(definition.hasAttribute(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> definition.hasAttribute(null));
        assertThrows(IllegalArgumentException.class, () -> definition.isNumber(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> definition.isNumber(null));
        assertThrows(IllegalArgumentException.class, () -> definition.getNumber(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> definition.getNumber(MATERIAL));
        assertThrows(IllegalArgumentException.class, () -> definition.getText(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> definition.getText(ReferenceItems.LEVEL));
        assertThrows(IllegalArgumentException.class, () -> definition.getText(null));
    }

    /**
     * Description lines are appended in order and cannot be changed through the definition.
     */
    @Test
    void testDescription()
    {
        final ItemDefinition definition = minimal().description("A grey stone.").description("Heavy.").build();

        assertEquals(List.of("A grey stone.", "Heavy."), definition.getDescription());
        final List<String> lines = definition.getDescription();
        assertThrows(UnsupportedOperationException.class, () -> lines.add("More."));
    }

    /**
     * An icon may be a source rectangle of its image; setting the whole image again drops the rectangle.
     */
    @Test
    void testIcon()
    {
        final ItemDefinitionBuilder builder = minimal().icon("sheet.png", 32, 0, 16, 48);
        final ItemDefinition area = builder.build();

        assertEquals("sheet.png", area.getIcon());
        assertTrue(area.hasIconArea());
        assertEquals(32, area.getIconX());
        assertEquals(0, area.getIconY());
        assertEquals(16, area.getIconWidth());
        assertEquals(48, area.getIconHeight());

        final ItemDefinition whole = builder.icon("stone.png").build();
        assertEquals("stone.png", whole.getIcon());
        assertFalse(whole.hasIconArea());
    }

    /**
     * A rectangle with a negative corner or an empty size is refused and changes nothing.
     */
    @Test
    void testIconRefusals()
    {
        final ItemDefinitionBuilder builder = minimal();

        assertThrows(IllegalArgumentException.class, () -> builder.icon("a.png", -1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.icon("a.png", 0, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.icon("a.png", 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.icon("a.png", 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.icon("", 0, 0, 1, 1));

        final ItemDefinition definition = builder.build();
        assertEquals(ReferenceItems.ICON, definition.getIcon());
        assertFalse(definition.hasIconArea());
    }

    /**
     * A built definition does not change with its builder, which can go on for another definition.
     */
    @Test
    void testImmutable()
    {
        final ItemDefinitionBuilder builder = minimal().attribute(ReferenceItems.LEVEL, 1.0).description("First.");
        final ItemDefinition first = builder.build();
        builder.attribute(ReferenceItems.LEVEL, 2.0).attribute(MATERIAL, "rock").description("Second.").size(2, 2);
        final ItemDefinition second = builder.build();

        assertNotSame(first, second);
        assertEquals(1.0, first.getNumber(ReferenceItems.LEVEL));
        assertEquals(List.of(ReferenceItems.LEVEL), first.getAttributeIds());
        assertEquals(List.of("First."), first.getDescription());
        assertEquals(1, first.getWidth());
        assertEquals(2.0, second.getNumber(ReferenceItems.LEVEL));
        assertEquals(List.of("First.", "Second."), second.getDescription());
        assertEquals(2, second.getWidth());
    }
}
