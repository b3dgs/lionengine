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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of the minimum and maximum length of a text, a resource key and a registry id (ADR-0340): each read, each
 * declaration refused, and each refusal with its file, line, column, path and parameter, in a member, an element of a
 * list and the value of an entry of a map (REQ-EDIT-002, REQ-DEF-002).
 */
final class ParameterLengthTest
{
    /** Source of the test documents. */
    private static final String SOURCE = "parameters.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Name of the text parameters. */
    private static final String NAME = "name";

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

    /**
     * Reads a parameter and expects a refusal located at a value of the first line.
     *
     * @param parameter The parameter.
     * @param json The object.
     * @param value The text of the faulty value, from its first character, unique in the document.
     * @param path The expected JSON path.
     * @param name The expected parameter.
     * @return The error description, without its location.
     */
    private static String refused(Parameter<?> parameter, String json, String value, String path, String name)
    {
        final Configuration configuration = parameters(json);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> parameter.read(configuration));
        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(json.indexOf(value) + 1, error.getColumn(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(name, error.getParameter(), error.getMessage());
        return error.getMessage().substring(0, error.getMessage().indexOf(" ("));
    }

    /**
     * Creates the test.
     */
    ParameterLengthTest()
    {
        super();
    }

    /**
     * A text within its bounds is read; one shorter or longer is refused at the value, naming the parameter and giving
     * the bound and the length in characters; the bounds are given by the getters.
     */
    @Test
    void testTextLength()
    {
        final Parameter<String> name = new Schema().text(NAME)
                                                   .minLength(1)
                                                   .maxLength(3)
                                                   .description(DESCRIPTION)
                                                   .required();

        assertEquals(1, name.getMinLength());
        assertEquals(3, name.getMaxLength());
        assertEquals("a", name.read(parameters("{\"name\": \"a\"}")));
        assertEquals("abc", name.read(parameters("{\"name\": \"abc\"}")));
        assertEquals(ValueChecks.ERROR_MIN_LENGTH + "1: 0", refused(name, "{\"name\": \"\"}", "\"\"", "$.name", NAME));
        assertEquals(ValueChecks.ERROR_MAX_LENGTH + "3: 4",
                     refused(name, "{\"name\": \"abcd\"}", "\"abcd\"", "$.name", NAME));
    }

    /**
     * The length counts characters, not the UTF-16 units of a character outside the basic plane.
     */
    @Test
    void testCodePoints()
    {
        final Parameter<String> name = new Schema().text(NAME).maxLength(1).description(DESCRIPTION).required();
        final String clef = new String(Character.toChars(0x1D11E));

        assertEquals(clef, name.read(parameters("{\"name\": \"" + clef + "\"}")));
    }

    /**
     * A parameter without length bounds accepts the empty text; an optional one keeps its default and gives
     * {@code null} when missing without default.
     */
    @Test
    void testNoBound()
    {
        final Schema schema = new Schema();
        final Parameter<String> free = schema.text("free").description(DESCRIPTION).required();
        final Parameter<String> image = schema.resourceKey("image").minLength(1).description(DESCRIPTION).optional();

        assertEquals(0, free.getMinLength());
        assertEquals(Integer.MAX_VALUE, free.getMaxLength());
        assertEquals("", free.read(parameters("{\"free\": \"\"}")));
        assertNull(image.read(parameters("{}")));
        assertEquals(ValueChecks.ERROR_MIN_LENGTH + "1: 0",
                     refused(image, "{\"image\": \"\"}", "\"\"", "$.image", "image"));
    }

    /**
     * A registry id has its length bounds besides its form.
     */
    @Test
    void testRegistryId()
    {
        final Parameter<String> id = new Schema().registryId("id").maxLength(8).description(DESCRIPTION).required();

        assertEquals("game:orc", id.read(parameters("{\"id\": \"game:orc\"}")));
        assertEquals(ValueChecks.ERROR_MAX_LENGTH + "8: 9",
                     refused(id, "{\"id\": \"game:orcs\"}", "\"game:orcs\"", "$.id", "id"));
    }

    /**
     * The bounds given before a list or a map apply to each element and each entry value, refused at the element or
     * the value, naming the list or the key.
     */
    @Test
    void testListAndMap()
    {
        final Schema schema = new Schema();
        final Parameter<List<String>> tags = schema.text("tags")
                                                   .minLength(1)
                                                   .list()
                                                   .description(DESCRIPTION)
                                                   .required();
        final Parameter<Map<String, String>> labels = schema.text("labels")
                                                            .minLength(2)
                                                            .map(Parameter.Type.TEXT)
                                                            .description(DESCRIPTION)
                                                            .required();

        assertEquals(1, tags.getElement().getMinLength());
        assertEquals(0, tags.getMinLength());
        assertEquals(List.of("a", "b"), tags.read(parameters("{\"tags\": [\"a\", \"b\"]}")));
        final String element = refused(tags, "{\"tags\": [\"a\", \"\"]}", "\"\"]", "$.tags[1]", "tags");
        assertTrue(element.startsWith(ValueChecks.ERROR_MIN_LENGTH), element);
        assertEquals(Map.of("x", "ab"), labels.read(parameters("{\"labels\": {\"x\": \"ab\"}}")));
        final String entry = refused(labels, "{\"labels\": {\"x\": \"a\"}}", "\"a\"", "$.labels.x", "x");
        assertTrue(entry.startsWith(ValueChecks.ERROR_MIN_LENGTH), entry);
    }

    /**
     * A length is declared on a text, a resource key or a registry id only, with bounds in order.
     */
    @Test
    void testDeclarationRefused()
    {
        final Schema schema = new Schema();
        final ParameterBuilder<String> text = schema.text(NAME);

        assertThrows(IllegalArgumentException.class, () -> text.minLength(-1));
        assertThrows(IllegalArgumentException.class, () -> text.maxLength(0));
        text.minLength(2);
        assertThrows(IllegalArgumentException.class, () -> text.maxLength(1));
        text.maxLength(2);
        assertThrows(IllegalArgumentException.class, () -> text.minLength(3));
        final ParameterBuilder<String> choice = schema.choice("role", "a");
        assertThrows(IllegalStateException.class, () -> choice.minLength(1));
        final ParameterBuilder<Integer> count = schema.integer("count");
        assertThrows(IllegalStateException.class, () -> count.maxLength(1));
        final ParameterBuilder<List<String>> list = schema.text("tags").list();
        assertThrows(IllegalStateException.class, () -> list.minLength(1));
        final Parameter<String> done = text.description(DESCRIPTION).required();
        assertEquals(2, done.getMaxLength());
        assertThrows(IllegalStateException.class, () -> text.minLength(1));
    }
}
