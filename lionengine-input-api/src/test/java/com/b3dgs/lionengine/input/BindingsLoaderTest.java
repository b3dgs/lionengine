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
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test {@link BindingsLoader}: a bindings definition file read by its key through the resources (REQ-IN-001,
 * REQ-DEF-001, ADR-0163).
 */
final class BindingsLoaderTest
{
    /** Key of the valid file. */
    private static final ResourceKey KEY = new ResourceKey("input/bindings.json");
    /** Key of a refused file. */
    private static final ResourceKey REFUSED = new ResourceKey("input/refused.json");
    /** Digital action. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Actions of the game. */
    private static final List<Action> ACTIONS = List.of(JUMP, MOVE);
    /** Valid file. */
    private static final String FILE = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {
            "jump": ["KEY_SPACE", "GAMEPAD_A"],
            "move": ["-KEY_LEFT", "KEY_RIGHT"]
          }
        }""";

    /** Provider of the files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** Resources of the files. */
    private final Resources resources = new Resources(provider);

    /**
     * Creates the test with its files.
     */
    BindingsLoaderTest()
    {
        super();

        provider.put(KEY, FILE.getBytes(StandardCharsets.UTF_8));
        provider.put(REFUSED, FILE.replace("KEY_SPACE", "KEY_Q_").getBytes(StandardCharsets.UTF_8));
    }

    /**
     * A valid file gives its bindings and its stream is closed.
     */
    @Test
    void testLoad()
    {
        final Bindings bindings = new BindingsLoader(resources).load(KEY, ACTIONS);

        assertEquals(ACTIONS, bindings.getActions());
        assertArrayEquals(new int[]
        {
            Key.SPACE, GamepadButton.A
        }, bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            Key.LEFT, Key.RIGHT
        }, bindings.getCodes(MOVE));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A refused file is a definition error naming the key of the file, with its position.
     */
    @Test
    void testRefused()
    {
        final BindingsLoader loader = new BindingsLoader(resources);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(REFUSED, ACTIONS));

        assertEquals("Unknown input code name: KEY_Q_ (input/refused.json:5:14, $.actions.jump[0], jump)",
                     exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file larger than the document limit of the reader is a definition error naming the key of the file.
     */
    @Test
    void testLimit()
    {
        final BindingsLoader loader = new BindingsLoader(resources, new JsonReader(64, 8, 64));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(KEY, ACTIONS));

        assertTrue(exception.getMessage().contains(KEY.path()), exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A missing file is a resource error; {@code null} arguments are refused.
     */
    @Test
    void testErrors()
    {
        final BindingsLoader loader = new BindingsLoader(resources);
        final ResourceKey missing = new ResourceKey("input/missing.json");

        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> loader.load(missing, ACTIONS)).getReason());
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, ACTIONS));
        assertThrows(IllegalArgumentException.class, () -> loader.load(KEY, null));
        assertThrows(IllegalArgumentException.class, () -> new BindingsLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new BindingsLoader(resources, null));
    }
}
