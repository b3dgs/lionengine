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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.swing.JLabel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EngineExtension;

/**
 * Test the {@link SwingLauncher} (desktop-editor.md decision 12, ADR-0363): the arguments that open the window, and a
 * command run as the command line runs it, with its exit code, in a process of its own.
 */
final class SwingLauncherTest
{
    /** The time a process of the launcher may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 120L;
    /** The exit code of a usage error. */
    private static final int USAGE = 2;

    /**
     * Runs the launcher in a process of its own, without a display.
     *
     * @param temp The folder of the output.
     * @param args The arguments.
     * @return The exit code.
     * @throws IOException If the process cannot be started.
     * @throws InterruptedException If interrupted while waiting.
     */
    private static int launch(Path temp, String... args) throws IOException, InterruptedException
    {
        final List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-Djava.awt.headless=true");
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(SwingLauncher.class.getName());
        command.addAll(List.of(args));
        final File output = temp.resolve("output.txt").toFile();
        final Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output).start();
        assertTrue(process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS), "The launcher did not exit");
        return process.exitValue();
    }

    /**
     * Test the arguments that open the window: none, or only existing folders, with a display.
     *
     * @param temp A folder.
     */
    @Test
    void testIsWindow(@TempDir Path temp)
    {
        final String folder = temp.toString();

        assertTrue(SwingLauncher.isWindow(new String[0], false));
        assertTrue(SwingLauncher.isWindow(new String[]
        {
            folder, folder
        }, false));
        assertFalse(SwingLauncher.isWindow(new String[0], true));
        assertFalse(SwingLauncher.isWindow(new String[]
        {
            folder
        }, true));
        assertFalse(SwingLauncher.isWindow(new String[]
        {
            "validate", folder
        }, false));
        assertFalse(SwingLauncher.isWindow(new String[]
        {
            folder, temp.resolve("missing").toString()
        }, false));
        assertEquals(List.of(new File(folder)), SwingLauncher.getFolders(new String[]
        {
            folder
        }));
    }

    /**
     * Test the arguments and extensions refused.
     */
    @Test
    void testRefused()
    {
        final String[] none = null;
        final String[] nullArgument = new String[1];
        final EditorExtension[] extensions = null;
        final EditorExtension[] nullExtension = new EditorExtension[1];

        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.isWindow(none, false));
        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.isWindow(nullArgument, false));
        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.register(extensions));
        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.register(nullExtension));
        assertFalse(SwingLauncher.register(new EngineExtension()).getFormats().isEmpty());
    }

    /**
     * Test the components of the inspectors refused when {@code null}, and accepted otherwise.
     */
    @Test
    void testInspectorsRefused()
    {
        final CustomInspector component = (model, row) -> new JLabel();
        final Map<String, CustomInspector> nullKey = new HashMap<>();
        nullKey.put(null, component);
        final Map<String, CustomInspector> nullComponent = new HashMap<>();
        nullComponent.put("name", null);

        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.checkInspectors(null));
        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.checkInspectors(nullKey));
        assertThrows(IllegalArgumentException.class, () -> SwingLauncher.checkInspectors(nullComponent));
        SwingLauncher.checkInspectors(Map.of("name", component));
        SwingLauncher.checkInspectors(Map.of());
    }

    /**
     * Test the command {@code validate} run by the launcher, which exits with its code: {@code 0} for valid files,
     * {@code 1} for an invalid one, {@code 2} without a command and without a display.
     *
     * @param temp The folders of the project.
     * @throws IOException If a file cannot be copied or the process started.
     * @throws InterruptedException If interrupted while waiting.
     */
    @Test
    void testCommand(@TempDir Path temp) throws IOException, InterruptedException
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final Path valid = temp.resolve("valid");
        Files.createDirectories(valid);
        Files.copy(dust.toPath(), valid.resolve("dust.json"));

        assertEquals(0, launch(temp, "validate", valid.toString()));
        assertEquals(1, launch(temp, "validate", project.toString()));
        final String output = Files.readString(temp.resolve("output.txt"), StandardCharsets.UTF_8);
        assertTrue(output.contains("broken.json"), output);
        assertEquals(USAGE, launch(temp));
    }
}
