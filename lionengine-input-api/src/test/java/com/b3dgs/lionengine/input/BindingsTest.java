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

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ParameterBuilder;

/**
 * Test the bindings definition file, {@link Bindings#read(JsonValue, List)} (REQ-IN-001, ADR-0032, ADR-0096).
 */
final class BindingsTest
{
    /** Source name of the file. */
    private static final String SOURCE = "input/bindings.json";
    /** Digital action. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Actions of the game. */
    private static final List<Action> ACTIONS = List.of(JUMP, FIRE, MOVE);
    /** Valid file. */
    private static final String FILE = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "comment": "Default bindings.",
          "actions": {
            "jump": ["KEY_SPACE", "KEY_W", "GAMEPAD_A"],
            "fire": ["POINTER_LEFT", "KEY_SPACE"],
            "move": []
          }
        }""";

    /**
     * Parses a file.
     *
     * @param json The file content.
     * @return The parsed root.
     */
    private static JsonValue parse(String json)
    {
        return new JsonReader().read(json.getBytes(StandardCharsets.UTF_8), SOURCE);
    }

    /**
     * Reads a file with the actions of the game.
     *
     * @param json The file content.
     * @return The bindings.
     */
    private static Bindings read(String json)
    {
        return Bindings.read(parse(json), ACTIONS);
    }

    /**
     * A valid file gives the codes of each action in file order.
     */
    @Test
    void testRead()
    {
        final Bindings bindings = read(FILE);

        assertEquals(ACTIONS, bindings.getActions());
        assertArrayEquals(new int[]
        {
            Key.SPACE, Key.W, GamepadButton.A
        }, bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            PointerButton.LEFT, Key.SPACE
        }, bindings.getCodes(FIRE));
        assertEquals(0, bindings.getCodes(MOVE).length);
    }

    /**
     * Invalid files are refused with the file, line, column, JSON path and action.
     *
     * @param from Text of the valid file to replace.
     * @param to Replacement.
     * @param message Expected error description.
     * @param where Expected location after the source name: line, column, JSON path and parameter.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        "KEY_W"|"KEY_Q_"|Unknown input code name: KEY_Q_|6:27, $.actions.jump[1], jump
        "KEY_W"|"key_w"|Unknown input code name: key_w|6:27, $.actions.jump[1], jump
        "KEY_W"|"KEY_SPACE"|Code bound twice to the action: KEY_SPACE|6:27, $.actions.jump[1], jump
        "KEY_W"|12|Expected a string or an object, found an integer|6:27, $.actions.jump[1], jump
        "KEY_W"|"-KEY_W"|A button of a digital action takes the sign 1 only: jump|6:27, $.actions.jump[1], jump
        "KEY_W"|"-GAMEPAD_AXIS_LEFT_TRIGGER"|A trigger has no negative half: GAMEPAD_AXIS_LEFT_TRIGGER|6:27, $.actions.jump[1], jump
        "KEY_W"|"GAMEPAD_AXIS_LEFT_X", "-GAMEPAD_AXIS_LEFT_X"|Code bound twice to the action: GAMEPAD_AXIS_LEFT_X|6:50, $.actions.jump[2], jump
        "KEY_W"|{"code": "KEY_W", "threshold": 0.5}|Threshold applies to axes only: KEY_W|6:27, $.actions.jump[1], jump
        "KEY_W"|{"code": "GAMEPAD_AXIS_LEFT_X", "threshold": 0}|Threshold must be in (0, 1]: 0.0|6:27, $.actions.jump[1], jump
        "KEY_W"|{"code": "GAMEPAD_AXIS_LEFT_X", "threshold": 1.5}|Above the maximum 1.0: 1.5|6:72, $.actions.jump[1].threshold, threshold
        "KEY_W"|{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 0.5}|Dead zone applies to analog actions only: jump|6:27, $.actions.jump[1], jump
        "KEY_W"|{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 0.5, "threshold": 0.5}|A binding object takes either a dead zone or a threshold|6:27, $.actions.jump[1], jump
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X", "threshold": 0.5}]|Threshold applies to digital actions only: move|8:14, $.actions.move[0], move
        "move": []|"move": ["-KEY_Q_"]|Unknown input code name: KEY_Q_|8:14, $.actions.move[0], move
        "move": []|"move": ["KEY_A", "-KEY_A"]|Code bound twice to the action: KEY_A|8:23, $.actions.move[1], move
        "move": []|"move": [{"code": "KEY_A", "deadZone": 0.1}]|Dead zone applies to axes only: KEY_A|8:14, $.actions.move[0], move
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 1}]|Dead zone must be in [0, 1): 1.0|8:14, $.actions.move[0], move
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": -0.1}]|Below the minimum 0.0: -0.1|8:58, $.actions.move[0].deadZone, deadZone
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 1.5}]|Above the maximum 1.0: 1.5|8:58, $.actions.move[0].deadZone, deadZone
        "move": []|"move": [{"code": "", "deadZone": 0.2}]|Shorter than the minimum length 1: 0|8:23, $.actions.move[0].code, code
        "KEY_W"|""|Shorter than the minimum length 1: 0|6:27, $.actions.jump[1], jump
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X"}]|A binding object takes either a dead zone or a threshold|8:14, $.actions.move[0], move
        "move": []|"move": [{"deadZone": 0.2}]|Missing value|8:14, $.actions.move[0], code
        "move": []|"move": [{"code": 3, "deadZone": 0.2}]|Expected a string, found an integer|8:23, $.actions.move[0].code, code
        "move": []|"move": [{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 0.2, "x": 1}]|Unknown field|8:68, $.actions.move[0].x, x
        "jump":|"jmup":|Missing value|5:14, $.actions, jump
        "move": []|"move": [], "dash": []|Action not declared by the game|8:25, $.actions.dash, dash
        "lionengine.bindings"|"x.y"|Unknown format x.y, expected lionengine.bindings|2:13, $.format, format
        "version": 1|"version": 2|Unsupported version 2, supported from 1 to 1|3:14, $.version, version
        "comment"|"commentary"|Unknown field|4:17, $.commentary, commentary
        "actions"|"action"|Missing value|1:1, $, actions
        """)
    void testInvalid(String from, String to, String message, String where)
    {
        final JsonValue root = parse(FILE.replace(from, to));
        final DefinitionException error = assertThrows(DefinitionException.class, () -> Bindings.read(root, ACTIONS));

        assertEquals(message + " (" + SOURCE + ':' + where + ')', error.getMessage());
    }

    /**
     * Analog bindings: a sign prefix on buttons and axes, a dead zone in a binding object, the default dead zone
     * otherwise.
     */
    @Test
    void testReadAnalog()
    {
        final Bindings bindings = read(FILE.replace("\"move\": []", """
            "move": ["-KEY_LEFT", "KEY_RIGHT", "-GAMEPAD_AXIS_LEFT_X",
                     { "code": "-GAMEPAD_AXIS_RIGHT_X", "deadZone": 0.25, "comment": "inverted" },
                     { "code": "GAMEPAD_AXIS_LEFT_TRIGGER", "deadZone": 0 }]"""));
        final int id = MOVE.id();

        assertArrayEquals(new int[]
        {
            Key.LEFT, Key.RIGHT, GamepadAxis.LEFT_X, GamepadAxis.RIGHT_X, GamepadAxis.LEFT_TRIGGER
        }, bindings.getCodes(MOVE));
        assertArrayEquals(new int[]
        {
            -1, 1, -1, -1, 1
        }, bindings.signsOf(id));
        assertArrayEquals(new double[]
        {
            Bindings.DEFAULT_DEAD_ZONE, Bindings.DEFAULT_DEAD_ZONE, Bindings.DEFAULT_DEAD_ZONE, 0.25, 0.0
        }, bindings.limitsOf(id));
    }

    /**
     * Axes on a digital action: the half of a stick from the sign prefix, a threshold in a binding object, the default
     * threshold otherwise.
     */
    @Test
    void testReadThreshold()
    {
        final Bindings bindings = read(FILE.replace("\"KEY_W\"", """
            "-GAMEPAD_AXIS_LEFT_Y", { "code": "GAMEPAD_AXIS_RIGHT_TRIGGER", "threshold": 0.7 },
            { "code": "-GAMEPAD_AXIS_RIGHT_X", "threshold": 1 }"""));
        final int id = JUMP.id();

        assertArrayEquals(new int[]
        {
            Key.SPACE, GamepadAxis.LEFT_Y, GamepadAxis.RIGHT_TRIGGER, GamepadAxis.RIGHT_X, GamepadButton.A
        }, bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            1, -1, 1, -1, 1
        }, bindings.signsOf(id));
        assertArrayEquals(new double[]
        {
            Bindings.DEFAULT_THRESHOLD, Bindings.DEFAULT_THRESHOLD, 0.7, 1.0, Bindings.DEFAULT_THRESHOLD
        }, bindings.limitsOf(id));
    }

    /**
     * Every action of the game is required in the file.
     */
    @Test
    void testMissingAction()
    {
        final JsonValue root = parse(FILE.replace("\"move\": []", "\"comment\": \"no move\""));
        final DefinitionException error = assertThrows(DefinitionException.class, () -> Bindings.read(root, ACTIONS));

        assertEquals("Missing value (input/bindings.json:5:14, $.actions, move)", error.getMessage());
    }

    /**
     * Wrong value types are refused.
     */
    @Test
    void testWrongTypes()
    {
        final JsonValue array = parse("[]");
        final JsonValue codes = parse(FILE.replace("\"move\": []", "\"move\": \"KEY_A\""));

        assertThrows(DefinitionException.class, () -> Bindings.read(array, ACTIONS));
        assertThrows(DefinitionException.class, () -> Bindings.read(codes, ACTIONS));
    }

    /**
     * Malformed JSON is refused by the reader, with its position.
     */
    @Test
    void testMalformed()
    {
        final String json = FILE.replace("\"KEY_W\",", "\"KEY_W\"");

        assertThrows(DefinitionException.class, () -> parse(json));
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testInvalidArguments()
    {
        final JsonValue root = parse(FILE);
        final List<Action> sameName = List.of(JUMP, new Action(3, "jump", ActionKind.DIGITAL));

        assertThrows(IllegalArgumentException.class, () -> Bindings.read(null, ACTIONS));
        assertThrows(IllegalArgumentException.class, () -> Bindings.read(root, (List<Action>) null));
        assertThrows(IllegalArgumentException.class, () -> Bindings.read(root, sameName));
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = Bindings.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
