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
package com.b3dgs.lionengine.input;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Test what a settings menu does with {@link Bindings}: change a table from an existing one, find the actions of a
 * code, write the table to a file and read it back, over the defaults when the game has more actions since (REQ-IN-001,
 * REQ-IN-006, ADR-0465).
 */
final class BindingsEditTest
{
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Digital action, of an id after the others. */
    private static final Action FIRE = Action.digital(5, "fire");
    /** Analog action. */
    private static final Action MOVE = Action.analog(2, "move");
    /** Digital action bound to nothing. */
    private static final Action PAUSE = Action.digital(3, "pause");
    /** Dead zone other than the default one. */
    private static final double DEAD_ZONE = 0.2;
    /** Default bindings of the tests. */
    private static final Bindings DEFAULTS = new BindingsBuilder().bind(FIRE, PointerButton.LEFT, Key.SPACE)
                                                                  .bind(JUMP, Key.SPACE, GamepadButton.A)
                                                                  .bindNegative(MOVE, Key.LEFT, GamepadAxis.RIGHT_Y)
                                                                  .bind(MOVE, Key.RIGHT)
                                                                  .bindAxis(MOVE, GamepadAxis.LEFT_X, 1, DEAD_ZONE)
                                                                  .bindAxis(MOVE, GamepadAxis.LEFT_Y, -1, 0.0)
                                                                  .declare(PAUSE)
                                                                  .build();

    /**
     * Checks that two tables declare the same actions in the same order with the same bindings.
     *
     * @param expected The expected table.
     * @param actual The actual table.
     */
    private static void assertSameBindings(Bindings expected, Bindings actual)
    {
        assertEquals(expected.getActions(), actual.getActions());
        for (final Action action : expected.getActions())
        {
            assertSameBindings(expected, actual, action);
        }
    }

    /**
     * Checks that two tables bind an action to the same codes, signs, dead zones and thresholds.
     *
     * @param expected The expected table.
     * @param actual The actual table.
     * @param action The action.
     */
    private static void assertSameBindings(Bindings expected, Bindings actual, Action action)
    {
        assertArrayEquals(expected.getCodes(action), actual.getCodes(action), action.name());
        assertArrayEquals(expected.signsOf(action.id()), actual.signsOf(action.id()), action.name());
        assertArrayEquals(expected.limitsOf(action.id()), actual.limitsOf(action.id()), action.name());
    }

    /**
     * Writes a table as a document and parses it.
     *
     * @param bindings The table.
     * @return The root of the document.
     */
    private static JsonValue write(Bindings bindings)
    {
        final JsonWriter writer = new JsonWriter();
        bindings.write(writer);
        return new JsonReader().read(writer.toBytes(), "saved.json");
    }

