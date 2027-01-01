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

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.swing.JLabel;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.composition.level.LevelObjectKind;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.FileIcon;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.LevelData;
import com.b3dgs.lionengine.editor.LevelDrawing;
import com.b3dgs.lionengine.editor.LevelImport;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.PlayFrom;
import com.b3dgs.lionengine.editor.PlayStart;
import com.b3dgs.lionengine.editor.swing.CustomInspector;
import com.b3dgs.lionengine.editor.swing.GameToolFactory;
import com.b3dgs.lionengine.editor.swing.SwingLauncher;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The editor launcher of a game: the bombs of {@link ObjectDefinitionExample}, lit by the action {@link #LIGHT}
 * (REQ-EDIT-012, REQ-EDIT-010, ADR-0334 decision 5, ADR-0367, editor-command-line.md, desktop-editor.md).
 *
 * <p>
 * A game extends the editor by explicit registration: its launcher is a {@code main} of one line that gives the
 * extension of the game, registered after that of the engine, to
 * {@link SwingLauncher#run(String[], Map, List, EditorExtension...)}, which opens the window of the desktop editor
 * when given no argument or only folders, and runs a command of the command line otherwise.
 * The extension of the game calls the registration code of the game
 * ({@link ObjectDefinitionExample#register(com.b3dgs.lionengine.ecs.TraitFactoryRegistry,
 * com.b3dgs.lionengine.ecs.TraitStorage, com.b3dgs.lionengine.ecs.TraitStorage)}), with the trait storages of the world
 * of the editor, and gives the actions the game declares ({@link #ACTIONS}). The command line then checks the object
 * definition files of the game, which name its trait ids {@value ObjectDefinitionExample#FUSE_ID} and
 * {@value ObjectDefinitionExample#SPOT_ID}, and its bindings files ({@link #BINDINGS}), which bind its actions, and
 * applies an operation journal to them ({@code apply}), each group checked by the same readers; without this
 * launcher, the engine reports their ids and actions as unknown. A game whose files name others (the image of a
 * sprite sheet) gives its resource root too ({@link EditorRegistry#addRoot(String)}). A game that draws its objects
 * with a sprite gives the scale of its camera, the logical pixels per meter
 * ({@link EditorRegistry#setPixelsPerMeter(double)}, {@link #PIXELS_PER_METER}), and, for an object file, the sheet
 * file and the animation it is drawn with
 * ({@link EditorRegistry#addObjectSprite(ResourceKey, ResourceKey, String)}, {@link #SPRITE_OBJECT}): the object tab
 * of the editor then shows the object over its sprite, its shapes at the scale of the game. A game that gives no
 * sprite lets the user choose one in the tab. A game with levels of the engine format ({@code lionengine.level}) gives
 * the game data of its levels (level-format.md, "Game data of the editor", ADR-0384): the resource root its levels name
 * their tileset and object files from ({@link #ROOT}, beside {@link #EDITOR_ROOT}, the project of the editor examples,
 * whose sheet names its image beside it), the schema of its level properties ({@link LevelData#setProperties(Schema)},
 * {@link #getLevelProperties()}) and the registry of its object kinds with the schemas of their values
 * ({@link LevelData#setObjects(Registry)}, {@link #getLevelObjects()}: {@value #COIN} and {@value #RUNNER}): the
 * command {@code validate} and the edit documents then check every level of the examples, a wrong value at its line,
 * without calling a factory of the game. Its import table ({@link LevelData#addImport(LevelImport)}, level-format.md,
 * "Import of Tiled and LDtk") gives the objects of its Tiled maps their object kinds: the {@value #PLAYER} of
 * {@code composition/hills/hills.tmj} becomes a runner, each {@value #COIN_TYPE} of
 * {@code tutorial/platformer/levels/level.tmj} a coin; the command {@code import} then writes their levels, the other
 * objects shapes. The schemas are those the examples {@code examples.level.LevelFileExample} and
 * {@code examples.composition.LevelSceneExample} read their levels with, declared here again since a package of the
 * examples uses only itself and its ancestors (ADR-0037). A game that wants its own component in the inspector
 * registers the name of an inspector ({@link #INSPECTOR}, for its bindings file) and gives the Swing component of that
 * name to the launcher ({@link #getInspectors()}). A game shows over the view of a level what its objects do, drawn
 * from its own rules ({@link #drawRuns(LevelShown, LevelPen)}, given by {@link LevelData#addDrawing(LevelDrawing)},
 * ADR-0445, ADR-0449: each runner drawn with the frame of its sheet, {@link #RUNNER_SPRITE}, ADR-0450), and starts a
 * play from a point of a level ({@link #playFrom(PlayStart)}, given by {@link LevelData#setPlayFrom(PlayFrom)},
 * ADR-0446). A game with a format of its own ({@value #SCORES}) tells the kind and the name of its files, and the
 * picture the project panel shows them with ({@link com.b3dgs.lionengine.editor.FormatData}, ADR-0630). A game that
 * edits its levels its own way gives its tools to the launcher ({@link #getTools()}, {@link CoinTool}, ADR-0631),
 * with the ready ones of the editor ({@link GroundTools}, ADR-0638).
 * </p>
 *
 * <pre>
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor &lt;folder&gt;
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor validate &lt;folder&gt;
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor apply &lt;journal&gt; &lt;folder&gt;
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor import &lt;map&gt; &lt;folder&gt;
 * </pre>
 *
 * @since 11.0.0
 */
public final class BombEditor implements EditorExtension
{
    /** The action that lights the fuses. */
    public static final Action LIGHT = new Action(0, "light", ActionKind.DIGITAL);
    /** The actions the game declares. */
    public static final List<Action> ACTIONS = List.of(LIGHT);
    /**
     * The scale of the game, in logical pixels per meter of its camera at zoom 1: a tile of 16 pixels is a meter, as
     * the cells of the hills level ({@code composition/level/hills.json}) and the sprite of the hero are drawn
     * (level-format.md, "Level view"). A launcher gives one scale to its whole project, and 32 would draw the hills and
     * the hero twice as large as their game does. The 32-pixel cells of the meadow files of the examples
     * ({@code level/meadow.json}) then span two cells of the grid of the level tab here; their own tests and
     * {@code LevelPreviewExample} give the scale 32.
     */
    public static final double PIXELS_PER_METER = 16.0;
    /** The object file of the editor examples the game draws with a sprite, in their project folder. */
    public static final String SPRITE_OBJECT = "objects/hero.json";
    /** The sprite sheet file of {@link #SPRITE_OBJECT}, in the same project folder. */
    public static final String SPRITE_SHEET = "hero.json";
    /** The animation of {@link #SPRITE_SHEET} that {@link #SPRITE_OBJECT} is drawn with. */
    public static final String SPRITE_ANIMATION = "walk";
    /** The resource root of the examples, the one their levels and tilesets name their files from. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** The resource root of the project of the editor examples, its files named from it. */
    public static final String EDITOR_ROOT = ROOT + "/editor";
    /** The registry id of the coin of the level of {@code examples.level.LevelFileExample}. */
    public static final String COIN = "examples:coin";
    /** The registry id of the runner of the level of {@code examples.composition.LevelSceneExample}. */
    public static final String RUNNER = "examples:runner";
    /** The Tiled type of the start of {@code composition/hills/hills.tmj}, imported as a {@value #RUNNER}. */
    public static final String PLAYER = "player";
    /** The Tiled type of a coin of {@code tutorial/platformer/levels/level.tmj}, imported as a {@value #COIN}. */
    public static final String COIN_TYPE = "coin";
    /** The color of the run of a runner drawn over the view of a level: opaque yellow, {@code 0xAARRGGBB}. */
    public static final int RUN_COLOR = 0xFFFFD000;
    /** The color of the run of the selected runner: opaque red, {@code 0xAARRGGBB}. */
    public static final int SELECTED_RUN_COLOR = 0xFFFF3030;
    /** The radius of the circle at the end of a run, in meters. */
    public static final double RUN_END = 0.25;
    /**
     * The frame a runner is drawn with over the view of a level (ADR-0450): the animation {@code idle} of the sheet
     * {@code composition/level/runner.json}, beside the level of the runners, its one frame the hero of
     * {@code composition/hills/hero.png} with its pivot at the middle of its feet, as a runner stands.
     */
    public static final ObjectSprite RUNNER_SPRITE = Sprites.RUNNER;
    /** A format of the game's own: the project panel shows its files with the data, named and drawn by the game. */
    public static final String SCORES = "bomb.scores";
    /** The picture of the files of {@link #SCORES} in the project panel: the first cell of the sheet of the hero. */
    public static final FileIcon SCORES_ICON = new FileIcon(new ResourceKey(SPRITE_SHEET), null, 0);
    /** The name of the inspector of the bindings file of the game, bound to its Swing component. */
    public static final String INSPECTOR = "bomb:bindings";
    /** The bindings file of the game, as it would be stored under {@code resources}. */
    public static final String BINDINGS = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {
            "light": ["KEY_SPACE", "GAMEPAD_A"]
          }
        }""";

    /** The default time to finish a level, in seconds. */
    private static final int TIME_LIMIT = 120;
    /** The default speed of a runner, in meters per second. */
    private static final double RUNNER_SPEED = 6.0;
    /** The parameter of the speed of a runner. */
    private static final String SPEED = "speed";
    /**
     * The schema of the values of a runner: the one {@code examples.composition.LevelSceneExample} registers, its
     * speed in meters per second.
     */
    private static final Schema RUNNER_SCHEMA = new Schema();

    static
    {
        RUNNER_SCHEMA.real(SPEED)
                     .description("Speed of the run to the right.")
                     .unit(Unit.METERS_PER_SECOND)
                     .min(0.0)
                     .defaultValue(Double.valueOf(RUNNER_SPEED));
        RUNNER_SCHEMA.close();
    }

    /**
     * Returns the schema of the level properties of the examples, a new one at each call: the time to finish a level,
     * as {@code examples.level.LevelFileExample} reads it.
     *
     * @return The schema, open.
     */
    public static Schema getLevelProperties()
    {
        final Schema properties = new Schema();
        properties.integer("timeLimit")
                  .description("Time to finish the level.")
                  .unit(Unit.SECONDS)
                  .min(1)
                  .defaultValue(Integer.valueOf(TIME_LIMIT));
        return properties;
    }

    /**
     * Opens the window of the editor on the folders of the game, or runs a command of the editor with the extension of
     * the game, then exits with its code.
     *
     * @param args The folders of a project (none opens the window), or the command ({@code schema}, {@code validate},
     *            {@code apply}, {@code import} or {@code help}) and its arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        SwingLauncher.run(args, getInspectors(), getTools(), new BombEditor());
    }

    /**
     * Draws over the view of a level what each runner does in one second, from the game's own rule (ADR-0445): the
     * runner with its frame ({@link #RUNNER_SPRITE}, ADR-0450, its sheet read with the resources of the level), then a
     * line from its position to the right, as long as its speed, ended by a circle; the selected runner in
     * {@link #SELECTED_RUN_COLOR}, the others in {@link #RUN_COLOR}. Given to the registry by
     * {@link LevelData#addDrawing(LevelDrawing)}.
     *
     * @param shown The level shown, with the selected object (its key unused: the runners are in the level).
     * @param pen The pen, in meters of the level, Y up.
     */
    public static void drawRuns(LevelShown shown, LevelPen pen)
    {
        final LevelObject selected = shown.selected();
        for (final ObjectLayer objects : shown.level().getObjectLayers())
        {
            drawRuns(objects, selected, pen);
        }
    }

    /**
     * Draws the run of each runner of an object layer.
     *
     * @param objects The object layer.
     * @param selected The selected object, {@code null} if none.
     * @param pen The pen, in meters of the level, Y up.
     */
    private static void drawRuns(ObjectLayer objects, LevelObject selected, LevelPen pen)
    {
        for (final LevelObject object : objects.objects())
        {
            if (RUNNER.equals(object.id()))
            {
                final double speed = object.values().has(SPEED) ? object.values().get(SPEED).asDouble() : RUNNER_SPEED;
                pen.sprite(RUNNER_SPRITE, 0, object.x(), object.y(), false);
                pen.setColor(object == selected ? SELECTED_RUN_COLOR : RUN_COLOR);
                pen.line(object.x(), object.y(), object.x() + speed, object.y());
                pen.circle(object.x() + speed, object.y(), RUN_END);
            }
        }
    }

    /**
     * Starts a play at a point of a level, as the window asks it from {@code Game > Play from cursor} (ADR-0446): the
     * level read through the resources given, as edited, and the point checked inside it. The examples have no play
     * window: a game builds its play scene at the point here, in a window and on a thread of its own, and returns.
     * Given to the registry by {@link LevelData#setPlayFrom(PlayFrom)}.
     *
     * @param start The level, its resources and the point, in meters (never {@code null}).
     * @return The level read, ready to be played from the point.
     * @throws IllegalArgumentException If the point is outside the level: the window shows the message.
     * @throws com.b3dgs.lionengine.DefinitionException If the level is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the level cannot be read.
     */
    public static Level playFrom(PlayStart start)
    {
        final Level level = BombLevels.load(start.resources(), start.level());
        final boolean insideX = start.x() >= 0.0 && start.x() < level.width() * level.tileSize();
        if (!insideX || start.y() < 0.0 || start.y() >= level.height() * level.tileSize())
        {
            throw new IllegalArgumentException("Start outside the level: " + start.x() + ", " + start.y());
        }
        return level;
    }

    /**
     * Returns the Swing components of the inspectors the game registers, by name.
     *
     * @return The component of the bindings file, a label naming the file the inspector shows.
     */
    public static Map<String, CustomInspector> getInspectors()
    {
        return Map.of(INSPECTOR, (model, row) -> new JLabel("Bindings of " + model.getFile().getName()));
    }

    /**
     * Returns what creates the tools of the game in the level tab, in the order of their toggles: its own, then the
     * ready ones of the editor ({@link GroundTools}).
     *
     * @return The tool that puts coins, the ground brush, the decorations and the move of both.
     */
    public static List<GameToolFactory> getTools()
    {
        return Stream.concat(Stream.of(CoinTool.FACTORY), GroundTools.create().stream()).toList();
    }

    /**
     * Returns the object kinds of the levels of the examples, for the editor: their ids and the schemas of their
     * values. The editor never calls their factories.
     *
     * @return The registry of {@value #COIN} and {@value #RUNNER}, a new one at each call.
     */
    public static Registry<LevelObjectKind> getLevelObjects()
    {
        final Schema coin = new Schema();
        coin.integer("points").description("Points given when taken.").min(1).defaultValue(Integer.valueOf(1));
        final Registry<LevelObjectKind> kinds = new Registry<>();
        kinds.register(COIN, coin, BombEditor::notBuilt);
        kinds.register(RUNNER, RUNNER_SCHEMA, BombEditor::notBuilt);
        return kinds;
    }

    /**
     * The factory of the object kinds given to the editor, which reads their schemas and never builds them.
     *
     * @param values The values of an object.
     * @return Never.
     * @throws UnsupportedOperationException Always.
     */
    private static LevelObjectKind notBuilt(Configuration values)
    {
        throw new UnsupportedOperationException("The editor reads the schemas of the object kinds only");
    }

    /**
     * Creates the extension of the game.
     */
    public BombEditor()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        final World world = registry.getWorld();
        ObjectDefinitionExample.register(registry.getTraits(),
                                         world.register(TraitExample.FUSE),
                                         world.register(ObjectDefinitionExample.SPOT));
        registry.addActions(ACTIONS);
        registry.addInspector(registry.getSchema("lionengine.bindings"), INSPECTOR);
        registry.setPixelsPerMeter(PIXELS_PER_METER);
        registry.addObjectSprite(new ResourceKey(SPRITE_OBJECT),
                                 new ResourceKey(SPRITE_SHEET),
                                 SPRITE_ANIMATION);
        registry.getFormatData().describe(SCORES, FormatKind.DATA, "Best scores");
        registry.getFormatData().setIcon(SCORES, root -> SCORES_ICON);
        registry.addRoot(ROOT);
        registry.addRoot(EDITOR_ROOT);
        registry.getLevels().setProperties(getLevelProperties());
        registry.getLevels().setObjects(getLevelObjects());
        registry.getLevels().addImport(new LevelImport(PLAYER, null, null, null, RUNNER));
        registry.getLevels().addImport(new LevelImport(COIN_TYPE, null, null, null, COIN));
        registry.getLevels().addDrawing(BombEditor::drawRuns);
        registry.getLevels().setPlayFrom(BombEditor::playFrom);
    }

    /**
     * The sprites the game draws its objects with over the view of a level.
     */
    private static final class Sprites
    {
        /** The sprite of a runner. */
        static final ObjectSprite RUNNER = new ObjectSprite(new ResourceKey("composition/level/runner.json"), "idle");

        /**
         * Private constructor.
         */
        private Sprites()
        {
            throw new UnsupportedOperationException();
        }
    }
}
