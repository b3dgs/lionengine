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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link ItemDescriber}, its default implementation and {@link DescriptionLine}: the lines and colors of the
 * reference items, an overridden value, the number formats whatever the locale, a game describer, and the refusals
 * (REQ-INV-009, ADR-0170 decision 13, ADR-0174).
 */
final class ItemDescriberTest
{
    /** Blue of the quality {@code magic}. */
    private static final int BLUE = 0xFF6969FF;
    /** White of the quality {@code common} and of the attribute {@code level}. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Color of the attribute {@code damage}. */
    private static final int ORANGE = 0xFFFF8040;
    /** Color of the attribute {@code armor}. */
    private static final int LIGHT_BLUE = 0xFF80C0FF;
    /** Color of the description lines. */
    private static final int GRAY = 0xFFA0A0A0;

    /**
     * Loads the reference catalog.
     *
     * @return The catalog.
     */
    private static ItemCatalog catalog()
    {
        return new ItemCatalogLoader(ItemCatalogTest.reference()).load(ItemCatalogTest.KEY);
    }

    /**
     * Creates the test.
     */
    ItemDescriberTest()
    {
        super();
    }

    /**
     * The short sword with its level overridden to 5: its name in the blue of {@code magic}, the level of the item
     * then the damage of the definition in their colors, in the order of the catalog declarations, then its
     * description line in gray.
     */
    @Test
    void testShortSwordOverriddenLevel()
    {
        final ItemCatalog catalog = catalog();
        final Item sword = new Item(catalog.getDefinition("short_sword"));
        sword.setAttribute(ReferenceItems.LEVEL, 5.0);

        final List<DescriptionLine> lines = ItemDescriber.createDefault(catalog).describe(sword);

        assertEquals(List.of(new DescriptionLine("Short sword", BLUE),
                             new DescriptionLine("Level: 5", WHITE),
                             new DescriptionLine("Damage: 7", ORANGE),
                             new DescriptionLine("A light blade, quick in the hand.", GRAY)),
                     lines);
        final DescriptionLine first = lines.get(0);
        assertThrows(UnsupportedOperationException.class, () -> lines.add(first));
    }

    /**
     * The attributes follow the order of the catalog declarations, not of the definition: the leather armor gives
     * its level before its armor, and an unidentified level is a text.
     */
    @Test
    void testDeclarationOrderAndText()
    {
        final ItemCatalog catalog = catalog();
        final Item armor = new Item(catalog.getDefinition("leather_armor"));
        armor.setAttribute(ReferenceItems.LEVEL, "?");

        assertEquals(List.of(new DescriptionLine("Leather armor", 0xFFFFFF64),
                             new DescriptionLine("Level: ?", WHITE),
                             new DescriptionLine("Armor: 12", LIGHT_BLUE),
                             new DescriptionLine("Hardened leather that guards without slowing.", GRAY)),
                     ItemDescriber.createDefault(catalog).describe(armor));
    }

    /**
     * An item without attributes gives its name and its description; a definition without description gives its name
     * only.
     */
    @Test
    void testWithoutAttributes()
    {
        final ItemCatalog catalog = catalog();
        final ItemDescriber describer = ItemDescriber.createDefault(catalog);

        assertEquals(List.of(new DescriptionLine("Arrow", WHITE),
                             new DescriptionLine("Shot by a bow, picked up after the fight.", GRAY)),
                     describer.describe(new Item(catalog.getDefinition("arrow"), 40)));

        final ItemCatalog bare = new ItemCatalog(catalog.getQualities(),
                                                 catalog.getAttributes(),
                                                 GRAY,
                                                 List.of(ReferenceItems.SCROLL));
        assertEquals(List.of(new DescriptionLine("Scroll", WHITE)),
                     ItemDescriber.createDefault(bare).describe(new Item(ReferenceItems.SCROLL)));
    }