    /**
     * Parses a bindings file.
     *
     * @param actions The members of the actions.
     * @return The root.
     */
    private static JsonValue parse(String actions)
    {
        final String text = "{\"format\": \"lionengine.bindings\", \"version\": 1, \"actions\": {" + actions + "}}";
        return new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), "old.json");
    }

    /**
     * A builder that starts from a table gives an equal one, then changes one action and leaves the source as it was.
     */
    @Test
    void testBuilderFromBindings()
    {
        assertSameBindings(DEFAULTS, new BindingsBuilder(DEFAULTS).build());

        final Bindings changed = new BindingsBuilder(DEFAULTS).clear(JUMP).bind(JUMP, Key.W).build();
        assertArrayEquals(new int[]
        {
            Key.W
        }, changed.getCodes(JUMP));
        assertSameBindings(DEFAULTS, changed, MOVE);
        assertSameBindings(DEFAULTS, changed, FIRE);
        assertEquals(2, DEFAULTS.getCodes(JUMP).length);
        assertThrows(IllegalArgumentException.class, () -> new BindingsBuilder(null));
    }

    /**
     * Unbinding removes one code with its sign and dead zone, and nothing when the code is not bound; clearing removes
     * them all; the action stays declared, and an undeclared one is refused.
     */
    @Test
    void testUnbindAndClear()
    {
        final BindingsBuilder builder = new BindingsBuilder(DEFAULTS).unbind(MOVE, Key.RIGHT)
                                                                     .unbind(MOVE, Key.SPACE)
                                                                     .clear(JUMP)
                                                                     .clear(PAUSE);
        final Bindings bindings = builder.build();

        assertArrayEquals(new int[]
        {
            Key.LEFT, GamepadAxis.RIGHT_Y, GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y
        }, bindings.getCodes(MOVE));
        assertArrayEquals(new int[]
        {
            -1, -1, 1, -1
        }, bindings.signsOf(MOVE.id()));
        assertArrayEquals(new double[]
        {
            Bindings.DEFAULT_DEAD_ZONE, Bindings.DEFAULT_DEAD_ZONE, DEAD_ZONE, 0.0
        }, bindings.limitsOf(MOVE.id()));
        assertTrue(bindings.contains(JUMP));
        assertEquals(0, bindings.getCodes(JUMP).length);

        final Action other = Action.digital(0, "other");
        assertThrows(IllegalArgumentException.class, () -> builder.unbind(other, Key.A));
        assertThrows(IllegalArgumentException.class, () -> builder.unbind(JUMP, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.clear(other));
        assertThrows(IllegalArgumentException.class, () -> builder.clear(null));
    }

    /**
     * The actions of a code tell a conflict, in the order of their ids; an unknown code is refused.
     */
    @Test
    void testActionsOfCode()
    {
        assertEquals(List.of(JUMP, FIRE), DEFAULTS.getActions(Key.SPACE));
        assertEquals(List.of(MOVE), DEFAULTS.getActions(GamepadAxis.LEFT_Y));
        assertEquals(List.of(), DEFAULTS.getActions(Key.BACK));
        assertThrows(IllegalArgumentException.class, () -> DEFAULTS.getActions(InputState.NO_CODE));
    }

    /**
     * The sign of a code tells the half of an axis or the side of a button, and nothing of a code bound elsewhere; an
     * unknown code and an undeclared action are refused.
     */
    @Test
    void testSign()
    {
        final Bindings bindings = new BindingsBuilder(DEFAULTS).bindNegative(JUMP, GamepadAxis.LEFT_Y).build();

        assertEquals(-1, bindings.getSign(JUMP, GamepadAxis.LEFT_Y));
        assertEquals(-1, bindings.getSign(MOVE, Key.LEFT));
        assertEquals(1, bindings.getSign(MOVE, Key.RIGHT));
        assertEquals(0, bindings.getSign(JUMP, Key.LEFT));
        assertThrows(IllegalArgumentException.class, () -> bindings.getSign(JUMP, InputState.NO_CODE));
        assertThrows(IllegalArgumentException.class, () -> bindings.getSign(null, Key.LEFT));
    }

    /**
     * A table written is read back equal, with its signs and its dead zones, an unbound action included.
     */
    @Test
    void testWriteAndRead()
    {
        final JsonValue root = write(DEFAULTS);

        assertSameBindings(DEFAULTS, Bindings.read(root, DEFAULTS.getActions()));
        assertSameBindings(DEFAULTS, Bindings.read(root, new BindingsBuilder(DEFAULTS).clear(MOVE).build()));
        assertEquals("-KEY_LEFT", root.asObject().get("actions").asObject().get("move").asArray().get(0).asString());
        assertThrows(IllegalArgumentException.class, () -> DEFAULTS.write(null));
    }

    /**
     * The axes of a digital action are written with their half and, when it is not the default one, their threshold,
     * and read back equal; a builder that starts from the table keeps them.
     */
    @Test
    void testWriteThreshold()
    {
        final Bindings bindings = new BindingsBuilder().bind(JUMP, Key.SPACE, GamepadAxis.RIGHT_TRIGGER)
                                                       .bindNegative(JUMP, GamepadAxis.LEFT_Y)
                                                       .bindThreshold(JUMP, GamepadAxis.RIGHT_X, -1, 0.75)
                                                       .build();
        final JsonValue root = write(bindings);

        assertSameBindings(bindings, Bindings.read(root, bindings.getActions()));
        assertSameBindings(bindings, new BindingsBuilder(bindings).build());
        final JsonArray codes = root.asObject().get("actions").asObject().get("jump").asArray();
        assertEquals("GAMEPAD_AXIS_RIGHT_TRIGGER", codes.get(1).asString());
        assertEquals("-GAMEPAD_AXIS_LEFT_Y", codes.get(2).asString());
        assertEquals(0.75, codes.get(3).asObject().get("threshold").asDouble());
    }

    /**
     * A table is written as the value of a member of a larger document too, and read back from it.
     */
    @Test
    void testWriteInDocument()
    {
        final JsonWriter writer = new JsonWriter().beginObject().name("volume").value(1L).name("keys");
        DEFAULTS.write(writer);
        writer.endObject();
        final JsonValue root = new JsonReader().read(writer.toBytes(), "options.json");

        assertSameBindings(DEFAULTS, Bindings.read(root.asObject().get("keys"), DEFAULTS));
    }

    /**
     * Over the defaults, an action missing from the file takes its default bindings and an empty array leaves it
     * unbound; an unknown action and a missing argument are refused, and so is a missing action without defaults.
     */
    @Test
    void testReadOverDefaults()
    {
        final JsonValue root = parse("\"jump\": [\"KEY_J\"], \"fire\": []");
        final Bindings bindings = Bindings.read(root, DEFAULTS);

        assertEquals(DEFAULTS.getActions(), bindings.getActions());
        assertArrayEquals(new int[]
        {
            Key.J
        }, bindings.getCodes(JUMP));
        assertEquals(0, bindings.getCodes(FIRE).length);
        assertSameBindings(DEFAULTS, bindings, MOVE);

        final JsonValue unknown = parse("\"dance\": [\"KEY_J\"]");
        assertThrows(DefinitionException.class, () -> Bindings.read(unknown, DEFAULTS));
        assertThrows(IllegalArgumentException.class, () -> Bindings.read(null, DEFAULTS));
        assertThrows(IllegalArgumentException.class, () -> Bindings.read(root, (Bindings) null));
        final List<Action> actions = DEFAULTS.getActions();
        assertThrows(DefinitionException.class, () -> Bindings.read(root, actions));
    }
}
