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
package com.b3dgs.lionengine.examples.ecs;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.LevelImport;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.PlayStart;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.examples.editor.ObjectPreviewExample;
import com.b3dgs.lionengine.examples.editor.SheetPreviewExample;
import com.b3dgs.lionengine.examples.level.LevelFileExample;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link BombEditor}: with the extension of the game, the command {@code validate} checks the object
 * definition and bindings files of the game and the command {@code apply} applies a journal to them; without it, the
 * engine does not know their trait ids and actions. The command {@code import} turns the Tiled maps of the examples
 * into levels with the import table of the game.
 */
final class BombEditorTest
{
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The apply command. */
    private static final String APPLY = "apply";
    /** The import command. */
    private static final String IMPORT = "import";
    /** The data files of the examples, from the folder of this module. */
    private static final String EXAMPLES = "src/main/resources/" + BombEditor.ROOT;
    /** The pointer of the steps of the fuse. */
    private static final String STEPS = "/traits/example:fuse/steps";

    /**
     * Writes the data files of the game.
     *
     * @param folder The folder.
     * @param bomb The content of the object definition file.
     * @throws IOException If a file cannot be written.
     */
    private static void write(Path folder, String bomb) throws IOException
    {
        Files.createDirectories(folder.resolve("objects"));
        Files.writeString(folder.resolve("objects/bomb.json"), bomb, StandardCharsets.UTF_8);
        Files.writeString(folder.resolve("bindings.json"), BombEditor.BINDINGS, StandardCharsets.UTF_8);
    }

    /**
     * Runs a command of the editor over fake standard output and error.
     *
     * @param out The receiver of the standard output.
     * @param args The command and its arguments.
     * @param extensions The extensions.
     * @return The exit code.
     */
    private static int launch(ByteArrayOutputStream out, String[] args, EditorExtension... extensions)
    {
        try (PrintStream stream = new PrintStream(out, true, StandardCharsets.UTF_8))
        {
            return EditorLauncher.launch(args, stream, stream, extensions);
        }
    }

    /**
     * Test the files of the game with its launcher: both validated, exit code 0.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValid(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                },
                                new BombEditor());

        assertEquals("Checked 2 files: 2 validated, 0 with errors, 0 skipped.",
                     out.toString(StandardCharsets.UTF_8).trim());
        assertEquals(0, code);
    }

    /**
     * Test a typo in a parameter of a trait of the game: reported with its file, id and parameter, exit code 1.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTypo(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.TYPO);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                },
                                new BombEditor());

        final String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("id example:fuse, parameter steps"), text);
        assertTrue(text.contains("1 with errors"), text);
        assertEquals(1, code);
    }

    /**
     * Test the files of the game without its launcher: the engine does not know the trait ids and the actions.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWithoutGame(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                });

        final String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Action not declared by the game"), text);
        assertTrue(text.contains("Unknown registry id"), text);
        assertTrue(text.contains("2 with errors"), text);
        assertEquals(1, code);
    }

    /**
     * Test the inspector the game registers for its bindings file: its name bound to a component that the model of
     * the file gives to the window, and the file still validated with it registered.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written or opened.
     */
    @Test
    void testInspector(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);
        final File file = folder.resolve("bindings.json").toFile();
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(file);
        final InspectorModel model = new InspectorModel(workspace, file);

        final JLabel label = (JLabel) BombEditor.getInspectors().get(BombEditor.INSPECTOR).create(model, null);

