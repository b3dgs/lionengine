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

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ParticleLoader;

/**
 * Test the {@link Validator}, the {@link Problem} and the {@link ProjectFile} (desktop-editor.md, "The project and its
 * files", ADR-0361).
 */
final class ValidatorTest
{
    /** A message. */
    private static final String MESSAGE = "message";

    /**
     * Test a valid file, a refused file, a file of an unknown format and a file that is not valid JSON.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testCheck(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Validator validator = new Validator(registry);
        final File valid = Projects.write(temp, "valid.json", Projects.DRAG_TWO);
        final File broken = Projects.write(temp, "broken.json", Projects.BROKEN);
        final File unknown = Projects.write(temp, "unknown.json", "{\"format\": \"game.unknown\"}");
        final File syntax = Projects.write(temp, "syntax.json", "{\"format\": ");

        assertEquals(new ProjectFile(valid, ParticleLoader.FORMAT, null), validator.check(valid));
        final ProjectFile refused = validator.check(broken);
        assertEquals(new Problem(broken, 4, 11, "$.drag", null, "drag", "Below the minimum 0.0: -1.0"),
                     refused.problem());
        assertEquals(new ProjectFile(unknown, "game.unknown", null), validator.check(unknown));
        final ProjectFile invalid = validator.check(syntax);
        assertFalse(invalid.hasFormat());
        assertTrue(invalid.hasProblem());
        assertEquals(syntax, invalid.problem().file());
        final File missing = temp.resolve("missing.json").toFile();
        assertThrows(IOException.class, () -> validator.check(missing));
        assertThrows(IllegalArgumentException.class, () -> validator.check(null));
        assertThrows(IllegalArgumentException.class, () -> new Validator(null));
    }

    /**
     * Test the problem of an error and its report line.
     */
    @Test
    void testProblem()
    {
        final File file = new File("data/hero.json");
        final Problem problem = Problem.of(file, new DefinitionException(MESSAGE, "game:hero", "speed"));

        assertEquals(new Problem(file, 0, 0, null, "game:hero", "speed", MESSAGE), problem);
        assertEquals("data/hero.json:0:0: message (id game:hero, parameter speed)",
                     Diagnostics.line("data/hero.json", problem));
        assertNull(Problem.unlocated(file, MESSAGE).path());
        assertThrows(IllegalArgumentException.class, () -> new Problem(null, 0, 0, null, null, null, MESSAGE));
        assertThrows(IllegalArgumentException.class, () -> new Problem(file, 0, 0, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Problem(file, -1, 0, null, null, null, MESSAGE));
        assertThrows(IllegalArgumentException.class, () -> new Problem(file, 0, -1, null, null, null, MESSAGE));
        assertThrows(IllegalArgumentException.class, () -> new ProjectFile(null, null, null));
    }
}
