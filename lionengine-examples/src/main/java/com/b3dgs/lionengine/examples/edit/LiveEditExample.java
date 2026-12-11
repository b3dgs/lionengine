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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.ParticleReloader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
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

/**
 * A particle file changed between two steps of a running game by its in-game editor (REQ-EDIT-004, REQ-EDIT-005,
 * REQ-EDIT-007, ADR-0335, ADR-0349).
 *
 * <p>
 * The game runs a fixed-step loop, headless here on a clock moved by one step per frame. In a development build it
 * creates a {@link LiveEditor} with the inbox of its loop, its resources, the edit format of the particle files and
 * the save store of its writable storage, and registers a {@link ParticleReloader} told which emitter it built from
 * {@link #DUST}. At step {@value #CHANGE_STEP} the editor posts a group that changes the rate of the file from
 * {@value #OLD_RATE} to {@value #NEW_RATE}, as a widget of its interface would: the group is not applied during that
 * step, but at the start of the next iteration, before step {@value #CHANGE_STEP} + 1, where the document is changed
 * and checked by the particle reader, then the reloader gives the new definition to the emitter, which emits at the new
 * rate from that step. The game steps its emitter only when {@link LiveEditor#stepsWorld()} says so. Closing the
 * editor writes the journal of the run to the storage ({@link LiveEditor#JOURNAL}), which the command {@code apply} of
 * the editor writes to the project files; the game's files are never written.
 * </p>
 *
 * <p>
 * {@link #select(ImageCache, TextureStore, ResourceProvider, Log)} shows the interface of the editor (ADR-0354): the
 * game opens it over a crate built from {@link #CRATE}, exposes the crate with its box in a
 * {@link com.b3dgs.lionengine.edit.live.LiveObjects} and fills the input of the editor as a mouse would; a click on the
 * crate selects it through the view of the camera, a click on the button of its movable trait opens the page of its
 * parameters, a click on the {@code +} part of the stepper of {@code maxSpeed} changes it from {@value #OLD_SPEED} to
 * {@value #NEW_SPEED} m/s; the editor opened in pause, so the crate takes the new speed when the step button of the
 * controls bar lets the world make one step.
 * </p>
 *
 * @since 11.0.0
 */
