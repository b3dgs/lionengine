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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LevelFixture;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Headless tests of the level in the in-game editor of Fox Hop, over the recording backend (level-format.md, "In a
 * running game", ADR-0385, ADR-0392, REQ-EDIT-004): the groups of the level document applied between two steps rebuild
 * the monsters and the bodies and touch no other object, set the cells in the map, move the shapes the next life reads,
 * are refused when the structure changes, are followed by the next life, and the game takes the level of the file back
 * with the play scene; the pointer selects and drags a monster, the page of the level removes it and places a
 * definition.
 */
final class LiveLevelTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Index of the tile layer in the level. */
    private static final int TILES = 0;
    /** Index of the object layer in the level. */
    private static final int OBJECTS = 1;
    /** Monsters of the level. */
    private static final int MONSTERS = 12;
    /** Bodies of the level. */
    private static final int BODIES = 4;
    /** Where the first monster is moved, so that it is seen at the start, in meters. */
    private static final double SEEN_X = 6.5;
    /** Where the first monster is moved again, in meters. */
    private static final double AGAIN_X = 7.5;
    /** Bottom of the monsters moved, in meters. */
    private static final double SEEN_Y = 2.0;
    /** Tolerance on a length, in meters. */
    private static final double EPSILON = 1.0e-6;
    /** Column of the cell painted. */
    private static final int CELL_X = 2;
    /** Row of the cell painted, in the sky above the start. */
    private static final int CELL_Y = 12;
    /** Tile painted. */
    private static final int TILE = 5;
    /** Index of the bat among the definitions offered. */
    private static final int BAT = 3;
    /** Move of the shape, in meters. */
    private static final double SHIFT = 3.0;
    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The saves, the writable storage of the game. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    LiveLevelTest()
    {
        super();
    }

    /**
     * Closes the game, once.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
            game = null;
        }
    }

    /**
     * Creates the game of a development build and plays up to the end of the ready pause, with the interface open: the
     * world is paused, so that nothing moves between two frames.
     */
    private void play()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                             true,
                             FoxHop.isDevelopment(true, false));
        game.keepSettings(saves.getStore());
        game.start();
        frames(2);
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        tap(Key.F4);
        frames(2);
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a key.
     *
     * @param code The code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Returns the editor of the play scene.
     *
     * @return The editor.
     */
    private LiveEditor editor()
    {
        return assertInstanceOf(LiveEditing.class, game.getEditing()).getEditor();
    }

    /**
     * Returns the stage of the play scene.
     *
     * @return The stage.
     */
    private Stage stage()
    {
        return ((PlayScene) game.getScenes().getActive()).getStage();
    }

    /**
     * Returns the level of the game.
     *
     * @return The level.
     */
    private Level level()
    {
        return game.getAssets().getLevel();
    }

    /**
     * Builds the groups of the level document at its current revision.
     *
     * @return The groups.
     */
    private LevelEdits edits()
    {
        return new LevelEdits(editor().getDocument(Level.MEADOW).getRoot());
    }

    /**
     * Returns the horizontal position of an object of the level, in the world of the life.
     *
     * @param index The index of the object in the level.
     * @return The position, in meters.
     */
    private double x(int index)
    {
        final long id = stage().getActors().getPhysics().getLevelIds()[index];
        return stage().getActors().getTransformables().get(id).getX();
    }

    /**
     * Returns the last monster the level places.
     *
     * @return The monster.
     */
    private LevelObject lastMonster()
    {
        return level().getObjects().stream().filter(object -> object.file() == null).toList().get(MONSTERS - 1);
    }

    /**
     * Counts the monsters alive in the world of the life.
     *
     * @return The monsters.
     */
    private int monsters()
    {
        return stage().getActors().getMonsterQuery().getCount();
    }

    /**
     * Posts a group on the level document and runs the frames that apply it.
     *
     * @param group The group.
     */
    private void apply(com.b3dgs.lionengine.edit.OperationGroup group)
    {
        assertTrue(editor().post(Level.MEADOW, group));
        frames(2);
        assertEquals(0, editor().getRefusalCount());
    }

    /**
     * Finds a shape of the object layer of a level by its name.
     *
     * @param level The level.
     * @param name The name.
     * @return The index of the shape in the object layer.
     */
    private static int shape(com.b3dgs.lionengine.level.Level level, String name)
    {
        final List<LevelShape> shapes = ((ObjectLayer) level.layers().get(OBJECTS)).shapes();
        int found = -1;
        for (int i = 0; i < shapes.size(); i++)
        {
            if (name.equals(shapes.get(i).name()))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * A monster moved in the level document is built again where it was moved, the world of the life keeping the fox
     * and holding every monster and body once more, and the next life starts from the level followed.
     */
    @Test
    void testObjectsRebuilt()
    {
        play();
        final long fox = stage().getActors().getHero();
        final long[] before = stage().getActors().getPhysics().getLevelIds();
        final com.b3dgs.lionengine.level.Level original = level().getModel();
        assertEquals(MONSTERS, monsters());

        apply(edits().moveObject(OBJECTS, 0, SEEN_X, SEEN_Y));

        assertNotSame(original, level().getModel());
        assertEquals(SEEN_X, x(0), EPSILON);
        assertEquals(SEEN_X, level().getObjects().get(0).x(), EPSILON);
        assertEquals(MONSTERS, monsters());
        assertTrue(stage().getActors().getWorld().isAlive(fox));
        assertEquals(fox, stage().getActors().getHero());
        assertEquals(before.length, stage().getActors().getPhysics().getLevelIds().length);
        assertFalse(stage().getActors().getWorld().isAlive(before[0]));
        assertEquals(BODIES, level().getObjects().stream().filter(object -> object.file() != null).count());
        for (final long id : stage().getActors().getPhysics().getLevelIds())
        {
            assertTrue(stage().getActors().getWorld().isAlive(id));
        }

        stage().start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        frames(2);

        assertEquals(SEEN_X, x(0), EPSILON);
        apply(edits().moveObject(OBJECTS, 0, AGAIN_X, SEEN_Y));
        assertEquals(AGAIN_X, x(0), EPSILON);
        assertEquals(MONSTERS, monsters());
    }

    /**
     * A cell painted in the level document is set in the map at once, the cell kept as designed for the next life,
     * the objects not built again; undo gives the cell back.
     */
    @Test
    void testCellPainted()
    {
        play();
        final TileMap map = level().getMap();
        assertEquals(TileMap.EMPTY, map.get(CELL_X, CELL_Y));
        final long[] before = stage().getActors().getPhysics().getLevelIds();

        apply(edits().setCells(TILES, List.of(new LevelEdits.Cell(CELL_X, CELL_Y, TILE, 0))));

        assertEquals(TILE, map.get(CELL_X, CELL_Y));
        assertEquals(TILE, level().getTile(CELL_X, CELL_Y));
        assertEquals(before.length, stage().getActors().getPhysics().getLevelIds().length);
        assertEquals(before[0], stage().getActors().getPhysics().getLevelIds()[0]);
        stage().start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        assertEquals(TILE, map.get(CELL_X, CELL_Y));

        assertTrue(editor().postUndo(Level.MEADOW));
        frames(2);

        assertEquals(TileMap.EMPTY, map.get(CELL_X, CELL_Y));
        assertEquals(TileMap.EMPTY, level().getTile(CELL_X, CELL_Y));
    }

    /**
     * A monster removed from the level document is gone, a definition placed is built, each one group; a shape moved
     * is the one the next life reads.
     */
    @Test
    void testRemovePlaceAndShape()
    {
        play();
        final LevelObject bat = LevelKinds.createDefinitions().get(BAT);
        final int den = shape(level().getModel(), "den");
        final double denX = level().getDen().x();

        apply(edits().removeObject(OBJECTS, 0));

        assertEquals(MONSTERS - 1, monsters());
        assertEquals(MONSTERS + BODIES - 1, level().getObjects().size());
        assertEquals(MONSTERS + BODIES - 1, stage().getActors().getPhysics().getLevelIds().length);

        apply(edits().addObject(OBJECTS, new LevelObject(null, bat.id(), bat.name(), SEEN_X, SEEN_Y + 1.0, bat.values())));

        assertEquals(MONSTERS, monsters());
        assertEquals(MONSTERS + BODIES, level().getObjects().size());
        assertEquals("bat", bat.name());
        assertEquals(Kind.BAT, LevelFixture.kind(lastMonster()));
        assertEquals(SEEN_X, lastMonster().x(), EPSILON);

        apply(edits().moveShape(OBJECTS, den, SHIFT, 0.0));

        assertEquals(denX + SHIFT, level().getDen().x(), EPSILON);
        assertEquals(MONSTERS, monsters());
        assertEquals(3, editor().getJournalSize());
    }

    /**
     * A change of the size of the level is refused and reported, the game keeping its level, its maps and its objects.
     */
    @Test
    void testRefused()
    {
        play();
        final com.b3dgs.lionengine.level.Level original = level().getModel();
        final long[] before = stage().getActors().getPhysics().getLevelIds();
        final LevelLayer layer = original.layers().get(TILES);

        assertTrue(editor().post(Level.MEADOW, edits().resize(original.width() + 1, original.height())));
        frames(2);

        assertEquals(1, editor().getRefusalCount());
        assertTrue(editor().getLastRefusal().getMessage().startsWith("Level size, layers or tilesets changed"));
        assertSame(original, level().getModel());
        assertSame(layer, level().getModel().layers().get(TILES));
        assertEquals(before[0], stage().getActors().getPhysics().getLevelIds()[0]);
        assertEquals(MONSTERS, monsters());
    }

    /**
     * Leaving the play scene gives the game the level of the file back, the cells of the next run those of the file.
     */
    @Test
    void testFileKept()
    {
        play();
        final com.b3dgs.lionengine.level.Level original = level().getModel();
        apply(edits().moveObject(OBJECTS, 0, SEEN_X, SEEN_Y));
        apply(edits().setCells(TILES, List.of(new LevelEdits.Cell(CELL_X, CELL_Y, TILE, 0))));
        assertNotSame(original, level().getModel());

        game.showMenu();
        frames(2);

        assertSame(original, level().getModel());
        assertNotEquals(SEEN_X, level().getObjects().get(0).x(), EPSILON);
        game.showMatch();
        frames(2);
        assertEquals(TileMap.EMPTY, level().getMap().get(CELL_X, CELL_Y));
        assertEquals(MONSTERS, monsters());
    }

    /**
     * A press on a monster selects it and shows the page of the level; held and moved by a meter it is moved by a
     * meter at the release, once.
     */
    @Test
    void testPointer()
    {
        play();
        apply(edits().moveObject(OBJECTS, 0, SEEN_X, SEEN_Y));
        final LiveEditing editing = (LiveEditing) game.getEditing();
        final CameraView view = new CameraView();
        view.sample(((PlayScene) game.getScenes().getActive()).getCamera(), 1.0);
        final double[] pixel = new double[2];
        int index = -1;
        for (int i = editing.getObjects().getCount() - 1; i >= 0 && index < 0; i--)
        {
            if (Level.MEADOW.equals(editing.getObjects().getFile(i)) && editing.getObjects().getId(i) == 0L)
            {
                index = i;
            }
        }
        assertTrue(index >= 0);
        pixel[0] = view.toScreenX(editing.getObjects().getX(index));
        pixel[1] = view.toScreenY(editing.getObjects().getY(index));

        game.getInput().setPointer(0, pixel[0], pixel[1], true);
        game.getInput().press(PointerButton.LEFT);
        frames(1);
        assertEquals(Level.MEADOW, editor().getShownFile());
        game.getInput().setPointer(0, pixel[0] + view.getScale(), pixel[1], true);
        frames(1);
        game.getInput().release(PointerButton.LEFT);
        frames(3);

        assertEquals(SEEN_X + 1.0, x(0), EPSILON);
        assertEquals(0, editor().getRefusalCount());
        assertEquals(2, editor().getJournalSize());
    }
}
