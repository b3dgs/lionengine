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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;

/**
 * Runs {@link SchemaExample} (REQ-DOC-001, REQ-EDIT-002, REQ-DEF-002).
 */
final class SchemaExampleTest
{
    /** Resource key of the file. */
    private static final String SOURCE = "armory.json";

    /**
     * Loads a definition with the example registry.
     *
     * @param json The definition.
     * @return The weapons.
     */
    private static List<SchemaExample.Weapon> load(String json)
    {
        final Registry<SchemaExample.Weapon> registry = SchemaExample.createRegistry();
        return SchemaExample.load(registry, json.getBytes(StandardCharsets.UTF_8), SOURCE);
    }

    /**
     * Loads a definition with the example registry and expects a definition error.
     *
     * @param json The definition.
     * @return The error.
     */
    private static DefinitionException assertRefused(String json)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> load(json));
        assertEquals(SOURCE, error.getSource());
        return error;
    }

    /**
     * The example file creates its two weapons, the missing reach of the sword with its default.
     */
    @Test
    void testLoad()
    {
        assertEquals(List.of(new SchemaExample.Weapon("sword", 12, 1.0, "fire"),
                             new SchemaExample.Weapon("bow", 7, 30.0, "none")),
                     load(SchemaExample.ARMORY));
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> SchemaExample.main(new String[0]));
    }

    /**
     * The schema of each id is read back from the registry, as an editor lists its fields.
     */
    @Test
    void testDescribe()
    {
        assertEquals(List.of("example:sword damage INTEGER min 1 required",
                             "example:sword reach REAL METERS min 0.0 max 3.0 default 1.0",
                             "example:sword element CHOICE default none",
                             "example:bow damage INTEGER min 1 required",
                             "example:bow range REAL METERS min 0.0 required",
                             "example:staff damage INTEGER min 1 required",
                             "example:staff spells MAP default {}",
                             "example:staff radius REAL METERS min 0.0 required",
                             "example:staff width REAL METERS min 0.0 required",
                             "example:staff area one of circle radius line width"),
                     SchemaExample.describe(SchemaExample.createRegistry()));
        assertEquals(List.of(), SchemaExample.describe(new Registry<>()));
    }

    /**
     * The flags, the step and the values of a choice are read back from the schema.
     */
    @Test
    void testFlags()
    {
        final Schema sword = SchemaExample.createRegistry().getSchema(SchemaExample.SWORD);
        final Parameter<?> damage = sword.get(0);
        final Parameter<?> reach = sword.get(1);
        final Parameter<?> element = sword.get(2);

        assertTrue(damage.isBasic());
        assertFalse(damage.isPlayerEditable());
        assertEquals(Double.valueOf(0.25), reach.getStep());
        assertEquals("Reach of a swing.", reach.getDescription());
        assertEquals(List.of("none", "fire", "ice"), element.getChoices());
        assertTrue(element.isPlayerEditable());
        assertEquals("weapon.element", element.getLabelKey());
    }

    /**
     * A value out of its range fails with the file position, the id and the parameter.
     */
    @Test
    void testOutOfRange()
    {
        final DefinitionException error = assertRefused(SchemaExample.ARMORY.replace("\"damage\": 12",
                                                                                     "\"damage\": 12, \"reach\": 4"));

        assertEquals(SchemaExample.SWORD, error.getId());
        assertEquals("reach", error.getParameter());
        assertEquals("$.weapons[0].parameters.reach", error.getPath());
        assertEquals(5, error.getLine());
    }

    /**
     * A value that is not in the list fails, naming the parameter.
     */
    @Test
    void testUnknownChoice()
    {
        final DefinitionException error = assertRefused(SchemaExample.ARMORY.replace("\"fire\"", "\"water\""));

        assertEquals("element", error.getParameter());
        assertTrue(error.getMessage().contains("water"), error.getMessage());
    }

    /**
     * A required member that is missing fails, naming the parameter; a typo is never ignored.
     */
    @Test
    void testMissingRequired()
    {
        final DefinitionException error = assertRefused(SchemaExample.ARMORY.replace("\"range\"", "\"rang\""));

        assertEquals(SchemaExample.BOW, error.getId());
        assertEquals("range", error.getParameter());
    }

    /**
     * A staff reads the alternative of its area that is present and its spells, a map keyed by one of a list
     * (ADR-0338).
     */
    @Test
    void testStaff()
    {
        final String circle = staff("\"radius\": 2.5, \"spells\": {\"ice\": 3, \"fire\": 5}");
        final String line = staff("\"width\": 1.5");

        assertEquals(List.of(new SchemaExample.Weapon("staff", 4, 2.5, "ice")), load(circle));
        assertEquals(List.of(new SchemaExample.Weapon("staff", 4, 1.5, "none")), load(line));
    }

    /**
     * A staff with both areas, without area, or with an unknown spell fails, naming the first member of the second
     * area, the group or the key.
     */
    @Test
    void testStaffRefused()
    {
        final DefinitionException both = assertRefused(staff("\"radius\": 1, \"width\": 2"));

        assertEquals("width", both.getParameter());
        assertEquals(SchemaExample.STAFF, both.getId());
        assertTrue(both.getMessage().contains("radius, width"), both.getMessage());
        assertEquals("$.weapons[0].parameters.width", both.getPath());
        assertEquals("area", assertRefused(staff("\"spells\": {}")).getParameter());
        final DefinitionException spell = assertRefused(staff("\"radius\": 1, \"spells\": {\"water\": 1}"));
        assertEquals("water", spell.getParameter());
        assertEquals("$.weapons[0].parameters.spells.water", spell.getPath());
    }

    /**
     * Returns an armory of one staff.
     *
     * @param members The members of the staff after its damage.
     * @return The definition.
     */
    private static String staff(String members)
    {
        return "{\"format\": \"example.armory\", \"version\": 1, \"weapons\": [{\"type\": \"example:staff\", "
               + "\"parameters\": {\"damage\": 4, "
               + members
               + "}}]}";
    }

    /**
     * A file of another kind is rejected.
     */
    @Test
    void testWrongFormat()
    {
        assertRefused(SchemaExample.ARMORY.replace(SchemaExample.FORMAT, "example.bestiary"));
    }
}
