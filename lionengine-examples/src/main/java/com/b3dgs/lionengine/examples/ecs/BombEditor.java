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

import javax.swing.JLabel;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.swing.CustomInspector;
import com.b3dgs.lionengine.editor.swing.SwingLauncher;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The editor launcher of a game: the bombs of {@link ObjectDefinitionExample}, lit by the action {@link #LIGHT}
 * (REQ-EDIT-012, REQ-EDIT-010, ADR-0334 decision 5, ADR-0367, editor-command-line.md, desktop-editor.md).
 *
 * <p>
 * A game extends the editor by explicit registration: its launcher is a {@code main} of one line that gives the
 * {@link EngineExtension}, then the extension of the game, to
 * {@link SwingLauncher#run(String[], Map, EditorExtension...)}, which opens the window of the desktop editor when
 * given no argument or only folders, and runs a command of the command line otherwise.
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
 * sprite lets the user choose one in the tab. A game that wants its own component in the
 * inspector registers the name of an inspector ({@link #INSPECTOR}, for its bindings file) and gives the Swing
 * component of that name to the launcher ({@link #getInspectors()}).
 * </p>
 *
 * <pre>
 * java -cp &lt;class path&gt; com.b3dgs.lionengine.examples.ecs.BombEditor &lt;folder&gt;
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
    /** The scale of the game, in logical pixels per meter of its camera at zoom 1: a tile of 16 pixels is a meter. */
    public static final double PIXELS_PER_METER = 16.0;
    /** The object file of the editor examples the game draws with a sprite, in their project folder. */
    public static final String SPRITE_OBJECT = "objects/hero.json";
    /** The sprite sheet file of {@link #SPRITE_OBJECT}, in the same project folder. */
    public static final String SPRITE_SHEET = "hero.json";
    /** The animation of {@link #SPRITE_SHEET} that {@link #SPRITE_OBJECT} is drawn with. */
    public static final String SPRITE_ANIMATION = "walk";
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

    /**
     * Opens the window of the editor on the folders of the game, or runs a command of the editor with the extension of
     * the game, then exits with its code.
     *
     * @param args The folders of a project (none opens the window), or the command ({@code schema}, {@code validate},
     *            {@code apply} or {@code help}) and its arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        SwingLauncher.run(args, getInspectors(), new EngineExtension(), new BombEditor());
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
        registry.addInspector(registry.getSchema("lionengine.bindings"), INSPECTOR);
        registry.setPixelsPerMeter(PIXELS_PER_METER);
        registry.addObjectSprite(new ResourceKey(SPRITE_OBJECT),
                                 new ResourceKey(SPRITE_SHEET),
                                 SPRITE_ANIMATION);
    }
}
