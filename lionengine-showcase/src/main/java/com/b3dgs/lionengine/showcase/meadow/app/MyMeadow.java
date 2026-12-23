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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.util.EnumSet;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.LevelOperation;
import com.b3dgs.lionengine.edit.live.PlayerPatches;
import com.b3dgs.lionengine.edit.live.PlayerScope;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Physics;

/**
 * The meadow of the player (player-editor.md, "Fox Hop", ADR-0335 decisions 1 and 5): a level of the player,
 * {@value #PATH}, built from the shipped meadow, which the player plays, changes in the in-game editor of a player
 * ({@link PlayerEditing}) and resets, from the menu.
 *
 * <p>
 * The scope lets the player place, move and remove the monsters, the posts and the light crates of their meadow, and
 * change the kind of a monster ({@link LevelKinds#KIND_LABEL}); nothing else of the level, and no file of the game. Its
 * changes are kept as a patch in the writable storage of the game ({@link PlayerPatches}, under
 * {@code edit/player/levels/my-meadow.json}), never in the files of the game, and replayed over the shipped meadow
 * each time the play scene starts with it: after a game update that moved the meadow, what no longer applies is
 * counted ({@link #getLost()}), shown under the ready message, and dropped at the next save of the editor. The patches
 * are created with the first use, once the game has its writable storage ({@link #isAvailable()}). Runtime thread only.
 * </p>
 */
final class MyMeadow
{
    /** Path of the level of the player. */
    static final String PATH = "levels/my-meadow.json";
    /** Key of the level of the player. */
    static final ResourceKey KEY = new ResourceKey(PATH);

    /**
     * What the play scene starts with.
     */
    enum Mode
    {
        /** The shipped meadow, with the in-game editor of a development build. */
        SHIPPED,
        /** The meadow of the player, played. */
        PLAY,
        /** The meadow of the player, in the editor of a player. */
        EDIT
    }

    /**
     * Creates the meadow of the player of a game.
     *
     * @param game The game, its level loaded.
     * @param log The log of the game, given what the editor of the player refuses.
     * @return The meadow of the player.
     */
    static MyMeadow create(Game game, Log log)
    {
        return new MyMeadow(game, log);
    }

    /** The game. */
    private final Game game;
    /** The log of the game. */
    private final Log log;
    /** The editor of the meadow, {@code null} before its first use. */
    private PlayerEditing editing;
    /** The shipped level, which the game takes back for the shipped meadow. */
    private final com.b3dgs.lionengine.level.Level shipped;
    /** The format of the level file, checked as the game reads it. */
    private final EditFormat format;
    /** The patches of the player, {@code null} before the first use. */
    private PlayerPatches patches;
    /** The resources the meadow of the player is read with, {@code null} before the first use. */
    private Resources resources;
    /** What the next play scene starts with. */
    private Mode mode = Mode.SHIPPED;
    /** The groups of the patch skipped or refused at the last load. */
    private int lost;

    /**
     * Creates the meadow of the player of a game.
     *
     * @param game The game, its level loaded.
     * @param log The log of the game.
     */
    private MyMeadow(Game game, Log log)
    {
        this.game = game;
        this.log = log;
        shipped = game.getAssets().getLevel().getModel();
        format = LiveLevel.createFormat(Physics.check(game.getResources()));
    }

    /**
     * Tells whether the game can keep a meadow of the player: it has its writable storage.
     *
     * @return {@code true} when the store of the saves is given.
     */
    boolean isAvailable()
    {
        return game.getStore() != null;
    }

    /**
     * Starts the play scene with a meadow, at the end of the current step.
     *
     * @param next What the scene starts with.
     */
    void start(Mode next)
    {
        mode = next;
        game.showMatch();
    }

    /**
     * Returns the editor of the play scene for the mode: the in-game editor of a development build with the shipped
     * meadow, the editor of a player to edit their meadow, none to play it.
     *
     * @param development The in-game editor of a development build, {@code null} for none.
     * @return The editor, {@code null} for none.
     */
    Editing select(Editing development)
    {
        final Editing scene;
        if (mode == Mode.EDIT)
        {
            if (editing == null)
            {
                editing = new PlayerEditing(game, this, log);
            }
            scene = editing;
        }
        else
        {
            scene = mode == Mode.SHIPPED ? development : null;
        }
        return scene;
    }

    /**
     * Closes the editor of the player with the game, saving its changes; nothing happens if it is not created.
     */
    void close()
    {
        if (editing != null)
        {
            editing.exit();
        }
    }

    /**
     * Returns what the play scene starts with.
     *
     * @return The mode.
     */
    Mode getMode()
    {
        return mode;
    }

    /**
     * Gives the level of the game the meadow of the mode, before the play scene starts its stage: the meadow of the
     * player read through the patches, its report counted, or the shipped meadow.
     *
     * @param level The level of the game.
     */
    void prepare(Level level)
    {
        lost = 0;
        if (mode == Mode.SHIPPED)
        {
            if (level.getModel() != shipped)
            {
                level.follow(shipped);
            }
        }
        else
        {
            open();
            level.follow(new LevelLoader(resources).withCheck(Physics.check(game.getResources())).load(KEY));
            final ReplayResult report = patches.getReport(KEY);
            lost = report == null ? 0 : report.getEntries().size() - report.getApplied();
        }
    }

    /**
     * Deletes the changes of the player: their meadow is the shipped one again.
     */
    void reset()
    {
        open();
        patches.reset(KEY);
    }

    /**
     * Returns the groups of the patch that the last load skipped or refused.
     *
     * @return The count, {@code 0} for the shipped meadow.
     */
    int getLost()
    {
        return lost;
    }

    /**
     * Returns the format of the level file.
     *
     * @return The format.
     */
    EditFormat getFormat()
    {
        return format;
    }

    /**
     * Returns the patches of the player.
     *
     * @return The patches, created on the first call.
     */
    PlayerPatches getPatches()
    {
        open();
        return patches;
    }

    /**
     * Returns the resources the meadow of the player is read with: the patches first, then the files of the game.
     *
     * @return The resources, created on the first call.
     */
    Resources getResources()
    {
        open();
        return resources;
    }

    /**
     * Creates the scope and the patches, once.
     *
     * @throws IllegalStateException If the game has no writable storage.
     */
    private void open()
    {
        if (patches == null)
        {
            final SaveStore store = game.getStore();
            if (store == null)
            {
                throw new IllegalStateException("No writable storage for the meadow of the player");
            }
            final PlayerScope scope = new PlayerScope();
            scope.addPlayerLevel(KEY, Level.MEADOW);
            scope.allowLevel(KEY,
                             LevelKinds.createDefinitions(),
                             EnumSet.allOf(LevelOperation.class),
                             Game.getLevelObjects());
            scope.close();
            patches = new PlayerPatches(store, game.getResources(), List.of(format), scope);
            resources = new Resources(patches.getProvider(), new ReadOnlyFiles(game.getResources()));
        }
    }
}
