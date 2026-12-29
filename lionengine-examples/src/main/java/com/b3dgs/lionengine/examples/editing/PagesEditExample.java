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
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * A menu written in a file, laid out in the running game by its in-game editor (REQ-EDIT-018, ADR-0595).
 *
 * <p>
 * The game creates the pages of {@link #MENU} (its text is {@link #MENU_FILE}), adds them to a
 * {@link com.b3dgs.lionengine.edit.live.PagesReloader} and sets them on its
 * {@link com.b3dgs.lionengine.edit.live.LiveObjects}. While the interface of the editor is open, the mouse presses the
 * button {@value #QUIT}, drags it by {@value #MOVE} pixels and releases it: the outline follows, one change is posted
 * at the release, and the button is at its new place at the next step. The game does not update its menu meanwhile, so
 * that the press does not activate the button. The change is in the journal, which the desktop editor applies to the
 * file of the project.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesEditExample
{
    /** Key of the file of the menu. */
    public static final ResourceKey MENU = new ResourceKey("pages/title.json");
    /** Id of the button dragged. */
    public static final String QUIT = "quit";
    /** Pixels the button is dragged by, to the right. */
    public static final int MOVE = 24;
    /** The file of the menu. */
    public static final String MENU_FILE = """
        {
          "format": "lionengine.pages",
          "version": 1,
          "pages": [
            {
              "id": "title",
              "widgets": [
                {"id": "go", "label": "PLAY", "bounds": {"x": 270, "y": 160, "width": 90, "height": 16}, "button": {}},
                {"id": "quit", "label": "QUIT", "bounds": {"x": 270, "y": 180, "width": 90, "height": 16}, "button": {}}
              ]
            }
          ]
        }
        """;
    /** Id of the page. */
    static final String TITLE = "title";

    /**
     * Private constructor.
     */
    private PagesEditExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game with its editor open until the button is dragged, then closes the editor.
     *
     * @param cache The image cache of the game, holding the font image {@link LiveEditExample#FONT_IMAGE}.
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Result run(ImageCache cache, TextureStore textures, ResourceProvider storage, Log log)
    {
        final Resources files = Files.create();
        final PointerEdit.Font font = PointerEdit.Font.create(cache);
        final PagesEditMenu menu = new PagesEditMenu(files, font.getTheme(), cache, textures);
        menu.getScreen().setListener(menu);
        final PagesEditGame game = new PagesEditGame(menu);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.getClock(), log, game, game);
        // #region pages-edit
        final LiveEditor editor = new LiveEditor(loop.getInbox(),
                                                 files,
                                                 List.of(PagesEditMenu.createFormat()),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(PagesDefinition.FORMAT, menu.getReloader());
        editor.openInterface(font.getTheme(),
                             cache,
                             textures,
                             menu.getObjects(),
                             LiveFrontEnd.MOUSE,
                             PagesEditGame.WIDTH,
                             PagesEditGame.HEIGHT);
        // #endregion pages-edit
        game.setEditor(editor);
        loop.iterate();
        while (!game.isDone())
        {
            game.getClock().advance(LoopConfig.DEFAULT.stepNanos());
            loop.iterate();
        }
        final ResourceKey shown = editor.getShownFile();
        final int changes = editor.getJournalSize();
        editor.close();
        final Result result = new Result(shown, menu.getButton().getX(), changes, menu.isActivated());
        menu.close();
        font.release();
        return result;
    }

    /**
     * The files of the game.
     */
    private static final class Files
    {
        /**
         * Returns the resources that hold the file of the menu.
         *
         * @return The resources, read only.
         */
        static Resources create()
        {
            final StreamProvider provider = new StreamProvider();
            provider.register(MENU, () -> new ByteArrayInputStream(MENU_FILE.getBytes(StandardCharsets.UTF_8)));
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
     * What the game saw.
     *
     * @param shown The file the editor showed at the end.
     * @param x The left edge of the button at the end, in pixels.
     * @param changes The changes of the journal.
     * @param activated {@code true} if a press activated a button of the menu.
     * @since 11.0.0
     */
    public record Result(ResourceKey shown, int x, int changes, boolean activated)
    {
    }
}
