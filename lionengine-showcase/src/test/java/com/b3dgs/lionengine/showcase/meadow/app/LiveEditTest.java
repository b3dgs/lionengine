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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.PerspectiveLayer;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Physics;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the in-game editor of the development build of Fox Hop, over the recording backend: created only
 * for a development build that is not a package, opened and closed by {@code F4} over the play scene, the dust and the
 * light crates changed between two steps and undone, the pointer selecting an effect, and the journal saved to the
 * writable storage (REQ-EDIT-004, REQ-EDIT-005, REQ-EDIT-007, in-game-editor.md, "Fox Hop").
 */
final class LiveEditTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Drag of the dust of a run in its file. */
    private static final double RUN_DRAG = 4.0;
    /** Drag of the dust of a run after the change. */
    private static final double NEW_DRAG = 8.0;
    /** Half width of a light crate in its file, in meters. */
    private static final double CRATE_HALF = 0.5;
    /** Half width of a light crate after the change, in meters. */
    private static final double NEW_HALF = 0.6;
    /** The background, listed first. */
    private static final int BACKGROUND = 1;
    /** The water, listed second. */
    private static final int WATER = 1;
    /** A place under the surface of the water, in pixels of the frame, where nothing is listed but the water. */
    private static final double SEA_X = 300.0;
    /** A place under the surface of the water, in pixels of the frame. */
    private static final double SEA_Y = 355.0;
    /** Largest move of the surface of the shipped file, in lines. */
    private static final int TIDE = 2;
    /** Lines of the tide after the change. */
    private static final int HIGH_TIDE = 8;
    /** Rest line of the water after the change. */
    private static final int MOVED = 400;
    /** The change of the tide of the water. */
    private static final OperationGroup TIDAL = new OperationGroup(List.of(Operation.replace("/tide/lines", HIGH_TIDE)),
                                                                   "tide");
    /** The change of the rest line of the water. */
    private static final OperationGroup RAISED = new OperationGroup(List.of(Operation.replace("/line", MOVED)),
                                                                    "line");
    /** Index of the plain in the images of the background. */
    private static final int PLAIN_IMAGE = 5;
    /** Tolerance on the move of the near row of the plain, in pixels: the rows are whole texels. */
    private static final double NEAR_TOLERANCE = 0.25;
    /** A place of the sky, in pixels of the frame, where nothing is listed but the background. */
    private static final double SKY_X = 300.0;
    /** A place of the sky, in pixels of the frame. */
    private static final double SKY_Y = 60.0;
    /** Speed of the near edge of the plain in its file, a part of the scroll. */
    private static final double PLAIN_SPEED = 0.8;
    /** Speed of the near edge of the plain after the change, a part of the scroll. */
    private static final double SLOW_SPEED = 0.4;
    /** Scroll tried on the background, in pixels. */
    private static final double TRIED = 100.0;
    /** The change of the speed of the near edge of the plain, the second plane of the file. */
    private static final OperationGroup PLAIN = new OperationGroup(List.of(Operation.replace("/perspective/1/factor/near",
                                                                                             SLOW_SPEED)),
                                                                   "plain");
    /** Bodies of the level: the post, the three light crates and the bench. */
    private static final int BODIES = 5;
    /** The light crates of the level. */
    private static final int CRATES = 3;
    /** The monsters of the level, listed with its key. */
    private static final int MONSTERS = 12;
    /** The definitions offered to place: the four kinds of monster and the three rigid bodies. */
    private static final int DEFINITIONS = 7;
    /** The effects the game lists: the two dusts and the sparkles. */
    private static final int EFFECTS = 3;
    /** Layers the interface of the editor draws over its own, above the one of its outline. */
    private static final int LAYERS = 4;
    /** Largest data file read, in bytes. */
    private static final int FILE_LIMIT = 65_536;
    /** Tolerance on a length, in meters. */
    private static final double EPSILON = 1.0e-9;
    /** The file of the light crates. */
    private static final ResourceKey CRATE = new ResourceKey("levels/light-crate.json");
    /** The change of the drag of the dust, as the widget of the inspector makes it. */
    private static final OperationGroup DRAG = new OperationGroup(List.of(Operation.replace("/drag", NEW_DRAG)),
                                                                  "drag");
    /** The change of the half width of a light crate. */
    private static final OperationGroup HALF = new OperationGroup(List.of(Operation.replace("/traits/"
                                                                                            + Physics.RIGID_BODY
                                                                                            + "/halfWidth",
                                                                                            NEW_HALF)),
                                                                  "crate");
    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The saves, the writable storage of the game. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    LiveEditTest()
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
     * Creates the game and plays up to the end of the ready pause.
     *
     * @param debug {@code true} for the debug argument.
     * @param packaged {@code true} for a game started from a package.
     */
    private void play(boolean debug, boolean packaged)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                             debug,
                             FoxHop.isDevelopment(debug, packaged));
        game.keepSettings(saves.getStore());
        game.start();
        frames(2);
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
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
        final LiveEditing editing = assertInstanceOf(LiveEditing.class, game.getEditing());
        return editing.getEditor();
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
     * Returns the half width of the shape of a body.
     *
     * @param id The body.
     * @return The half width, in meters.
     */
    private double half(long id)
    {
        return ((OrientedBox) stage().getActors().getPhysics().getBodies().get(id).getConvexShape()).getHalfWidth();
    }

    /**
     * Counts the light crates alive whose half width is a value.
     *
     * @param half The half width, in meters.
     * @return The crates.
     */
    private int crates(double half)
    {
        final Physics physics = stage().getActors().getPhysics();
        int count = 0;
        final List<LevelObject> objects = game.getAssets().getLevel().getObjects();
        final long[] ids = physics.getLevelIds();
        for (int i = 0; i < ids.length; i++)
        {
            if (CRATE.equals(objects.get(i).file()) && Math.abs(half(ids[i]) - half) < EPSILON)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the drag of the emitter of the dust of a run.
     *
     * @return The drag.
     */
    private double drag()
    {
        return game.getParticles().getDust().getRunEmitter().getDefinition().getDrag();
    }

    /**
     * Counts the entries of the last frame on the layers of the interface of the editor.
     *
     * @return The entries of the interface.
     */
    private long interfaceEntries()
    {
        return renderer.getLastFrame()
                       .stream()
                       .filter(command -> command.getLayer() >= LiveEditing.LAYER
                                          && command.getLayer() <= LiveEditing.LAYER + LAYERS)
                       .count();
    }

    /**
     * Reads the journal the editor saved.
     *
     * @return The text of the journal, {@code null} if none was saved.
     */
    private String saved()
    {
        String text = null;
        if (!saves.getStore().list("edit").isEmpty())
        {
            text = saves.getStore().read(LiveEditor.JOURNAL, (key, data) -> new String(data, StandardCharsets.UTF_8));
        }
        return text;
    }

    /**
     * Builds the journal the change of the dust must give, with the engine's own journal over a document opened from
     * the same file: what the desktop editor applies.
     *
     * @return The journal of the group {@link #DRAG}.
     */
    private Journal expected()
    {
        final EditFormat format = new LiveFiles(game.getResources()).getFormats().get(0);
        final byte[] bytes = game.getResources().readBytes(Dust.RUN_FILE, FILE_LIMIT);
        final EditDocument document = EditDocument.open(bytes, Dust.RUN_FILE, format, game.getResources());
        final Journal journal = new Journal();
        journal.apply(document, DRAG);
        return journal;
    }

    /**
     * A development build that is not a package has the editor, closed, with the play scene.
     */
    @Test
    void testDevelopmentBuild()
    {
        play(true, false);

        assertNotNull(game.getEditing());
        assertNotNull(editor());
        assertFalse(editor().isInterfaceOpen());
        assertFalse(editor().isPaused());
    }

    /**
     * The game decides: the editor needs the debug argument and a game that is not a package, and the key does nothing
     * without it.
     */
    @Test
    void testDecision()
    {
        assertFalse(FoxHop.isDevelopment(false, false));
        assertTrue(FoxHop.isDevelopment(true, false));
        assertFalse(FoxHop.isDevelopment(true, true));
        assertFalse(FoxHop.isDevelopment(false, true));
        assertTrue(DesktopLauncher.isDebug("--debug"));
        assertFalse(DesktopLauncher.isDebug());
        assertFalse(DesktopLauncher.isPackaged());
        System.setProperty(DesktopLauncher.PACKAGE_PROPERTY, "/opt/fox-hop/bin/Fox Hop");
        try
        {
            assertTrue(DesktopLauncher.isPackaged());
        }
        finally
        {
            System.clearProperty(DesktopLauncher.PACKAGE_PROPERTY);
        }
        assertFalse(DesktopLauncher.isPackaged());
    }

    /**
     * Without the debug argument, or in a package, the game holds no editor, {@code F4} does nothing and nothing is
     * written.
     */
    @Test
    void testNeverCreated()
    {
        play(false, false);
        tap(Key.F4);
        frames(2);

        assertNull(game.getEditing());
        assertNull(saved());
        game.close();
        game = null;

        play(true, true);
        tap(Key.F4);
        frames(2);

        assertNull(game.getEditing());
        assertNull(saved());
    }

    /**
     * {@code F4} opens the interface over the play scene, which pauses the world, and closes it, which saves the
     * journal and resumes the world.
     */
    @Test
    void testOpenAndClose()
    {
        play(true, false);

        tap(Key.F4);
        frames(2);
        final double paused = stage().getActors().getTransformables().get(stage().getActors().getHero()).getX();
        game.getInput().press(Key.RIGHT);
        frames(SECOND / 2);

        assertTrue(editor().isInterfaceOpen());
        assertTrue(editor().isPaused());
        assertEquals(paused,
                     stage().getActors().getTransformables().get(stage().getActors().getHero()).getX(),
                     EPSILON);
        assertNull(saved());

        tap(Key.F4);
        frames(SECOND / 2);
        game.getInput().release(Key.RIGHT);

        assertFalse(editor().isInterfaceOpen());
        assertFalse(editor().isPaused());
        assertEquals(0L, interfaceEntries());
        assertTrue(stage().getActors().getTransformables().get(stage().getActors().getHero()).getX() > paused);
        assertEquals(new Journal().toText(), saved());
    }

    /**
     * The interface lists the background first, then the water, the four bodies of the level, its twelve monsters with
     * the key of the level and their index in it, and the three effects.
     */
    @Test
    void testExposed()
    {
        play(true, false);
        assertEquals(0L, interfaceEntries());
        tap(Key.F4);
        frames(2);

        assertTrue(interfaceEntries() > 0L);
        final LiveEditing editing = (LiveEditing) game.getEditing();
        assertEquals(BACKGROUND + WATER + BODIES + MONSTERS + EFFECTS, editing.getObjects().getCount());
        assertEquals(Backdrop.FILE, editing.getObjects().getFile(0));
        assertFalse(editing.getObjects().isEffect(0));
        final CameraView view = new CameraView();
        view.sample(((PlayScene) game.getScenes().getActive()).getCamera(), 1.0);
        assertEquals(Game.WIDTH / view.getScale(), editing.getObjects().getWidth(0), EPSILON);
        assertEquals(Game.HEIGHT / view.getScale(), editing.getObjects().getHeight(0), EPSILON);
        assertEquals(Raster.WATER_FILE, editing.getObjects().getFile(BACKGROUND));
        assertFalse(editing.getObjects().isEffect(BACKGROUND));
        assertEquals(Game.WIDTH / view.getScale(), editing.getObjects().getWidth(BACKGROUND), EPSILON);
        final double surface = game.getRaster().getSurfaceHeight();
        final double bottom = view.toWorldY(Game.HEIGHT);
        assertEquals(surface - bottom, editing.getObjects().getHeight(BACKGROUND), EPSILON);
        assertEquals((surface + bottom) / 2.0, editing.getObjects().getY(BACKGROUND), EPSILON);
        assertFalse(editing.getObjects().isEffect(BACKGROUND + WATER));
        final int monsters = BACKGROUND + WATER + BODIES;
        for (int i = monsters; i < monsters + MONSTERS; i++)
        {
            assertEquals(Level.MEADOW, editing.getObjects().getFile(i));
            assertFalse(editing.getObjects().isEffect(i));
            assertNull(game.getAssets().getLevel().getObjects().get((int) editing.getObjects().getId(i)).file());
        }
        assertEquals(Level.MEADOW, editing.getObjects().getLevel());
        assertEquals(DEFINITIONS, editing.getObjects().getDefinitions().size());
        assertTrue(editing.getObjects().isEffect(monsters + MONSTERS));
        assertEquals(Dust.LANDING_FILE, editing.getObjects().getFile(monsters + MONSTERS));
        assertEquals(Sparkles.FILE, editing.getObjects().getFile(monsters + MONSTERS + 1));
        assertEquals(Dust.RUN_FILE, editing.getObjects().getFile(monsters + MONSTERS + 2));
    }

    /**
     * A click of the mouse on the dust at the feet of the fox selects it, though the puff of its landing is there too,
     * and shows the page of its file.
     */
    @Test
    void testPointer()
    {
        play(true, false);
        tap(Key.F4);
        frames(2);
        final Actors actors = stage().getActors();
        final CameraView view = new CameraView();
        view.sample(((PlayScene) game.getScenes().getActive()).getCamera(), 1.0);
        final double x = view.toScreenX(actors.getTransformables().get(actors.getHero()).getX());
        final double feet = actors.getTransformables().get(actors.getHero()).getY()
                            - actors.getTransformables().get(actors.getHero()).getHeight() / 2.0;

        game.getInput().setPointer(0, x, view.toScreenY(feet), true);
        game.getInput().press(PointerButton.LEFT);
        frames(1);
        game.getInput().release(PointerButton.LEFT);
        frames(2);

        assertEquals(Dust.RUN_FILE, editor().getShownFile());
    }

    /**
     * A click of the mouse on the sky, where no object is, selects the background and shows the page of its file; a
     * click on the fox still selects an object, which is listed after the background.
     */
    @Test
    void testSky()
    {
        play(true, false);
        tap(Key.F4);
        frames(2);

        game.getInput().setPointer(0, SKY_X, SKY_Y, true);
        game.getInput().press(PointerButton.LEFT);
        frames(1);
        game.getInput().release(PointerButton.LEFT);
        frames(2);

        assertEquals(Backdrop.FILE, editor().getShownFile());
        assertTrue(editor().isOpened(Backdrop.FILE));
    }

    /**
     * Presses and releases the left button of the mouse at a place of the frame.
     *
     * @param x The horizontal place, in pixels of the frame.
     * @param y The vertical place, in pixels of the frame.
     */
    private void click(double x, double y)
    {
        game.getInput().setPointer(0, x, y, true);
        game.getInput().press(PointerButton.LEFT);
        frames(1);
        game.getInput().release(PointerButton.LEFT);
        frames(2);
    }

    /**
     * Runs frames and returns the largest move of the surface of the water from its rest line.
     *
     * @param count The frames.
     * @return The largest distance, in lines.
     */
    private int tide(int count)
    {
        final int rest = game.getRaster().getWater().getDefinition().getLine();
        int largest = 0;
        for (int i = 0; i < count; i++)
        {
            frames(1);
            largest = Math.max(largest, Math.abs(game.getRaster().getWater().getSurface() - rest));
        }
        return largest;
    }

    /**
     * A click of the mouse in the water, where no object is, selects the water and shows the page of its file, the
     * background staying under it.
     */
    @Test
    void testWaterSelected()
    {
        play(true, false);
        tap(Key.F4);
        frames(2);
        assertTrue(game.getRaster().getWaterLine() < SEA_Y);

        click(SEA_X, SEA_Y);

        assertEquals(Raster.WATER_FILE, editor().getShownFile());
        assertTrue(editor().isOpened(Raster.WATER_FILE));
        assertFalse(editor().isOpened(Backdrop.FILE));
    }

    /**
     * The tide changed in the page of the water reaches the water at the next frame, and undo gives the first tide
     * back.
     */
    @Test
    void testTide()
    {
        play(true, false);
        tap(Key.F4);
        frames(2);
        assertEquals(TIDE, tide(SECOND * 4));

        assertTrue(editor().post(Raster.WATER_FILE, TIDAL));
        frames(1);

        assertEquals(0, editor().getRefusalCount());
        assertEquals(HIGH_TIDE, tide(SECOND * 4));

        assertTrue(editor().postUndo(Raster.WATER_FILE));
        frames(1);

        assertEquals(TIDE, tide(SECOND * 4));
        assertFalse(game.getRaster().getWater().isClosed());
    }

    /**
     * The rest line of the water moved in the editor moves the surface the splash and the dust read, once the world
     * steps again: the fox falling through the new surface splashes there, and not through the old one.
     */
    @Test
    void testSplashFollows()
    {
        play(true, false);
        assertEquals(Tuning.WATER_HEIGHT, game.getRaster().getWaterHeight(), EPSILON);
        tap(Key.F4);
        frames(2);
        assertTrue(editor().post(Raster.WATER_FILE, RAISED));
        frames(2);
        tap(Key.F4);
        frames(2);

        final double height = game.getRaster().getWaterHeight();
        assertEquals((double) (480 - MOVED) / Assets.CELL, height, EPSILON);
        final Stage stage = stage();
        final Actors actors = stage.getActors();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final Movable movable = actors.getMovables().get(actors.getHero());
        final double feet = Tuning.HERO_HEIGHT / 2.0;
        final double x = fox.getX();
        fox.setPosition(x, height + feet + 0.05);
        fox.setPreviousPosition(x, height + feet + 0.05);
        movable.setVelocity(0.0, -10.0);
        stage.update(0, false, 1.0 / SECOND);

        assertNotEquals(0, stage.getEvents() & Stage.EVENT_SPLASH);
    }

    /**
     * Moves the scroll of the background by a distance and returns how far the near row of the plain moved on screen,
     * the background drawn again at the scroll of the view, so that the plain stays where the game left it.
     *
     * @return The move of the near row, in pixels.
     */
    private double nearMove()
    {
        final Backdrop backdrop = game.getBackdrop();
        final PerspectiveLayer plain = backdrop.getBackground().getPerspective("plain");
        final int row = BackdropTest.layer(game.getAssets(), PLAIN_IMAGE).getHeight() - 1;
        final int range = BackdropTest.layer(game.getAssets(), PLAIN_IMAGE).getWidth() * LineTable.ONE;
        final CameraView view = new CameraView();
        view.sample(((PlayScene) game.getScenes().getActive()).getCamera(), 1.0);
        final double scroll = view.getPixelX();
        backdrop.render(scroll);
        final int before = plain.getRowStart(row);
        backdrop.render(scroll + TRIED);
        final int after = plain.getRowStart(row);
        backdrop.render(scroll);
        return (double) Math.floorMod(after - before, range) / LineTable.ONE * plain.getRowScale(row);
    }

    /**
     * The speed of the plain changed in the page of the background reaches it at the next frame, the plain staying in
     * place, so that the same scroll then moves its near edge by the new part; undo gives the first speed back.
     */
    @Test
    void testPlain()
    {
        play(true, false);
        tap(Key.F4);
        frames(2);
        final Backdrop backdrop = game.getBackdrop();
        final int row = BackdropTest.layer(game.getAssets(), PLAIN_IMAGE).getHeight() - 1;
        final int start = backdrop.getBackground().getPerspective("plain").getRowStart(row);
        assertEquals(PLAIN_SPEED * TRIED, nearMove(), NEAR_TOLERANCE);

        assertTrue(editor().post(Backdrop.FILE, PLAIN));
        frames(2);

        assertEquals(0, editor().getRefusalCount());
        assertEquals(start, backdrop.getBackground().getPerspective("plain").getRowStart(row));
        assertEquals(SLOW_SPEED * TRIED, nearMove(), NEAR_TOLERANCE);

        assertTrue(editor().postUndo(Backdrop.FILE));
        frames(2);

        assertEquals(PLAIN_SPEED * TRIED, nearMove(), NEAR_TOLERANCE);
    }

    /**
     * The drag of the dust of a run changed in the editor reaches its emitter at the start of the next step, never
     * during a step, and undo gives the first drag back.
     */
    @Test
    void testDust()
    {
        play(true, false);
        assertEquals(RUN_DRAG, drag(), EPSILON);
        final double landing = game.getParticles().getDust().getLandingEmitter().getDefinition().getDrag();

        assertTrue(editor().post(Dust.RUN_FILE, DRAG));
        assertEquals(RUN_DRAG, drag(), EPSILON);
        frames(1);

        assertEquals(NEW_DRAG, drag(), EPSILON);
        assertEquals(landing, game.getParticles().getDust().getLandingEmitter().getDefinition().getDrag(), EPSILON);
        game.getInput().press(Key.RIGHT);
        frames(SECOND / 2);
        assertTrue(game.getParticles().getDust().getRunEmitter().getCount() > 0);

        assertTrue(editor().postUndo(Dust.RUN_FILE));
        frames(1);

        assertEquals(RUN_DRAG, drag(), EPSILON);
        game.getInput().release(Key.RIGHT);
    }

    /**
     * The half width of the light crate changed in the editor applies to the living crates, not to the post, and undo
     * gives the first half width back.
     */
    @Test
    void testCrates()
    {
        play(true, false);
        assertEquals(CRATES, crates(CRATE_HALF));

        assertTrue(editor().post(CRATE, HALF));
        frames(2);

        assertEquals(CRATES, crates(NEW_HALF));
        assertEquals(0, crates(CRATE_HALF));
        frames(SECOND);
        assertEquals(CRATES, crates(NEW_HALF));

        assertTrue(editor().postUndo(CRATE));
        frames(2);

        assertEquals(CRATES, crates(CRATE_HALF));
        assertEquals(0, crates(NEW_HALF));
    }

    /**
     * While the interface pauses the world a change is seen at once, and the crates of the next life are built from the
     * file as edited, before any step of it, then follow the next changes.
     */
    @Test
    void testNextLife()
    {
        play(true, false);
        tap(Key.F4);
        assertTrue(editor().post(CRATE, HALF));
        frames(2);
        assertEquals(CRATES, crates(NEW_HALF));

        stage().start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        assertEquals(CRATES, crates(NEW_HALF));
        frames(2);
        assertEquals(CRATES, crates(NEW_HALF));

        assertTrue(editor().postUndo(CRATE));
        frames(2);
        assertEquals(CRATES, crates(CRATE_HALF));
    }

    /**
     * Leaving the play scene closes the editor and saves the journal of the changes, as the desktop editor applies
     * it, and the next run starts with an empty one.
     */
    @Test
    void testJournal()
    {
        play(true, false);
        assertTrue(editor().post(Dust.RUN_FILE, DRAG));
        frames(2);
        assertEquals(1, editor().getJournalSize());

        game.showMenu();
        frames(2);

        assertEquals(expected().toText(), saved());
        game.showMatch();
        frames(2);
        assertEquals(0, editor().getJournalSize());
    }
}
