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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.input.Action;

/**
 * Runs the command {@code validate} over every data file of the module {@code lionengine-showcase}, each game folder
 * with the editor launcher of its game and the other folders with the engine only, as the CI will (REQ-EDIT-001,
 * REQ-EDIT-010, REQ-EDIT-012, ADR-0342, editor-command-line.md, "validate"): no file has an error. The auto-tiling
 * rules files, which are not named {@code *.json}, are named on the command line, and a bindings file of the actions of
 * each game is written, the games keeping their bindings in code.
 *
 * <p>
 * The test runs in the folder of this module, beside the one of the showcase in the repository.
 * </p>
 */
final class ShowcaseDataTest
{
    /** The sources of the showcase, from the folder of this module. */
    private static final File SOURCES = new File("../lionengine-showcase/src");
    /** The folder of the files of the games. */
    private static final File GAMES = new File(SOURCES, "main/resources/com/b3dgs/lionengine/showcase");
    /** The folders without an editor: the depth demo, which has no data file, the common files and the launcher. */
    private static final List<String> ENGINE = List.of("colonnade", "common", "launcher");
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The part of the summary of a run without error. */
    private static final String NO_ERROR = " 0 with errors, ";
    /** The level of Fox Hop, in the folder of the game. */
    private static final String LEVEL = "levels/meadow.json";
    /** The auto-tiling rules of Bog and Bone. */
    private static final List<String> BOG_RULES = List.of("fog", "forest", "ground", "mountains", "water");

    /**
     * Returns the games, each with its folder and the extension of its editor launcher.
     *
     * @return The games.
     */
    static Stream<Arguments> games()
    {
        return Stream.of(Arguments.of("rally", new NeonRallyEditor()),
                         Arguments.of("reef", new PearlPuffEditor()),
                         Arguments.of("meadow", new FoxHopEditor()),
                         Arguments.of("nebula", new StarMothEditor()),
                         Arguments.of("hollow", new GrimHollowEditor()),
                         Arguments.of("bog", new BogAndBoneEditor()),
                         Arguments.of("coast", new CopperCoastEditor()),
                         Arguments.of("fell", new CrimsonFellEditor()),
                         Arguments.of("ridge", new WindfallRidgeEditor()));
    }