        assertEquals(BombEditor.INSPECTOR, model.getInspector());
        assertEquals("Bindings of bindings.json", label.getText());
    }

    /**
     * Test the game data of the launcher for the object tab (object-editors.md, "Data of the game"): the scale
     * of the game, and the sprite of the hero of the editor examples, the same pair as the one of the object preview
     * example gives; an object file without a sprite has none.
     */
    @Test
    void testGameData()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);

        final ObjectSprite sprite = registry.getObjectSprite(new ResourceKey(BombEditor.SPRITE_OBJECT));

        assertEquals(16.0, registry.getPixelsPerMeter(), 0.0);
        assertEquals(new ResourceKey(ObjectPreviewExample.HERO), new ResourceKey(BombEditor.SPRITE_OBJECT));
        assertEquals(new ResourceKey(SheetPreviewExample.HERO), sprite.sheet());
        assertEquals(ObjectPreviewExample.WALK, sprite.animation());
        assertNull(registry.getObjectSprite(new ResourceKey(ObjectDefinitionExample.SOURCE)));
    }

    /**
     * The scale of the launcher meets the tiles of the hills level (level-format.md, "Level view"): the cells of the
     * tileset file of {@code composition/level/hills.json} are as many pixels as the launcher gives a meter, so the
     * grid of the level tab falls on its tiles. The cells of the meadow files of the examples are 32 pixels, and the
     * scale their own tests and {@code LevelPreviewExample} give them, since one launcher gives one scale to every file
     * of its project.
     *
     * @throws IOException If the tileset file cannot be read.
     */
    @Test
    void testScaleMeetsHills() throws IOException
    {
        final Path tileset = Path.of(EXAMPLES, "composition/level/tiles.json");
        final Path meadow = Path.of(EXAMPLES, "tilemap/tileset/meadow.json");
        final JsonReader reader = new JsonReader();

        assertEquals(BombEditor.PIXELS_PER_METER,
                     reader.read(Files.readAllBytes(tileset), "tiles.json").asObject().get("cellWidth").asDouble(),
                     0.0);
        assertEquals(2.0 * BombEditor.PIXELS_PER_METER,
                     reader.read(Files.readAllBytes(meadow), "meadow.json").asObject().get("cellWidth").asDouble(),
                     0.0);
    }

    /**
     * Test the frame of a runner drawn over the view of a level (ADR-0450): its sheet a file of the examples beside the
     * level of the runners, read from the resource root of the examples, naming the image of the hero of the hills, at
     * the scale of the game, with the animation of the sprite; the sheet validated with the other data files of the
     * examples ({@link #testExamplesLevels()}).
     *
     * @throws IOException If the sheet file cannot be read.
     */
    @Test
    void testRunnerSprite() throws IOException
    {
        final Path sheet = Path.of(EXAMPLES, BombEditor.RUNNER_SPRITE.sheet().path());
        final JsonValue root = new JsonReader().read(Files.readAllBytes(sheet), "runner.json");

        final String image = root.asObject().get("image").asString();
        assertTrue(Files.isRegularFile(Path.of(EXAMPLES, image)), image);
        assertEquals("composition/hills/hero.png", image);
        assertEquals(BombEditor.PIXELS_PER_METER, root.asObject().get("cellWidth").asDouble(), 0.0);
        assertTrue(root.asObject().get("animations").asObject().has(BombEditor.RUNNER_SPRITE.animation()));
    }

    /**
     * Describes the parameters of a schema, to compare two schemas declared apart.
     *
     * @param schema The schema.
     * @return Per parameter its name, type, unit, bounds and default value.
     */
    private static List<String> describe(Schema schema)
    {
        final List<String> parameters = new ArrayList<>();
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            parameters.add(parameter.getName() + ' ' + parameter.getType() + ' ' + parameter.getUnit() + ' '
                           + parameter.getMin() + ' ' + parameter.getMax() + ' ' + parameter.getDefault() + ' '
                           + parameter.getDescription());
        }
        return parameters;
    }

    /**
     * Test the game data of the levels of the examples (level-format.md, "Game data of the editor", ADR-0384): the
     * schema of the level properties and of the coin, those of {@link LevelFileExample}; the object kinds of the coin
     * and the runner; the resource roots.
     */
    @Test
    void testLevelGameData()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);

        assertEquals(describe(LevelFileExample.PROPERTIES), describe(registry.getLevels().getProperties()));
        assertEquals(List.of(LevelFileExample.COIN, BombEditor.RUNNER), registry.getLevels().getObjectIds());
        assertEquals(describe(LevelFileExample.COIN_SCHEMA),
                     describe(registry.getLevels().getObjectSchema(LevelFileExample.COIN)));
        assertEquals("speed", registry.getLevels().getObjectSchema(BombEditor.RUNNER).get(0).getName());
        assertEquals(LevelFileExample.ROOT, BombEditor.ROOT);
        assertEquals(List.of(BombEditor.ROOT, BombEditor.EDITOR_ROOT), registry.getRoots());
        assertEquals(List.of(new LevelImport(BombEditor.PLAYER, null, null, null, BombEditor.RUNNER),
                             new LevelImport(BombEditor.COIN_TYPE, null, null, null, BombEditor.COIN)),
                     registry.getLevels().getImports());
    }

    /**
     * Test the drawing of the runs over the view of a level (ADR-0445): registered by the launcher; per runner, its
     * frame at its position (ADR-0450), then a line and a circle as long as its speed (its value, else the default of
     * its schema), the selected runner in its own color, a coin drawing nothing.
     */
    @Test
    void testDrawRuns()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);
        assertEquals(1, registry.getLevels().getDrawings().size());

        final LevelObject slow = new LevelObject(null,
                                                 BombEditor.RUNNER,
                                                 null,
                                                 1.0,
                                                 2.0,
                                                 new JsonReader().read("{\"speed\": 2.0}", "runner").asObject());
        final LevelObject fast = new LevelObject(null, BombEditor.RUNNER, null, 3.0, 1.0, null);
        final LevelObject coin = new LevelObject(null, BombEditor.COIN, null, 5.0, 1.0, null);
        final Level level = new Level(10,
                                      4,
                                      1.0,
                                      List.of(new ObjectLayer("things", List.of(slow, fast, coin), List.of())),
                                      null,
                                      null);
        final List<String> drawn = new ArrayList<>();
        final LevelShown shown = new LevelShown(new ResourceKey("level.json"), new Resources(), level, fast);
        registry.getLevels().getDrawings().get(0).draw(shown, new LevelPen()
        {
            @Override
            public void setColor(int argb)
            {
                drawn.add("color " + Integer.toHexString(argb));
            }

            @Override
            public void line(double x1, double y1, double x2, double y2)
            {
                drawn.add("line " + x1 + " " + y1 + " " + x2 + " " + y2);
            }

            @Override
            public void rectangle(double x, double y, double width, double height)
            {
                drawn.add("rectangle");
            }

            @Override
            public void fillRectangle(double x, double y, double width, double height)
            {
                drawn.add("fill");
            }

            @Override
            public void circle(double x, double y, double radius)
            {
                drawn.add("circle " + x + " " + y + " " + radius);
            }

            @Override
            public void text(String text, double x, double y)
            {
                drawn.add("text");
            }

            @Override
            public void sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror)
            {
                drawn.add("sprite " + sprite.sheet().path() + " " + sprite.animation() + " " + frame + " " + x + " " + y
                          + " " + mirror);
            }

            @Override
            public void tile(ResourceKey tileset, int tile, double x, double y)
            {
                drawn.add("tile " + tileset.path() + " " + tile + " " + x + " " + y);
            }
        });

        final String sprite = "sprite composition/level/runner.json idle 0 ";
        assertEquals(List.of(sprite + "1.0 2.0 false",
                             "color " + Integer.toHexString(BombEditor.RUN_COLOR),
                             "line 1.0 2.0 3.0 2.0",
                             "circle 3.0 2.0 0.25",
                             sprite + "3.0 1.0 false",
                             "color " + Integer.toHexString(BombEditor.SELECTED_RUN_COLOR),
                             "line 3.0 1.0 9.0 1.0",
                             "circle 9.0 1.0 0.25"),
                     drawn);
    }

    /**
     * Test play from a point (ADR-0446): registered by the launcher; a level of the examples read through the resources
     * and the point checked inside it; a point outside refused.
     */
    @Test
    void testPlayFrom()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);
        assertNotNull(registry.getLevels().getPlayFrom());

        final Resources resources = new Resources(new ClassPathProvider(BombEditorTest.class.getClassLoader(),
                                                                        BombEditor.ROOT));
        final ResourceKey key = LevelFileExample.LEVEL;
        final Level level = BombEditor.playFrom(new PlayStart(key, resources, 0.5, 0.0));
        assertTrue(level.width() > 0);
        registry.getLevels().getPlayFrom().play(new PlayStart(key, resources, 0.5, 0.0));
        final PlayStart outside = new PlayStart(key, resources, -1.0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> BombEditor.playFrom(outside));
    }

    /**
     * Test the command {@code import} with the launcher (level-format.md, "Import of Tiled and LDtk"): the start of
     * {@code hills.tmj} a runner, the coins of the platformer's {@code level.tmj} coins, its goal named otherwise than
     * its type left to review (exit code 1); the files written into a folder of the resource root of the examples
     * validated.
     *
     * @param folder The folder holding the copy of the maps under the resource root of the examples.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testImport(@TempDir Path folder) throws IOException
    {
        final Path root = folder.resolve(BombEditor.ROOT);
        for (final String file : List.of("composition/hills/hills.tmj",
                                         "composition/hills/hills.tsj",
                                         "composition/hills/tiles.png",
                                         "tutorial/platformer/levels/level.tmj",
                                         "tutorial/platformer/levels/meadow.tsj",
                                         "tutorial/platformer/images/tiles.png"))
        {
            Files.createDirectories(root.resolve(file).getParent());
            Files.copy(Path.of(EXAMPLES, file), root.resolve(file));
        }
        final Path out = Files.createDirectories(root.resolve("imported"));
        final ByteArrayOutputStream hills = new ByteArrayOutputStream();
        final ByteArrayOutputStream level = new ByteArrayOutputStream();
        final ByteArrayOutputStream check = new ByteArrayOutputStream();

        final int hillsCode = launch(hills, new String[]
        {
            IMPORT, root.resolve("composition/hills/hills.tmj").toString(), out.toString()
        }, new BombEditor());
        final int levelCode = launch(level, new String[]
        {
            IMPORT, root.resolve("tutorial/platformer/levels/level.tmj").toString(), out.toString()
        }, new BombEditor());
        final int checkCode = launch(check, new String[]
        {
            VALIDATE, out.toString()
        }, new BombEditor());

        assertEquals(0, hillsCode, hills.toString(StandardCharsets.UTF_8));
        assertEquals(1, levelCode, level.toString(StandardCharsets.UTF_8));
        assertTrue(level.toString(StandardCharsets.UTF_8).contains("goal \"den\": name = den"), level.toString());
        final String hillsLevel = Files.readString(out.resolve("hills.json"), StandardCharsets.UTF_8);
        assertTrue(hillsLevel.contains("\"id\": \"" + BombEditor.RUNNER + "\""), hillsLevel);
        final String coins = Files.readString(out.resolve("level.json"), StandardCharsets.UTF_8);
        assertEquals(12, coins.split("\"id\": \"" + BombEditor.COIN + "\"", -1).length - 1, coins);
        assertEquals(0, checkCode, check.toString(StandardCharsets.UTF_8));
        assertTrue(check.toString(StandardCharsets.UTF_8).contains("Checked 4 files: 4 validated, 0 with errors"),
                   check.toString(StandardCharsets.UTF_8));
    }

    /**
     * Test every data file of the examples with the launcher: the levels, the tilesets and the sheet of the runner
     * (ADR-0450) validated with the others, none with an error; without the launcher, the levels, the tilesets and the
     * sheet of the runner miss the files they name from the resource root of the examples, and the exits their target
     * levels (ADR-0436).
     */
    @Test
    void testExamplesLevels()
    {
        final ByteArrayOutputStream game = new ByteArrayOutputStream();
        final ByteArrayOutputStream engine = new ByteArrayOutputStream();

        final int code = launch(game,
                                new String[]
                                {
                                    VALIDATE, EXAMPLES
                                },
                                new BombEditor());
        final int without = launch(engine,
                                   new String[]
                                   {
                                       VALIDATE, EXAMPLES
                                   });

        final String text = game.toString(StandardCharsets.UTF_8);
        assertTrue(text.startsWith("Checked "), text);
        assertTrue(text.contains(": 43 validated, 0 with errors"), text);
        assertEquals(0, code, text);
        final String errors = engine.toString(StandardCharsets.UTF_8);
        assertTrue(errors.contains("level" + File.separator + "meadow.json:9:18: MISSING: tilemap/tileset/meadow.json"),
                   errors);
        assertTrue(errors.contains("Target level cannot be read: composition/checkpoint/road.json"), errors);
        assertTrue(errors.contains(": 43 validated, 19 with errors"), errors);
        assertEquals(1, without, errors);
    }

    /**
     * Opens the object file of the game as an edit document, with the formats of the engine and of the game.
     *
     * @param folder The folder of the game files.
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private static EditDocument open(Path folder) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);
        return EditDocument.open(Files.readAllBytes(folder.resolve(ObjectDefinitionExample.SOURCE)),
                                 new ResourceKey(ObjectDefinitionExample.SOURCE),
                                 registry.getEditFormat("lionengine.object"),
                                 new Resources(new FileProvider(folder.toFile())));
    }

    /**
     * Test a journal applied to the object file of the game: the group is checked by the trait of the game, the file
     * is written back in place, and the changed file validates.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testApply(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final Journal journal = new Journal();
        journal.apply(open(folder), new OperationGroup(List.of(Operation.replace(STEPS, 5L))));
        final Path file = folder.resolve("journal/bomb.journal.json");
        Files.createDirectories(file.getParent());
        Files.write(file, journal.toBytes());
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    APPLY, file.toString(), folder.toString()
                                },
                                new BombEditor());

        assertEquals("Applied 1 of 1 groups to 1 files.", out.toString(StandardCharsets.UTF_8).trim());
        assertEquals(0, code);
        assertEquals(5, open(folder).getRoot().get("traits").asObject().get("example:fuse").asObject().get("steps")
                                    .asInt());
        final ByteArrayOutputStream check = new ByteArrayOutputStream();
        assertEquals(0,
                     launch(check,
                            new String[]
                            {
                                VALIDATE, folder.resolve("objects").toString()
                            },
                            new BombEditor()));
    }

    /**
     * Test a group the trait of the game refuses: reported with its field, the file left as it was, exit code 1.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testApplyRefused(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final byte[] before = Files.readAllBytes(folder.resolve(ObjectDefinitionExample.SOURCE));
        final String text = """
            {"format": "lionengine.journal", "version": 1, "groups": [
              {"document": "%s", "revision": 0, "base": "%s",
               "operations": [{"op": "replace", "path": "%s", "value": 0}]}
            ]}
            """.formatted(ObjectDefinitionExample.SOURCE, open(folder).getHash(), STEPS);
        final Path file = folder.resolve("journal/bomb.journal.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    APPLY, file.toString(), folder.toString()
                                },
                                new BombEditor());

        final String lines = out.toString(StandardCharsets.UTF_8);
        assertTrue(lines.contains(":group 0: refused (document " + ObjectDefinitionExample.SOURCE + ", "), lines);
        assertTrue(lines.contains("steps"), lines);
        assertTrue(lines.contains("Applied 0 of 1 groups to 0 files."), lines);
        assertEquals(1, code);
        assertArrayEquals(before, Files.readAllBytes(folder.resolve(ObjectDefinitionExample.SOURCE)));
    }

    /**
     * Test the files of the format of the game: named, sorted and drawn as the game says.
     */
    @Test
    void testFormatOfTheGame()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BombEditor().register(registry);

        final FormatData formats = registry.getFormatData();

        assertEquals("Best scores", formats.getLabel(BombEditor.SCORES));
        assertEquals(FormatKind.DATA, formats.getKind(BombEditor.SCORES));
        assertEquals(BombEditor.SCORES_ICON, formats.getIcon(BombEditor.SCORES).find(null));
    }
}
