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
package com.b3dgs.lionengine.examples.edit;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.edit.live.ObjectReloader;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.ui.UiInput;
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
    /** Layer of the interface. */
    private static final int LAYER = 100;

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
        final Crate crate = new Crate();
        final Game game = new Game(crate);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.clock, log, game, game);
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 loop.getInbox(),
                                                 crate.resources,
                                                 List.of(crate.format()),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(ObjectDefinition.FORMAT, crate.reloader(LiveEditExample.CRATE));
        final Font font = new Font(cache);
        editor.openInterface(font.theme, cache, textures, game.objects, LiveFrontEnd.MOUSE);
        game.editor = editor;
        loop.iterate();
        while (game.steps < STEPS)
        {
            game.clock.nanos += LoopConfig.DEFAULT.stepNanos();
            loop.iterate();
        }
        final ResourceKey shown = editor.getShownFile();
        final String document = new String(editor.getDocument(LiveEditExample.CRATE).toBytes(),
                                           StandardCharsets.UTF_8);
        editor.close();
        font.sheets.release();
        return new LiveEditExample.Selection(shown,
                                             game.pausedSpeed,
                                             crate.getMaxSpeed(),
                                             game.drawn,
                                             document);
    }

    /**
     * The crate: a world with the movable trait, the crate built from its definition file.
     */
    private static final class Crate
    {
        /** The world. */
        private final World world = new World();
        /** The movables. */
        private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        /** The registry of the traits. */
        private final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        /** The resources: the definition file. */
        private final Resources resources;
        /** The id of the crate. */
        private final long id;

        /**
         * Creates the world and the crate.
         */
        Crate()
        {
            registry.register(LiveEditExample.MOVABLE, movables, Movable.FACTORY);
            final byte[] bytes = LiveEditExample.CRATE_FILE.getBytes(StandardCharsets.UTF_8);
            resources = Files.resources(bytes);
            id = ObjectDefinition.read(new JsonReader().read(bytes, LiveEditExample.CRATE.path()), registry).create();
            world.flush();
        }

        /**
         * Returns the edit format of the object definitions, checked by their engine reader.
         *
         * @return The format.
         */
        EditFormat format()
        {
            return new EditFormat(ObjectDefinition.FORMAT,
                                  ObjectDefinition.getSchema(),
                                  (root, files, key) -> ObjectDefinition.read(root, registry));
        }

        /**
         * Returns the reloader of the object definitions, told that the crate was built from its file.
         *
         * @param file The key of the file.
         * @return The reloader.
         */
        ObjectReloader reloader(ResourceKey file)
        {
            final ObjectReloader reloader = new ObjectReloader(resources, registry, world);
            reloader.add(file, id);
            return reloader;
        }

        /**
         * Returns the maximum speed of the crate.
         *
         * @return The speed, in m/s.
         */
        double getMaxSpeed()
        {
            return movables.get(id).getMaxSpeed();
        }
    }

    /**
     * The resources of the crate.
     */
    private static final class Files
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
    private static final class Font
    {
        /** The sheets of the font. */
        private final SheetGroup sheets;
        /** The theme. */
        private final UiTheme theme;

        /**
         * Creates the font and its theme.
         *
         * @param cache The image cache holding the font image.
         */
        Font(ImageCache cache)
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
    }

    /**
     * Clock moved by the example, in nanoseconds.
     */
    private static final class SimulatedClock implements Clock
    {
        /** Current time, in nanoseconds. */
        private long nanos;

        /**
         * Creates a clock at time {@code 0}.
         */
        SimulatedClock()
        {
            super();
        }

        @Override
        public long nanoTime()
        {
            return nanos;
        }
    }

    /**
     * The game: fills the input of the editor as a mouse, steps its world when the editor says so, draws the editor.
     */
    private static final class Game implements UpdateCallback, RenderCallback
    {
        /** Capacity of the command buffer. */
        private static final int COMMANDS = 512;
        /** Width of the frame. */
        private static final int WIDTH = 640;
        /** Height of the frame. */
        private static final int HEIGHT = 360;
        /** Pixels per meter, the zoom of the camera included. */
        private static final double SCALE = 32.0;
        /** Horizontal position of the world origin, in pixels. */
        private static final double ORIGIN_X = 320.0;
        /** Vertical position of the world origin, in pixels. */
        private static final double ORIGIN_Y = 300.0;
        /** Horizontal center of the crate, in meters. */
        private static final double CRATE_X = 2.0;
        /** Vertical center of the crate, in meters. */
        private static final double CRATE_Y = 1.0;
        /** Size of the crate, in meters. */
        private static final double CRATE_SIZE = 1.0;
        /** Height of a row with a mouse, plus the spacing. */
        private static final int ROW = LiveEditor.MOUSE_ROW + LiveEditor.SPACING;
        /** Row of the button of the movable trait in the page of the file. */
        private static final int TRAIT_ROW = 1;
        /** Row of the stepper of {@code maxSpeed} in the page of the trait. */
        private static final int SPEED_ROW = 3;
        /** Index of the step button in the controls bar. */
        private static final int STEP_BUTTON = 1;
        /** Horizontal position over the {@code +} part of a stepper of the panel. */
        private static final double PLUS_X = LiveEditor.PANEL_WIDTH - 4.0;

        /**
         * Returns the vertical center of a row of the panel.
         *
         * @param row The row.
         * @return The pixel.
         */
        private static double row(int row)
        {
            return 2.0 * ROW + row * ROW + LiveEditor.MOUSE_ROW / 2.0;
        }

        /** The clock of the loop. */
        private final SimulatedClock clock = new SimulatedClock();
        /** The view of the camera. */
        private final ViewTransform view = new ViewTransform(SCALE, ORIGIN_X, ORIGIN_Y);
        /** The input of the editor, filled as a mouse. */
        private final UiInput input = new UiInput();
        /** The command buffer of the frame. */
        private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
        /** What the game exposes: the crate. */
        private final LiveObjects objects;
        /** The crate. */
        private final Crate crate;
        /** The horizontal positions of the clicks, in pixels. */
        private final double[] clickX;
        /** The vertical positions of the clicks, in pixels. */
        private final double[] clickY;
        /** The editor, set before the first step. */
        private LiveEditor editor;
        /** Steps run. */
        private int steps;
        /** Maximum speed of the crate just before the click of the step button. */
        private double pausedSpeed;
        /** Render commands of the last frame. */
        private int drawn;

        /**
         * Creates the game.
         *
         * @param crate The crate.
         */
        Game(Crate crate)
        {
            this.crate = crate;
            objects = new LiveObjects(crate.registry);
            objects.addObject(LiveEditExample.CRATE, crate.id, CRATE_X, CRATE_Y, CRATE_SIZE, CRATE_SIZE);
            clickX = new double[]
            {
                view.toScreenX(CRATE_X), LiveEditor.PANEL_WIDTH / 2.0, PLUS_X, STEP_BUTTON * (LiveEditor.BUTTON_WIDTH
                                                                                              + LiveEditor.SPACING)
                                                                               + LiveEditor.BUTTON_WIDTH / 2.0
            };
            clickY = new double[]
            {
                view.toScreenY(CRATE_Y), row(TRAIT_ROW), row(SPEED_ROW), LiveEditor.MOUSE_ROW / 2.0
            };
        }

        @Override
        public void update(double seconds)
        {
            steps++;
            final int click = steps / 2 - 1;
            if (click >= 0 && click < clickX.length)
            {
                final boolean press = steps % 2 == 0;
                input.setPointer(clickX[click], clickY[click], true, true);
                input.setPrimary(press, press, !press);
            }
            else
            {
                input.setPrimary(false, false, false);
            }
            if (steps == STEP_BUTTON_STEP)
            {
                pausedSpeed = crate.getMaxSpeed();
            }
            editor.update(input, view, seconds);
            if (editor.stepsWorld())
            {
                crate.world.flush();
            }
        }

        @Override
        public void render(double alpha, double elapsedSeconds)
        {
            commands.clear();
            editor.render(commands, view, LAYER);
            drawn = commands.size();
        }
    }
}
