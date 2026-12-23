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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test of the values of the playtest hook (playtest-bots.md, "Probes", ADR-0420): the probes, the context and the hook
 * of the registry refuse what is not valid.
 */
final class PlaytestProbeTest
{
    /** A description. */
    private static final String DESCRIPTION = "A value.";

    /**
     * Test the probes of each factory.
     */
    @Test
    void testFactories()
    {
        final PlaytestProbe number = PlaytestProbe.number("player.x", "m", DESCRIPTION);
        assertEquals(PlaytestProbe.Type.NUMBER, number.type());
        assertEquals("m", number.unit());
        assertFalse(number.event());
        assertEquals("", PlaytestProbe.number("x_2", "", DESCRIPTION).unit());

        assertEquals(PlaytestProbe.Type.BOOLEAN, PlaytestProbe.bool("Grounded", DESCRIPTION).type());
        assertEquals(PlaytestProbe.Type.TEXT, PlaytestProbe.text("state", DESCRIPTION).type());

        final PlaytestProbe event = PlaytestProbe.event("jump", DESCRIPTION);
        assertEquals(PlaytestProbe.Type.BOOLEAN, event.type());
        assertTrue(event.event());
    }

    /**
     * Test the names refused.
     *
     * @param name The name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "2x", "_x", "x-y", "x y", "été", "ended"
    })
    void testNameRefused(String name)
    {
        assertThrows(IllegalArgumentException.class, () -> PlaytestProbe.bool(name, DESCRIPTION));
    }

    /**
     * Test the probes refused: a value {@code null}, a unit of a probe that is not a number, an event that is not a
     * boolean.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> PlaytestProbe.number(null, "m", DESCRIPTION));
        assertThrows(IllegalArgumentException.class, () -> PlaytestProbe.number("x", null, DESCRIPTION));
        assertThrows(IllegalArgumentException.class, () -> PlaytestProbe.number("x", "m", null));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestProbe("x", null, "", DESCRIPTION, false));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestProbe("x", PlaytestProbe.Type.TEXT, "m", DESCRIPTION, false));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestProbe("x", PlaytestProbe.Type.NUMBER, "", DESCRIPTION, true));
    }

    /**
     * Test the context: given to the game by a run, each value but the seed refused when {@code null}.
     *
     * @param folder The project folder.
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testContext(@TempDir Path folder) throws IOException
    {
        final Path script = folder.resolve("script.json");
        Files.writeString(script,
                          "{\"format\": \"lionengine.playtest\", \"version\": 1, \"level\": \"a.json\", \"steps\": 1}",
                          StandardCharsets.UTF_8);
        final CounterGame game = new CounterGame(10);
        final Launch launch = Launch.run(new String[]
        {
            "playtest", script.toString(), folder.toString()
        }, new EngineExtension(), game);
        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());

        final PlaytestContext context = game.getContext();
        assertNull(context.seed());
        assertEquals(context,
                     new PlaytestContext(context.level(),
                                         context.resources(),
                                         null,
                                         context.platform(),
                                         context.backend(),
                                         context.log()));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestContext(null,
                                               context.resources(),
                                               null,
                                               context.platform(),
                                               context.backend(),
                                               context.log()));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestContext(context.level(),
                                               null,
                                               null,
                                               context.platform(),
                                               context.backend(),
                                               context.log()));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestContext(context.level(),
                                               context.resources(),
                                               null,
                                               null,
                                               context.backend(),
                                               context.log()));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestContext(context.level(),
                                               context.resources(),
                                               null,
                                               context.platform(),
                                               null,
                                               context.log()));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlaytestContext(context.level(),
                                               context.resources(),
                                               null,
                                               context.platform(),
                                               context.backend(),
                                               null));
    }

    /**
     * Test the hook of the registry: none by default, {@code null} refused.
     */
    @Test
    void testRegistry()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertNull(registry.getPlaytest());
        assertThrows(IllegalArgumentException.class, () -> registry.setPlaytest(null));
        final CounterGame game = new CounterGame(1);
        registry.setPlaytest(game);
        assertEquals(game, registry.getPlaytest());
    }
}
