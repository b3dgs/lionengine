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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The second part of {@link LiveEditExample}: an object selected by the pointer and a trait parameter changed in the
 * interface of the editor, in a headless loop (REQ-EDIT-004, ADR-0335 decision 3, ADR-0354).
 *
 * <p>
 * One iteration of the loop is one step; the game fills the input of the editor as a mouse would: a click on the crate
 * selects it (step {@value #SELECT_STEP}), a click on the button of its movable trait opens the page of its
 * parameters, a click on the {@code +} part of the stepper of {@code maxSpeed} posts its change by one step of
 * {@value #SPEED_STEP} m/s, applied to the document at the start of the next iteration and to the crate at the next
 * flush of the world; the editor opened in pause, so the world steps only after a click on the step button of the
 * controls bar.
 * </p>
 */
final class PointerEdit
{
    /** Steps run. */
    static final int STEPS = 14;
    /** Step of the click on the crate. */
    static final int SELECT_STEP = 2;
    /** Step of the click of the step button, released one step later. */
    static final int STEP_BUTTON_STEP = 8;
    /** The step of a real stepper without declared step, in m/s. */
    static final double SPEED_STEP = 0.1;

    /**
     * Private constructor.
     */
    private PointerEdit()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game with its editor open, the crate selected and its maximum speed changed by the pointer.
     *
     * @param cache The image cache of the game, holding the font image of {@link LiveEditExample#FONT_IMAGE}.
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    static LiveEditExample.Selection run(ImageCache cache, TextureStore textures, ResourceProvider storage, Log log)
    {
        final PointerCrate crate = new PointerCrate();
        final PointerGame game = new PointerGame(crate);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.getClock(), log, game, game);
        final LiveEditor editor = new LiveEditor(loop.getInbox(),
                                                 crate.getResources(),
                                                 List.of(crate.format()),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(ObjectDefinition.FORMAT, crate.reloader(LiveEditExample.CRATE));
        final Font font = Font.create(cache);
        editor.openInterface(font.getTheme(),
                             cache,
                             textures,
                             game.getObjects(),
                             LiveFrontEnd.MOUSE,
                             PointerGame.WIDTH,
                             PointerGame.HEIGHT);
        game.setEditor(editor);
        loop.iterate();
        while (game.getSteps() < STEPS)
        {
            game.getClock().advance(LoopConfig.DEFAULT.stepNanos());
            loop.iterate();
        }
        final ResourceKey shown = editor.getShownFile();
        final String document = new String(editor.getDocument(LiveEditExample.CRATE).toBytes(),
                                           StandardCharsets.UTF_8);
        editor.close();
        font.release();
        return new LiveEditExample.Selection(shown,
                                             game.getPausedSpeed(),
                                             crate.getMaxSpeed(),
                                             game.getDrawn(),
                                             document);
    }

    /**
     * The resources of the crate.
     */
    static final class Files
    {
        /**
         * Returns the resources serving the definition file of the crate.
         *
         * @param bytes The bytes of the file.
         * @return The resources, read only.
         */
        static Resources resources(byte[] bytes)
        {
            final StreamProvider provider = new StreamProvider();
            provider.register(LiveEditExample.CRATE, () -> new ByteArrayInputStream(bytes));
            return new Resources(provider);
        }

        /**
         * Private constructor.
         */
        private Files()
        {
            throw new UnsupportedOperationException();
        }
    }

    /**
     * The theme of the editor, over the font of the game.
     */
    static final class Font
    {
        /**
         * Creates the font and its theme.
         *
         * @param cache The image cache holding the font image.
         * @return The font.
         */
        static Font create(ImageCache cache)
        {
            return new Font(cache);
        }

        /** The sheets of the font. */
        private final SheetGroup sheets;
        /** The theme. */
        private final UiTheme theme;

        /**
         * Creates the font and its theme.
         *
         * @param cache The image cache holding the font image.
         */
        private Font(ImageCache cache)
        {
            sheets = new SheetGroup(cache);
            final BitmapFont font = new BitmapFont(sheets.add(LiveEditExample.FONT,
                                                              LiveEditExample.FONT_IMAGE,
                                                              new SheetGrid(LiveEditExample.GLYPH,
                                                                            LiveEditExample.GLYPH)),
                                                   LiveEditExample.FONT_CHARACTERS,
                                                   LiveEditExample.ADVANCE);
            theme = new UiTheme(font);
        }

        /**
         * Returns the theme.
         *
         * @return The theme.
         */
        UiTheme getTheme()
        {
            return theme;
        }

        /**
         * Releases the images of the font.
         */
        void release()
        {
            sheets.release();
        }
    }
}
