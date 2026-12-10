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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Alternatives}: the alternative present, the members read, the declaration and each refusal with its
 * file, line, column, path and group (REQ-EDIT-002, REQ-DEF-002, ADR-0338).
 */
final class AlternativesTest
{
    /** Source of the test documents. */
    private static final String SOURCE = "shape.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Group name. */
    private static final String SHAPE = "shape";
    /** Name of the first alternative. */
    private static final String CIRCLE = "circle";
    /** Name of the second alternative. */
    private static final String BOX = "box";

    /**
     * Creates the configuration of an object.
     *
     * @param json The object.
     * @return The configuration.
     */
    private static Configuration parameters(String json)
    {
        return new Configuration(new JsonReader().read(json, SOURCE).asObject());
    }

    /** The schema. */
    private final Schema schema = new Schema();
    /** The radius of a circle. */
    private final Parameter<Double> radius = schema.real("radius").description(DESCRIPTION).required();
    /** The width of a box. */
    private final Parameter<Double> width = schema.real("width").description(DESCRIPTION).required();
    /** The height of a box. */
    private final Parameter<Double> height = schema.real("height").description(DESCRIPTION).defaultValue(1.0);
    /** A member outside any alternative. */
    private final Parameter<String> name = schema.text("name").description(DESCRIPTION).defaultValue(null);

    /**
     * Creates the test.
     */
    AlternativesTest()
    {
        super();
    }

    /**
     * Declares the shape group.
     *
     * @param required {@code true} for a required group.
     * @return The group.
     */
    private Alternatives shape(boolean required)
    {
        final Alternatives group = schema.alternatives(SHAPE)
                                         .description(DESCRIPTION)
                                         .alternative(CIRCLE, radius)
                                         .alternative(BOX, width, height);
        final Alternatives declared;
        if (required)
        {
            declared = group.required();
        }
        else
        {
            declared = group.optional();
        }
        return declared;
    }

    /**
     * Reads a group and expects a refusal.
     *
     * @param group The group.
     * @param json The object.
     * @return The error.
     */
    private static DefinitionException refused(Alternatives group, String json)
    {
        final Configuration configuration = parameters(json);
        return assertThrows(DefinitionException.class, () -> group.read(configuration));
    }

    /**
     * The index of the alternative present is given, any of its members making it present; the members are then read
     * through their parameters, and the group marks nothing as read.
     */
    @Test
    void testRead()
    {
        final Alternatives shape = shape(true);
        final Configuration circle = parameters("{\"radius\": 2, \"name\": \"ball\"}");
        final Configuration box = parameters("{\"height\": 3, \"width\": 4}");

        assertEquals(0, shape.read(circle));
        assertEquals(1, shape.read(box));
        assertEquals(1, shape.read(parameters("{\"height\": 3}")));
        assertThrows(DefinitionException.class, circle::checkAllRead);
        assertEquals(2.0, radius.readDouble(circle));
        name.read(circle);
        circle.checkAllRead();
        assertEquals(4.0, width.readDouble(box));
        assertEquals(3.0, height.readDouble(box));
        box.checkAllRead();
    }

    /**
     * Members of two alternatives are refused at the first member of the second one, naming it as the parameter and listing
     * the members found.
     */
    @Test
    void testConflictRefused()
    {
        final DefinitionException error = refused(shape(true), "{\"height\": 1, \"radius\": 2, \"name\": \"x\"}");

        assertEquals("Members of more than one alternative of shape: radius, height (shape.json:1:12, $.height, height)",
                     error.getMessage());
        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(12, error.getColumn());
        assertEquals("$.height", error.getPath());
        assertEquals("height", error.getParameter());
    }

    /**
     * No alternative is refused at the object when the group is required, naming the alternatives; an optional group
     * then gives {@code -1}.
     */
    @Test
    void testMissing()
    {
        final DefinitionException error = refused(shape(true), "{\"name\": \"x\"}");

        assertEquals("Missing one of the alternatives of shape: circle (radius), box (width, height) "
                     + "(shape.json:1:1, $, shape)",
                     error.getMessage());
        assertEquals(1, error.getColumn());
        assertEquals("$", error.getPath());
    }

    /**
     * An optional group gives {@code -1} when no alternative is present, and still refuses two.
     */
    @Test
    void testOptional()
    {
        final Alternatives shape = shape(false);

        assertEquals(-1, shape.read(parameters("{}")));
        assertEquals(0, shape.read(parameters("{\"radius\": 1}")));
        assertFalse(shape.isRequired());
        assertEquals("$.width", refused(shape, "{\"radius\": 1, \"width\": 2}").getPath());
    }

    /**
     * A required member of the present alternative is required: a box without width is refused when the width is read.
     */
    @Test
    void testPartialAlternative()
    {
        final Configuration configuration = parameters("{\"height\": 2}");
        assertEquals(1, shape(true).read(configuration));

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> width.readDouble(configuration));