public final class LiveEditExample
{
    /** Key of the particle file. */
    public static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The particle file of the game. */
    public static final String DUST_FILE = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "comment": "Dust raised by the feet",
          "rate": 8,
          "life": [0.4, 0.8],
          "gravity": [0, 2],
          "drag": 4
        }
        """;
    /** Rate of the file, in particles per second. */
    public static final long OLD_RATE = 8L;
    /** Rate after the change, in particles per second. */
    public static final long NEW_RATE = 32L;
    /** Step in which the editor posts the change, from 1. */
    public static final int CHANGE_STEP = 10;
    /** Steps run. */
    public static final int STEPS = 20;
    /** Key of the object definition file of the crate. */
    public static final ResourceKey CRATE = new ResourceKey("objects/crate.json");
    /** Registry id of the movable trait. */
    public static final String MOVABLE = "lionengine:movable";
    /** The object definition file of the crate: a movable of a maximum speed of 6 m/s. */
    public static final String CRATE_FILE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:movable": {"maxSpeed": 6.0}
          }
        }
        """;
    /** Maximum speed of the crate file, in m/s. */
    public static final double OLD_SPEED = 6.0;
    /** Maximum speed after the click on the {@code +} part of its stepper, in m/s. */
    public static final double NEW_SPEED = 6.1;
    /** Key of the font image of the interface, in the image cache given to the example. */
    public static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/edit.png");
    /** Id of the font sheet. */
    public static final ResourceKey FONT = new ResourceKey("sheets/edit");
    /** Characters of the font, one glyph each from the left of the image. */
    public static final String FONT_CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    /** Size of a glyph of the font, in pixels. */
    public static final int GLYPH = 8;
    /** Advance of a character of the font, in pixels. */
    public static final int ADVANCE = 6;
    /** Edit format of the particle files: checked by the engine's particle reader, through the resources. */
    public static final EditFormat PARTICLES = new EditFormat(ParticleLoader.FORMAT,
                                                              ParticleLoader.getSchema(),
                                                              (root, resources, key) -> ParticleLoader.load(resources,
                                                                                                            key));

    /**
     * Private constructor.
     */
    private LiveEditExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the game: the particle file.
     *
     * @return The resources, read only.
     */
    public static Resources resources()
    {
        return Files.resources();
    }

    /**
     * Runs the game with its editor for {@value #STEPS} steps, the change posted in step {@value #CHANGE_STEP}, then
     * closes the editor.
     *
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Result run(TextureStore textures, ResourceProvider storage, Log log)
    {
        final Resources resources = resources();
        final Game game = new Game(resources, textures);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.clock, log, game, game);
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 loop.getInbox(),
                                                 resources,
                                                 List.of(PARTICLES),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(ParticleLoader.FORMAT, game.reloader);
        game.editor = editor;
        loop.iterate();
        while (game.steps < STEPS)
        {
            game.clock.nanos += LoopConfig.DEFAULT.stepNanos();
            loop.iterate();
        }
        final EditDocument document = editor.getDocument(DUST);
        editor.close();
        game.close();
        return new Result(game.changedAt,
                          game.emitter.getDefinition().getRate(),
                          new String(document.toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * Runs the game with its editor open over a crate, selected by the pointer, its maximum speed changed in the page
     * of its movable trait, then one step of the world through the controls bar.
     *
     * @param cache The image cache of the game, holding the font image {@link #FONT_IMAGE}.
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Selection select(ImageCache cache, TextureStore textures, ResourceProvider storage, Log log)
    {
        return PointerEdit.run(cache, textures, storage, log);
    }

    /**
     * What the game saw.
     *
     * @param changedAt The first step at which the emitter had the new rate, {@code 0} if none.
     * @param rate The rate of the emitter at the end, in particles per second.
     * @param document The particle file as the editor holds it, in its canonical form.
     * @since 11.0.0
     */
    public record Result(int changedAt, double rate, String document)
    {
        // Value type of the example.
    }

    /**
     * What the game saw of the selection.
     *
     * @param shown The file whose page the inspector showed at the end.
     * @param pausedSpeed The maximum speed of the crate while the world was paused after the change, in m/s.
     * @param speed The maximum speed of the crate after the step of the world, in m/s.
     * @param drawn The render commands of the last frame of the editor.
     * @param document The definition file as the editor holds it, in its canonical form.
     * @since 11.0.0
     */
    public record Selection(ResourceKey shown, double pausedSpeed, double speed, int drawn, String document)
    {
        // Value type of the example.
    }

    /**
     * The resources of the example.
     */
    private static final class Files
    {
        /**
         * Returns the resources of the game.
         *
         * @return The resources, the particle file only.
         */
        static Resources resources()
        {
            final StreamProvider provider = new StreamProvider();
            final byte[] bytes = DUST_FILE.getBytes(StandardCharsets.UTF_8);
            provider.register(DUST, () -> new ByteArrayInputStream(bytes));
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
     * The game: an emitter of dust built from the particle file, stepped when the editor says so; posts the change.
     */
    private static final class Game implements UpdateCallback, RenderCallback, AutoCloseable
    {
        /** Capacity of the emitter. */
        private static final int CAPACITY = 64;
        /** Seed of the random source. */
        private static final long SEED = 7L;

        /** The clock of the loop. */
        private final SimulatedClock clock = new SimulatedClock();
        /** The reloader of the particle files. */
        private final ParticleReloader reloader;
        /** The emitter. */
        private final ParticleEmitter emitter;
        /** The change the editor posts: the rate replaced. */
        private final OperationGroup change = new OperationGroup(List.of(Operation.replace("/rate", NEW_RATE)), "rate");
        /** The editor, set before the first step. */
        private LiveEditor editor;
        /** Steps run. */
        private int steps;
        /** First step at which the emitter had the new rate. */
        private int changedAt;

        /**
         * Creates the game: its emitter and the reloader that knows it.
         *
         * @param resources The resources of the game.
         * @param textures The textures of the render backend.
         */
        Game(Resources resources, TextureStore textures)
        {
            reloader = new ParticleReloader(resources);
            emitter = new ParticleEmitter(ParticleLoader.load(resources, DUST),
                                          CAPACITY,
                                          new RandomSource(SEED),
                                          textures);
            reloader.add(DUST, emitter);
            emitter.start();
        }

        @Override
        public void update(double seconds)
        {
            steps++;
            if (editor.stepsWorld())
            {
                emitter.update(seconds);
            }
            if (changedAt == 0 && Math.round(emitter.getDefinition().getRate()) == NEW_RATE)
            {
                changedAt = steps;
            }
            if (steps == CHANGE_STEP)
            {
                editor.post(DUST, change);
            }
        }

        @Override
        public void render(double alpha, double elapsedSeconds)
        {
            // Headless: nothing drawn.
        }

        @Override
        public void close()
        {
            reloader.remove(DUST, emitter);
            emitter.close();
        }
    }
}