    /**
     * Runs a command of the editor over a fake standard output and error.
     *
     * @param args The command and its arguments.
     * @param extensions The extensions, after the one of the engine.
     * @return The standard output then the standard error, the exit code on the last line; line ends are
     *         {@code \n} on every system.
     */
    private static String launch(List<String> args, EditorExtension... extensions)
    {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = EditorLauncher.launch(args.toArray(new String[0]), outStream, errStream, extensions);
        }
        final String text = out.toString(StandardCharsets.UTF_8) + err.toString(StandardCharsets.UTF_8);
        return text.replace("\r\n", "\n") + code;
    }

    /**
     * Returns the arguments of the command {@code validate} of paths.
     *
     * @param paths The paths.
     * @return The command and the paths.
     */
    private static List<String> validate(String... paths)
    {
        final List<String> args = new ArrayList<>();
        args.add(VALIDATE);
        args.addAll(Arrays.asList(paths));
        return args;
    }

    /**
     * Tells whether a run checked its files without error: no error line, every file validated or skipped as a
     * provenance file, exit code 0.
     *
     * @param result The result of the run.
     * @return {@code true} if clean.
     */
    private static boolean clean(String result)
    {
        final boolean summaryOnly = result.startsWith("Checked ") && result.indexOf('\n') == result.lastIndexOf('\n');
        final boolean provenance = result.contains(" 0 skipped.") || result.contains(" lionengine.provenance).");
        return summaryOnly && provenance && result.contains(NO_ERROR) && result.endsWith("\n0");
    }

    /**
     * Test the folder of each game with its editor launcher: every data file validated, but the provenance files.
     *
     * @param folder The folder of the game.
     * @param extension The extension of the editor launcher of the game.
     */
    @ParameterizedTest
    @MethodSource("games")
    void testGame(String folder, EditorExtension extension)
    {
        final File files = new File(GAMES, folder);
        assertTrue(files.isDirectory(), files.getAbsolutePath());

        final String result = launch(validate(files.getPath()), extension);

        assertTrue(clean(result), result);
        assertFalse(result.startsWith("Checked 0 files"), result);
    }

    /**
     * Test the other folders with the engine only, and that every folder of the showcase is checked: a new game needs
     * an editor launcher in this test, and no data file lies outside the folder of the games.
     *
     * @throws IOException If the sources cannot be walked.
     */
    @Test
    void testOtherFolders() throws IOException
    {
        final List<String> folders = new ArrayList<>(ENGINE);
        games().forEach(game -> folders.add((String) game.get()[0]));
        final String[] found = GAMES.list();
        Arrays.sort(found);
        final List<String> outside;
        try (Stream<Path> files = Files.walk(SOURCES.toPath()))
        {
            outside = files.filter(file -> file.toString().endsWith(".json"))
                           .filter(file -> !file.startsWith(GAMES.toPath()))
                           .map(Path::toString)
                           .toList();
        }

        final String result = launch(validate(new File(GAMES, ENGINE.get(0)).getPath(),
                                              new File(GAMES, ENGINE.get(1)).getPath(),
                                              new File(GAMES, ENGINE.get(2)).getPath()));

        assertTrue(clean(result), result);
        assertEquals(folders.stream().sorted().toList(), Arrays.asList(found));
        assertEquals(List.of(), outside);
    }

    /**
     * Test the auto-tiling rules files of Bog and Bone, Grim Hollow and Windfall Ridge, named on the command line, with the tile counts
     * of their games.
     */
    @Test
    void testRules()
    {
        final List<String> bog = new ArrayList<>();
        bog.add(VALIDATE);
        for (final String rules : BOG_RULES)
        {
            bog.add(new File(GAMES, "bog/levels/" + rules + ".autotile").getPath());
        }
        final File hollow = new File(GAMES, "hollow/levels/hollow.autotile");

        final File ridge = new File(GAMES, "ridge/tiles/ground.autotile");

        final String bogResult = launch(bog, new BogAndBoneEditor());
        final String hollowResult = launch(validate(hollow.getPath()), new GrimHollowEditor());
        final String ridgeResult = launch(validate(ridge.getPath()), new WindfallRidgeEditor());

        assertEquals("Checked 5 files: 5 validated, 0 with errors, 0 skipped.\n0", bogResult);
        assertEquals("Checked 1 files: 1 validated, 0 with errors, 0 skipped.\n0", hollowResult);
        assertEquals("Checked 1 files: 1 validated, 0 with errors, 0 skipped.\n0", ridgeResult);
    }

    /**
     * Test the level of Fox Hop with its launcher (level-format.md, "Reading and writing", ADR-0390): the level file
     * validated alone with its tileset file and the object files of its bodies, and a copy whose first monster has a
     * kind the game does not have refused at that value, with the object kinds the launcher gives.
     *
     * @param temp The folder of the copy of the files of the game.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFoxHopLevel(@TempDir Path temp) throws IOException
    {
        final Path game = new File(GAMES, "meadow").toPath();
        final Path copy = temp.resolve("com/b3dgs/lionengine/showcase/meadow");
        try (Stream<Path> files = Files.walk(game))
        {
            for (final Path file : files.filter(Files::isRegularFile).toList())
            {
                final Path target = copy.resolve(game.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
        final Path level = copy.resolve(LEVEL);
        final String text = Files.readString(level, StandardCharsets.UTF_8);
        Files.writeString(level, text.replaceFirst("\"hedgehog\"", "\"wolf\""), StandardCharsets.UTF_8);

        final String valid = launch(validate(new File(GAMES, "meadow/" + LEVEL).getPath()), new FoxHopEditor());
        final String wolf = launch(validate(level.toString()), new FoxHopEditor());

        assertEquals("Checked 1 files: 1 validated, 0 with errors, 0 skipped.\n0", valid);
        assertTrue(wolf.contains("$.layers[1].objects[0].values.kind"), wolf);
        assertTrue(wolf.contains("wolf"), wolf);
        assertTrue(wolf.endsWith("\n1"), wolf);
    }

    /**
     * Test a bindings file of each game: every action of the game, unbound, validated with its launcher; an action
     * the game does not declare is an error.
     *
     * @param folder The folder of the game.
     * @param extension The extension of the editor launcher of the game.
     * @param temp The folder of the bindings files.
     * @throws IOException If a file cannot be written.
     */
    @ParameterizedTest
    @MethodSource("games")
    void testBindings(String folder, EditorExtension extension, @TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        extension.register(registry);
        final StringBuilder actions = new StringBuilder();
        for (final Action action : registry.getActions())
        {
            actions.append(actions.isEmpty() ? "" : ", ").append('"').append(action.name()).append("\": []");
        }
        final String text = "{\"format\": \"lionengine.bindings\", \"version\": 1, \"actions\": {" + actions + "}}";
        final Path valid = Files.writeString(temp.resolve(folder + ".json"), text, StandardCharsets.UTF_8);
        final Path unknown = Files.writeString(temp.resolve("unknown.json"),
                                               text.replace("{\"", "{\"unknown\": [], \""),
                                               StandardCharsets.UTF_8);

        final String validResult = launch(validate(valid.toString()), extension);
        final String unknownResult = launch(validate(unknown.toString()), extension);

        assertFalse(registry.getActions().isEmpty());
        assertEquals("Checked 1 files: 1 validated, 0 with errors, 0 skipped.\n0", validResult);
        assertTrue(unknownResult.contains("Action not declared by the game"), unknownResult);
    }
}