        assertEquals("Missing value (shape.json:1:1, $, width)", error.getMessage());
    }

    /**
     * The group in a nested object is located in it.
     */
    @Test
    void testNested()
    {
        final Alternatives shape = shape(true);
        final Parameter<Configuration> body = new Schema().object("body", schema).description(DESCRIPTION).required();
        final Configuration configuration = body.read(parameters("{\"body\": {\"radius\": 1, \"width\": 2}}"));

        final DefinitionException error = assertThrows(DefinitionException.class, () -> shape.read(configuration));

        assertEquals("$.body.width", error.getPath());
        assertEquals("width", error.getParameter());
    }

    /**
     * The declaration is described: name, description, alternatives and their members, in the schema.
     */
    @Test
    void testDescription()
    {
        final Alternatives shape = shape(true);

        assertEquals(SHAPE, shape.getName());
        assertEquals(DESCRIPTION, shape.getDescription());
        assertTrue(shape.isRequired());
        assertEquals(2, shape.getCount());
        assertEquals(CIRCLE, shape.getAlternative(0));
        assertEquals(BOX, shape.getAlternative(1));
        assertEquals(List.of(radius), shape.getMembers(0));
        assertEquals(List.of(width, height), shape.getMembers(1));
        assertEquals(1, schema.getAlternativesCount());
        assertSame(shape, schema.getAlternatives(0));
        assertEquals(4, schema.getCount());
        final List<Parameter<?>> members = shape.getMembers(0);
        assertThrows(UnsupportedOperationException.class, members::clear);
    }

    /**
     * An invalid alternative is refused at the declaration: a name or member missing or repeated, a member of another
     * schema or of another alternative.
     */
    @Test
    void testAlternativeRefused()
    {
        final Alternatives group = schema.alternatives(SHAPE).alternative(CIRCLE, radius);
        final Parameter<Double> other = new Schema().real("other").description(DESCRIPTION).required();

        assertThrows(IllegalArgumentException.class, () -> group.alternative(CIRCLE, width));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(null, width));
        assertThrows(IllegalArgumentException.class, () -> group.alternative("", width));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(BOX));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(BOX, (Parameter<?>[]) null));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(BOX, radius));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(BOX, other));
        assertThrows(IllegalArgumentException.class, () -> group.alternative(BOX, width, null));
        assertThrows(IllegalArgumentException.class, () -> group.description(" "));
        assertThrows(IllegalArgumentException.class, () -> schema.alternatives(""));
        assertThrows(IllegalArgumentException.class, () -> schema.alternatives(null));
        assertEquals(1, group.getCount());
    }

    /**
     * An incomplete, ended, repeated or late group is refused, and a group is read only once declared.
     */
    @Test
    void testDeclarationRefused()
    {
        final Alternatives single = schema.alternatives("single").description(DESCRIPTION).alternative(CIRCLE, radius);
        final Alternatives undescribed = schema.alternatives("undescribed")
                                               .alternative(CIRCLE, radius)
                                               .alternative(BOX, width);
        final Configuration configuration = parameters("{}");

        assertThrows(IllegalStateException.class, single::required);
        assertThrows(IllegalStateException.class, undescribed::optional);
        assertThrows(IllegalStateException.class, () -> single.read(configuration));
        assertThrows(IllegalArgumentException.class, () -> single.read(null));
        final Alternatives shape = shape(true);
        assertThrows(IllegalStateException.class, () -> shape.alternative("other", name));
        assertThrows(IllegalStateException.class, () -> shape.description(DESCRIPTION));
        assertThrows(IllegalStateException.class, shape::optional);
        final Schema other = new Schema();
        final Parameter<Integer> a = other.integer("a").description(DESCRIPTION).required();
        final Parameter<Integer> b = other.integer("b").description(DESCRIPTION).required();
        final Parameter<Integer> c = other.integer("c").description(DESCRIPTION).required();
        final Parameter<Integer> d = other.integer("d").description(DESCRIPTION).required();
        other.alternatives(SHAPE).description(DESCRIPTION).alternative(CIRCLE, a).alternative(BOX, b).required();
        final Alternatives same = other.alternatives(SHAPE)
                                       .description(DESCRIPTION)
                                       .alternative(CIRCLE, c)
                                       .alternative(BOX, d);
        assertThrows(IllegalArgumentException.class, same::required);
        other.close();
        final Alternatives late = other.alternatives("late")
                                       .description(DESCRIPTION)
                                       .alternative(CIRCLE, c)
                                       .alternative(BOX, d);
        assertThrows(IllegalStateException.class, late::required);
        assertEquals(1, other.getAlternativesCount());
    }
}
