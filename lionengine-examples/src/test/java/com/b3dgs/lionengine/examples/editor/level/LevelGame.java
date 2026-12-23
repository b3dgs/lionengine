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
package com.b3dgs.lionengine.examples.editor.level;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.composition.level.LevelObjectKind;
import com.b3dgs.lionengine.composition.level.LevelObjects;
import com.b3dgs.lionengine.debug.drawing.BodyOutlines;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.examples.editor.ObjectPreviewExample;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelEmitter;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A game scene of the level of {@link LevelPreviewExample}, as a game draws it: the level loaded by the level reader of
 * the engine, its tile map created by {@link LevelMaps}, its backgrounds and its emitters loaded by the loaders of the
 * engine, its objects built by the builder of the engine ({@link LevelObjects}) in the world of the game, the crate
 * from its file and the coins by the factory of their kind, each drawn with an animated sprite of the sheet of the
 * example at its position, then the debug drawing of the shapes of the world ({@link CollisionBoxes},
 * {@link BodyOutlines}), through a {@link Camera} of the default logical frame of the editor at the scale of the
 * example, centered on the center of the level. The tile map and the backgrounds draw the whole-pixel rectangle of the
 * camera, the rest goes through its conversions, as {@code composition.view.View} gives them to a game. The textures
 * are created in the order the view creates them: the shapes, the tileset, the backgrounds, the emitters, the sheet.
 */
final class LevelGame
{
    /** The schema of the values of a coin. */
    private static final Schema COIN_SCHEMA = new Schema();
    /** The points of a coin. */
    private static final Parameter<Integer> POINTS = COIN_SCHEMA.integer("points")
                                                                .description("Points given when taken.")
                                                                .min(Integer.valueOf(1))
                                                                .defaultValue(Integer.valueOf(1));
    /** The presentation factor of the frames of a paused view run one step at a time. */
    private static final double ALPHA = 0.0;

    static
    {
        COIN_SCHEMA.close();
    }

    /** Logical frame width. */
    private final int width = EditorRegistry.DEFAULT_LOGICAL_WIDTH;
    /** Logical frame height. */
    private final int height = EditorRegistry.DEFAULT_LOGICAL_HEIGHT;
    /** The world of the game. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The backgrounds of the level. */
    private final List<Background> backgrounds = new ArrayList<>();
    /** The emitters of the level. */
    private final List<ParticleEmitter> emitters = new ArrayList<>();
    /** The sprite of each object of the level, in its order. */
    private final List<AnimatedSprite> sprites = new ArrayList<>();
    /** The level. */
    private final Level level;
    /** The camera. */
    private final Camera camera;
    /** The reader of the camera. */
    private final CameraView view = new CameraView();
    /** The shapes of the debug drawing. */
    private final Shapes shapes;
    /** The group of the tileset and the sheet. */
    private final SheetGroup group;
    /** The maps of the level. */
    private final LevelMaps maps;
    /** The objects of the level, in its order. */
    private final long[] objects;
    /** The debug drawing of the collision boxes. */
    private final CollisionBoxes boxes;
    /** The debug drawing of the rigid bodies. */
    private final BodyOutlines outlines;