    /**
     * The texts of a game replace those of the catalog, asked at each description, in the order and the colors of the
     * default layout; the texts it does not give stay those of the catalog (KIT-11, ADR-0467).
     */
    @Test
    void testTexts()
    {
        final ItemCatalog catalog = catalog();
        final String[] name =
        {
            "Epee courte"
        };
        final ItemDescriber describer = ItemDescriber.createDefault(catalog, new ItemTexts()
        {
            @Override
            public String getName(ItemDefinition definition)
            {
                return name[0];
            }

            @Override
            public String getLabel(ItemAttribute attribute)
            {
                return "<" + attribute.id() + ">";
            }

            @Override
            public String getLine(String label, String value)
            {
                return label + " = " + value;
            }
        });
        final Item sword = new Item(catalog.getDefinition("short_sword"));
        sword.setAttribute(ReferenceItems.LEVEL, 5.0);

        assertEquals(List.of(new DescriptionLine("Epee courte", BLUE),
                             new DescriptionLine("<level> = 5", WHITE),
                             new DescriptionLine("<damage> = 7", ORANGE),
                             new DescriptionLine("A light blade, quick in the hand.", GRAY)),
                     describer.describe(sword));
        name[0] = "Kurzschwert";
        assertEquals("Kurzschwert", describer.describe(sword).get(0).text());
        assertThrows(IllegalArgumentException.class, () -> ItemDescriber.createDefault(catalog, null));
    }

    /**
     * A whole number has no decimals, another at most two, rounded half up, with a period.
     *
     * @param value The number.
     * @param text The expected text.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4.0, 4", "-3.0, -3", "0.0, 0", "-0.0, 0", "7.5, 7.5", "1.333, 1.33", "2.675, 2.68", "1.005, 1.01",
        "2.999, 3", "-1.25, -1.25", "-0.004, 0", "12345678.9, 12345678.9", "1.0E20, 100000000000000000000",
        "NaN, NaN", "Infinity, Infinity", "-Infinity, -Infinity"
    })
    void testFormat(double value, String text)
    {
        assertEquals(text, CatalogDescriber.format(value));
    }

    /**
     * The numbers of a line are written with a period whatever the default locale.
     */
    @Test
    void testFormatWhateverLocale()
    {
        final Locale locale = Locale.getDefault();
        final ItemCatalog catalog = catalog();
        final Item sword = new Item(catalog.getDefinition("short_sword"));
        sword.setAttribute(ReferenceItems.DAMAGE, 7.25);
        try
        {
            Locale.setDefault(Locale.FRANCE);
            final List<DescriptionLine> french = ItemDescriber.createDefault(catalog).describe(sword);
            Locale.setDefault(Locale.GERMANY);
            final List<DescriptionLine> german = ItemDescriber.createDefault(catalog).describe(sword);

            assertEquals("Damage: 7.25", french.get(2).text());
            assertEquals(french, german);
        }
        finally
        {
            Locale.setDefault(locale);
        }
    }

    /**
     * A game gives its own describer.
     */
    @Test
    void testGameDescriber()
    {
        final ItemDescriber describer = item -> List.of(new DescriptionLine(item.getDefinition().getName()
                                                                            + " x"
                                                                            + item.getCount(),
                                                                            GRAY));

        assertEquals(List.of(new DescriptionLine("Arrow x12", GRAY)),
                     describer.describe(new Item(ReferenceItems.ARROW, 12)));
    }

    /**
     * The default describer refuses a {@code null} catalog or item, and an item whose quality or attribute its catalog
     * does not declare; a line refuses a {@code null} text.
     */
    @Test
    void testRefused()
    {
        final ItemCatalog catalog = catalog();
        final ItemDescriber describer = ItemDescriber.createDefault(catalog);
        final ItemCatalog commonOnly = new ItemCatalog(List.of(catalog.getQuality(ReferenceItems.COMMON)),
                                                       List.of(),
                                                       GRAY,
                                                       List.of());
        final ItemDescriber partial = ItemDescriber.createDefault(commonOnly);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);

        assertThrows(IllegalArgumentException.class, () -> ItemDescriber.createDefault(null));
        assertThrows(IllegalArgumentException.class, () -> describer.describe(null));
        assertThrows(IllegalArgumentException.class, () -> partial.describe(sword));
        assertThrows(IllegalArgumentException.class, () -> partial.describe(shield));
        assertThrows(IllegalArgumentException.class, () -> new DescriptionLine(null, GRAY));
        assertEquals("", new DescriptionLine("", GRAY).text());
    }
}
