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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.util.List;

import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * A level of a game run headless by the command {@code playtest} of the editor, with an input script (playtest-bots.md,
 * REQ-EDIT-013, ADR-0420).
 *
 * <p>
 * The game gives the editor its actions and its playtest hook in its launcher: here a runner on the meadow of the
 * examples ({@link MeadowRunner}), who runs right while {@value #RUN_RIGHT} is held, jumps on {@value #JUMP}, falls in
 * a gap and wins at the exit rectangle of the level. Then
 * {@code playtest <script> --report <file> <folder>} runs the level at the fixed step with the timeline of the script,
 * checks its expectations on the probes of the hook ({@code x}, {@code y}, {@code grounded}, {@code state}, the event
 * {@code jump} and the editor's {@code ended}), writes the report and the pictures of the steps asked, and exits with
 * {@code 0} when every expectation passed, {@code 1} when one failed or the script is invalid, {@code 2} on a usage,
 * input or output error. The same script gives the same report.
 * </p>
 *
 * <p>
 * The agent server of the same launcher ({@code serve <folder>}) gives the tools {@code playtest_probes} and
 * {@code playtest} (ADR-0421): an agent changes the level with {@code apply}, runs a script on the level as edited,
 * sees it fail, then undoes or saves.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlaytestExample
{
    /** Path of the script that reaches the exit, in the project folder. */
    public static final String EXIT_SCRIPT = "playtest/meadow-exit.json";
    /** Path of the script that forgets to jump, in the project folder. */
    public static final String GAP_SCRIPT = "playtest/meadow-gap.json";
    /** The action that runs right. */
    public static final String RUN_RIGHT = "runRight";
    /** The action that runs left. */
    public static final String RUN_LEFT = "runLeft";
    /** The action that jumps. */
    public static final String JUMP = "jump";
    /** The width of the logical frame: the 8 meters of the meadow at 32 pixels per meter. */
    public static final int WIDTH = 256;
    /** The height of the logical frame: its 3 meters. */
    public static final int HEIGHT = 96;
    /** Path of the script of the second game, at {@value #RATE_50} steps per second, in the project folder. */
    public static final String EXIT_SCRIPT_50 = "playtest/meadow-exit-50.json";
    /** The update rate of the second game, in steps per second (reference-checks.md, ADR-0432). */
    public static final int RATE_50 = 50;
    /** The command of the editor. */
    private static final String COMMAND = "playtest";
    /** The option of the report file. */
    private static final String REPORT = "--report";
    /** The actions of the game, ids 1 to 3. */
    public static final List<Action> ACTIONS = List.of(MeadowRunner.RUN_LEFT_ACTION,
                                                       MeadowRunner.RUN_RIGHT_ACTION,
                                                       MeadowRunner.JUMP_ACTION);

    /**
     * Private constructor.
     */
    private PlaytestExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs a playtest script of a project and writes its report.
     *
     * @param script The script, a data file of the project.
     * @param report The report file; the pictures of the script are written next to it.
     * @param folder The project folder, holding the script, the level it names and its files.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code of the command.
     */
    public static int run(File script, File report, File folder, PrintStream out, PrintStream err)
    {
        // #region playtest
        final String[] args =
        {
            COMMAND, script.getPath(), REPORT, report.getPath(), folder.getPath()
        };
        return EditorLauncher.launch(args, out, err, new EngineExtension(), PlaytestExample::register);
        // #endregion playtest
    }

    /**
     * Runs a playtest script of the second game, whose loop runs at {@value #RATE_50} steps per second: its hook
     * declares the rate, a step of the script is one of its steps, and the report gives the rate
     * (reference-checks.md, REQ-EDIT-013, ADR-0432).
     *
     * @param script The script, a data file of the project.
     * @param report The report file; the pictures of the script are written next to it.
     * @param folder The project folder, holding the script, the level it names and its files.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code of the command.
     */
    public static int runAt50(File script, File report, File folder, PrintStream out, PrintStream err)
    {
        // #region playtest-rate
        final String[] args =
        {
            COMMAND, script.getPath(), REPORT, report.getPath(), folder.getPath()
        };
        return EditorLauncher.launch(args,
                                     out,
                                     err,
                                     new EngineExtension(),
                                     registry -> register(registry, new MeadowRunner(RATE_50)));
        // #endregion playtest-rate
    }

    /**
     * Serves a project to an agent, the playtest tools on the hook of the game.
     *
     * @param folder The project folder.
     * @param in The standard input, the requests of the agent.
     * @param out The standard output, the answers.
     * @param err The standard error.
     * @return The exit code of the command.
     */
    public static int serve(File folder, InputStream in, PrintStream out, PrintStream err)
    {
        // #region playtest-server
        final String[] args =
        {
            "serve", folder.getPath()
        };
        return EditorLauncher.launch(args, in, out, err, new EngineExtension(), PlaytestExample::register);
        // #endregion playtest-server
    }

    /**
     * Gives the editor the data of the game: its level objects, actions, frame and playtest hook.
     *
     * @param registry The registry of the editor.
     */
    static void register(EditorRegistry registry)
    {
        register(registry, new MeadowRunner());
    }

    /**
     * Gives the editor the data of the game, with the hook of a game.
     *
     * @param registry The registry of the editor.
     * @param game The playtest hook of the game.
     */
    static void register(EditorRegistry registry, MeadowRunner game)
    {
        LevelPreviewData.register(registry);
        for (final Action action : ACTIONS)
        {
            registry.addAction(action);
        }
        registry.setLogicalFrame(WIDTH, HEIGHT);
        registry.setPlaytest(game);
    }

    /**
     * Creates a digital action.
     *
     * @param id The id.
     * @param name The name.
     * @return The action.
     */
    static Action digital(int id, String name)
    {
        return new Action(id, name, ActionKind.DIGITAL);
    }
}