    /**
     * Loads the level of the example from a project folder and builds its objects.
     *
     * @param folder The project folder, the resource root of the game.
     * @param textures The texture store of the backend.
     */
    LevelGame(Path folder, TextureStore textures)
    {
        final Resources resources = new Resources(new FileProvider(folder.toFile()));
        level = new LevelLoader(resources).withProperties(properties())
                                          .load(new ResourceKey(LevelPreviewExample.LEVEL));
        camera = new Camera(width, height, width / LevelPreviewExample.PIXELS_PER_METER);
        camera.setPosition(level.width() * level.tileSize() / 2.0, level.height() * level.tileSize() / 2.0);
        camera.capture();
        shapes = new Shapes(textures);
        final ImageCache cache = new ImageCache(resources, textures);
        group = new SheetGroup(cache);
        maps = LevelMaps.create(level, group, resources);
        for (final ResourceKey key : level.references().backgrounds())
        {
            backgrounds.add(new Background(new BackgroundLoader(resources).load(key), cache));
        }
        for (final LevelEmitter particles : level.references().particles())
        {
            final ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(particles.file()),
                                                                ParticlePreview.CAPACITY,
                                                                new RandomSource(ParticlePreview.SEED),
                                                                textures);
            emitter.setPosition(particles.x(), particles.y());
            emitter.start();
            emitters.add(emitter);
        }
        final SpriteSheet sheet = new SheetLoader(resources).load(group, new ResourceKey(LevelPreviewExample.SHEET));
        objects = build(resources);
        for (final LevelObject object : ((ObjectLayer) level.layers().get(LevelPreviewExample.THINGS)).objects())
        {
            final AnimatedSprite sprite = new AnimatedSprite(sheet);
            final boolean crate = object.file() != null;
            sprite.play(sheet.getAnimation(crate ? ObjectPreviewExample.WALK : LevelPreviewExample.COIN_ANIMATION));
            sprites.add(sprite);
        }
        boxes = new CollisionBoxes(world, transformables, collidables, shapes);
        outlines = new BodyOutlines(world, transformables, bodies, shapes);
    }

    /**
     * Returns the schema of the level properties of the game.
     *
     * @return The schema.
     */
    private static Schema properties()
    {
        final Schema properties = new Schema();
        properties.integer("timeLimit").description("Time to finish the level.").min(Integer.valueOf(1)).required();
        properties.close();
        return properties;
    }

    /**
     * Builds the objects of the level in the world of the game: the trait factories of the engine for the object
     * files, the factory of the coins for their kind.
     *
     * @param resources The resources of the object files.
     * @return The objects, in the order of the level.
     */
    private long[] build(Resources resources)
    {
        final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
        traits.register(Transformable.ID, transformables, Transformable.FACTORY);
        traits.register(Collidable.ID, collidables, Collidable.FACTORY);
        traits.register(RigidBody.ID, bodies, RigidBody.FACTORY);
        final Registry<LevelObjectKind> kinds = new Registry<>();
        kinds.register(LevelPreviewExample.COIN, COIN_SCHEMA, this::readCoin);
        return new LevelObjects(resources, traits, kinds, world).build(level);
    }

    /**
     * Reads the values of a coin: the factory of its kind, creating nothing.
     *
     * @param values The values of the coin in the level.
     * @return The kind creating the coin.
     */
    private LevelObjectKind readCoin(Configuration values)
    {
        POINTS.readInt(values);
        return this::createCoin;
    }

    /**
     * Creates a coin: an object of the world at its position.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @return The ID of the coin, pending.
     */
    private long createCoin(double x, double y)
    {
        final long coin = world.create();
        final Transformable transformable = transformables.add(coin);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return coin;
    }

    /**
     * Runs the game: one step then one frame, {@code steps} times; the painted cell set in the map after a step, the
     * crate removed after a step, as the example changes its level.
     *
     * @param buffer The buffer of the frames.
     * @param presenter The presentation of a frame.
     * @param steps The steps.
     */
    void run(CommandBuffer buffer, Consumer<CommandBuffer> presenter, int steps)
    {
        final TileMap map = maps.getLayers().getMaps().get(0);
        for (int step = 1; step <= steps; step++)
        {
            update(LoopConfig.DEFAULT.stepSeconds());
            buffer.clear();
            render(buffer);
            presenter.accept(buffer);
            if (step == LevelPreviewExample.PAINT_STEP)
            {
                map.set(LevelPreviewExample.COLUMN, 0, LevelPreviewExample.TILE, 0);
            }
            if (step == LevelPreviewExample.REMOVE_STEP)
            {
                world.remove(objects[0]);
                world.flush();
            }
        }
    }

    /**
     * Advances the animations of the tiles and the sprites, the drift of the backgrounds and the particles.
     *
     * @param seconds The step, in seconds.
     */
    private void update(double seconds)
    {
        for (final TileMap map : maps.getLayers().getMaps())
        {
            map.update(seconds);
        }
        for (final AnimatedSprite sprite : sprites)
        {
            sprite.update(seconds);
        }
        for (final Background background : backgrounds)
        {
            background.update(seconds);
        }
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
    }

    /**
     * Draws a frame: the backgrounds, the tile map, the sprites of the objects alive, the particles, the shapes.
     *
     * @param buffer The buffer of the frame.
     */
    private void render(CommandBuffer buffer)
    {
        view.sample(camera, ALPHA);
        final int x = view.getPixelX();
        final int y = view.getPixelY();
        for (final Background background : backgrounds)
        {
            background.render(buffer, x, y, width, height);
        }
        maps.getLayers().getMaps().get(0).render(buffer, x, y, width, height);
        for (int i = 0; i < objects.length; i++)
        {
            if (world.isAlive(objects[i]))
            {
                final Transformable position = transformables.get(objects[i]);
                sprites.get(i).render(buffer, view.toScreenX(position.getX()), view.toScreenY(position.getY()));
            }
        }
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(buffer, view.getScale(), view.getOffsetX(), view.getOffsetY(), ALPHA);
        }
        boxes.draw(buffer, view, width, height, ALPHA);
        outlines.draw(buffer, view, width, height, ALPHA);
    }

    /**
     * Releases the maps, the images, the emitters and the shapes.
     */
    void close()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.close();
        }
        for (final Background background : backgrounds)
        {
            background.close();
        }
        maps.getLayers().close();
        group.release();
        shapes.close();
    }
}
