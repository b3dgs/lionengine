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

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * The editor launcher of a game: the bombs of {@link ObjectDefinitionExample}, lit by the action {@link #LIGHT}
 * (REQ-EDIT-012, REQ-EDIT-010, ADR-0334 decision 5, editor-command-line.md).
 *
 * <p>
 * A game extends the editor by explicit registration: its launcher is a {@code main} of one line that gives the
 * {@link EngineExtension}, then the extension of the game, to {@link EditorLauncher#run(String[], EditorExtension...)}.
 * The extension of the game calls the registration code of the game
 * ({@link ObjectDefinitionExample#register(com.b3dgs.lionengine.ecs.TraitFactoryRegistry,
 * com.b3dgs.lionengine.ecs.TraitStorage, com.b3dgs.lionengine.ecs.TraitStorage)}), with the trait storages of the world
 * of the editor, and gives the actions the game declares ({@link #ACTIONS}). The command line then checks the object
 * definition files of the game, which name its trait ids {@value ObjectDefinitionExample#FUSE_ID} and
 * {@value ObjectDefinitionExample#SPOT_ID}, and its bindings files ({@link #BINDINGS}), which bind its actions, and
 * applies an operation journal to them ({@code apply}), each group checked by the same readers; without this
 * launcher, the engine reports their ids and actions as unknown. A game whose files name others (the image of a
 * sprite sheet) gives its resource root too ({@link EditorRegistry#addRoot(String)}).
 * </p>
 *
 * <pre>
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor validate &lt;folder&gt;
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor apply &lt;journal&gt; &lt;folder&gt;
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
    /** The bindings file of the game, as it would be stored under {@code resources}. */
    public static final String BINDINGS = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {
            "light": ["KEY_SPACE", "GAMEPAD_A"]
          }
        }""";

    /**
     * Runs a command of the editor with the extension of the game, then exits with its code.
     *
     * @param args The command ({@code schema}, {@code validate}, {@code apply} or {@code help}), then its arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        EditorLauncher.run(args, new EngineExtension(), new BombEditor());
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
        for (final Action action : ACTIONS)
        {
            registry.addAction(action);
        }
    }
}
