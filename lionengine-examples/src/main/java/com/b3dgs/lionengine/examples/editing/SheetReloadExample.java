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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.SheetReloader;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * A sprite sheet file changed between two steps of a running game by its in-game editor (REQ-EDIT-004, ADR-0335,
 * ADR-0349).
 *
 * <p>
 * The game loads the sheet {@link #HERO} (its text is {@link #HERO_FILE}, its image of 64 by 32 pixels is given by the
 * caller) and plays its walk on an {@link AnimatedSprite}, which the game tells to a {@link SheetReloader}
 * ({@link SheetReloader#add}). The walk changes frame every {@value #FRAME_SECONDS} seconds, about every six steps. At
 * step {@value #CHANGE_STEP} the editor posts a group that gives the walk a frame duration of {@value #SLOW} seconds,
 * as a widget would: the group is applied at the start of the next iteration, before any step, the sheet reader checks
 * the new file, and the reloader gives the new animation to the sheet and to the sprite, which keeps its frame and the
 * time spent in it and follows the new duration from that step: it stays on its frame. Nothing is allocated by the
 * updates of the animation.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetReloadExample
{
    /** Key of the sheet file. */
    public static final ResourceKey HERO = new ResourceKey("sheets/hero.json");
    /** Key of the image of the sheet, 64 by 32 pixels: eight cells of 16 pixels. */
    public static final ResourceKey IMAGE = new ResourceKey("sprites/hero.png");
    /** The sheet file of the game. */
    public static final String HERO_FILE = """
        {
          "format": "lionengine.sheet",
          "version": 1,
          "image": "sprites/hero.png",
          "cellWidth": 16,
          "cellHeight": 16,
          "animations": {
            "walk": {"frames": [0, 1, 2, 3], "frameDuration": 0.1, "loop": "loop"}
          }
        }
        """;
    /** Duration of a frame of the walk in the file, in seconds. */
    public static final double FRAME_SECONDS = 0.1;
    /** Duration of a frame of the walk after the change, in seconds. */
    public static final double SLOW = 100.0;
    /** Step in which the editor posts the change, from 1. */
    public static final int CHANGE_STEP = 20;
    /** Steps run. */
    public static final int STEPS = 40;
    /** Name of the walk animation. */
    static final String WALK = "walk";
    /** Pointer of the duration of a frame of the walk. */
    static final String DURATION = "/animations/walk/frameDuration";

    /**
     * Private constructor.
     */
    private SheetReloadExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game with its editor for {@value #STEPS} steps, the change posted in step {@value #CHANGE_STEP}, then
     * closes the editor.
     *
     * @param resources The resources of the game: {@link #HERO} with the text {@link #HERO_FILE}, and {@link #IMAGE}
     *            (read only, never written).
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Result run(Resources resources, TextureStore textures, ResourceProvider storage, Log log)
    {
        final SheetReloadGame game = new SheetReloadGame(resources, textures);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.getClock(), log, game, game);
        final EditFormat format = new EditFormat(SheetLoader.FORMAT,
                                                 SheetLoader.getSchema(),
                                                 (root, res, key) -> Sheets.check(res, key, textures));
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 loop.getInbox(),
                                                 resources,
                                                 List.of(format),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(SheetLoader.FORMAT, game.getReloader());
        game.setEditor(editor);
        loop.iterate();
        while (game.getSteps() < STEPS)
        {
            game.getClock().advance(LoopConfig.DEFAULT.stepNanos());
            loop.iterate();
        }
        editor.close();
        game.close();
        return new Result(game.getSwitchesBefore(),
                          game.getSwitchesAfter(),
                          game.getSpriteDuration(),
                          game.getSheetDuration());
    }

    /**
     * Sheet groups of the example.
     */
    static final class Sheets
    {
        /**
         * Creates a group over the resources of the game.
         *
         * @param resources The resources of the game.
         * @param textures The textures of the render backend.
         * @return The group, released by its owner.
         */
        static SheetGroup create(Resources resources, TextureStore textures)
        {
            return new SheetGroup(new ImageCache(resources, textures));
        }

        /**
         * The check of the sheet files of the editor: the engine reader, on a group released at once.
         *
         * @param resources The resources serving the content to check.
         * @param key The key of the file.
         * @param textures The textures of the render backend.
         */
        static void check(Resources resources, ResourceKey key, TextureStore textures)
        {
            final SheetGroup group = create(resources, textures);
            try
            {
                new SheetLoader(resources).load(group, key);
            }
            finally
            {
                group.release();
            }
        }

        /**
         * Private constructor.
         */
        private Sheets()
        {
            throw new UnsupportedOperationException();
        }
    }

    /**
     * What the game saw.
     *
     * @param switchesBefore The changes of frame of the sprite up to the step of the change.
     * @param switchesAfter The changes of frame of the sprite after it.
     * @param spriteDuration The duration of the first frame of the animation the sprite plays at the end, in seconds.
     * @param sheetDuration The duration of the first frame of the walk of the sheet at the end, in seconds.
     * @since 11.0.0
     */
    public record Result(int switchesBefore, int switchesAfter, double spriteDuration, double sheetDuration)
    {
        // Value type of the example.
    }
}
