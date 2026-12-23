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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.ecs.ObjectListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of {@link DepthObjects}: the place of an attached object written into the layer, interpolated on the three
 * axes, with the anchor of its trait; an object attached before it is alive or before it has its traits; an object
 * removed from the world or losing a trait leaving the layer; detaching, clearing, the handles and what the feed
 * leaves to the game; growth; the refused arguments and a position the layer refuses (REQ-DEPTH-004, ADR-0250,
 * ADR-0254).
 *
 * <p>
 * The frame is 320 by 180 pixels and the view 20 meters wide: 16 pixels per meter at the reference depth of 20 m,
 * vanishing point {@code (160, 90)}. The sprite is an image of 16 by 32 pixels with its pivot at its center, so an
 * object anchored by its center is drawn with its pivot on its projected point.
 * </p>
 */
final class DepthObjectsTest
{
    /** Key of the image: 16 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/asteroid.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Capacity of the layer and so of the feed. */
    private static final int CAPACITY = 4;

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The depths. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);
    /** The image. */
    private Image image;
    /** The sprite. */
    private Sprite sprite;
    /** Another sprite of the same image. */
    private Sprite other;
    /** The layer. */
    private DepthLayer layer;
    /** The feed. */
    private DepthObjects objects;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    DepthObjectsTest()
    {
        super();
    }

    /**
     * Loads the image and creates the layer, its feed and the commands.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        sprite = new Sprite(image);
        other = new Sprite(image);
        layer = new DepthLayer(new Projection(WIDTH, HEIGHT, 20.0), CAPACITY);
        objects = new DepthObjects(world, transformables, depths, layer);
        commands = new CommandBuffer(WIDTH, HEIGHT, 16);
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        image.release();
    }

    /**
     * Requests an object at a place, its previous place equal to it.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @param z The depth, in meters.
     * @return The object ID, pending until the flush.
     */
    private long create(double x, double y, double z)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final Depth depth = depths.add(id);
        depth.setZ(z);
        depth.setPreviousZ(z);
        return id;
    }

    /**
     * Draws the layer into cleared commands.
     *
     * @return The number of commands written.
     */
    private int render()
    {
        commands.clear();
        layer.render(commands);
        return commands.size();
    }

    /**
     * Checks the place of an object of the layer.
     *
     * @param handle The handle.
     * @param x The expected horizontal position.
     * @param y The expected vertical position.
     * @param z The expected depth.
     */
    private void assertPlace(int handle, double x, double y, double z)
    {
        assertEquals(x, layer.getX(handle));
        assertEquals(y, layer.getY(handle));
        assertEquals(z, layer.getZ(handle));
    }

    /**
     * An attached object is drawn by its sprite at its place: its center on its projected point, at the scale of its
     * depth. At {@code (2, 1, 10)} the scale is {@code 2}, so the point is {@code (160 + 2 * 32, 90 - 1 * 32)}.
     */
    @Test
    void testAttachedObjectIsDrawn()
    {
        final long asteroid = create(2.0, 1.0, 10.0);
        world.flush();

        final int handle = objects.attach(asteroid, sprite);

        assertTrue(objects.isAttached(asteroid));
        assertEquals(handle, objects.getHandle(asteroid));
        assertEquals(1, objects.size());
        assertEquals(1, layer.size());
        assertSame(sprite, layer.getSprite(handle));
        assertFalse(layer.isVisible(handle));
        assertEquals(0, render());

        objects.update(1.0);

        assertTrue(layer.isVisible(handle));
        assertPlace(handle, 2.0, 1.0, 10.0);
        assertEquals(0.5, layer.getAnchorX(handle));
        assertEquals(0.5, layer.getAnchorY(handle));
        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(224.0F, command.getX());
        assertEquals(58.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
    }

    /**
     * The place written is {@code previous + (current - previous) * alpha} on the three axes: the start of the step at
     * {@code 0}, a quarter of the way at {@code 0.25}.
     */
    @Test
    void testInterpolation()
    {
        final long asteroid = create(4.0, 2.0, 20.0);
        world.flush();
        transformables.get(asteroid).setPreviousPosition(0.0, -2.0);
        depths.get(asteroid).setPreviousZ(40.0);
        final int handle = objects.attach(asteroid, sprite);

        objects.update(0.0);

        assertPlace(handle, 0.0, -2.0, 40.0);

        objects.update(0.25);

        assertPlace(handle, 1.0, -1.0, 35.0);

        objects.update(1.0);

        assertPlace(handle, 4.0, 2.0, 20.0);
    }

    /**
     * The anchor of the trait is written at each update: an object placed by its feet stands on its point, and a
     * change of the anchor is followed. With the anchor at the middle of the bottom, the pivot of the sprite, its
     * center, is drawn half a picture above the point: {@code 90 - 16} at the scale {@code 1}.
     */
    @Test
    void testAnchorOfTheTrait()
    {
        final long pillar = create(0.0, 0.0, 20.0);
        world.flush();
        depths.get(pillar).setAnchor(0.5, 1.0);
        final int handle = objects.attach(pillar, sprite);

        objects.update(1.0);

        assertEquals(0.5, layer.getAnchorX(handle));
        assertEquals(1.0, layer.getAnchorY(handle));
        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(160.0F, command.getX());
        assertEquals(74.0F, command.getY());

        depths.get(pillar).setAnchor(0.0, 0.0);
        objects.update(1.0);

        assertEquals(0.0, layer.getAnchorX(handle));
        assertEquals(0.0, layer.getAnchorY(handle));
    }

    /**
     * An object attached as soon as it is created, before the flush, stays hidden while it is not alive, and is drawn
     * from the first update after the flush.
     */
    @Test
    void testAttachedBeforeTheFlush()
    {
        final long asteroid = create(1.0, 0.0, 20.0);
        final int handle = objects.attach(asteroid, sprite);

        objects.update(0.5);

        assertTrue(objects.isAttached(asteroid));
        assertFalse(layer.isVisible(handle));
        assertEquals(0, render());

        world.flush();
        objects.update(0.5);

        assertTrue(layer.isVisible(handle));
        assertPlace(handle, 1.0, 0.0, 20.0);
        assertEquals(1, render());
    }

    /**
     * An alive object attached before it has its two traits stays hidden, and is drawn from the first update that
     * finds both.
     */
    @Test
    void testTraitAddedLater()
    {
        final long asteroid = world.create();
        transformables.add(asteroid).setPosition(3.0, 0.0);
        world.flush();
        final int handle = objects.attach(asteroid, sprite);

        objects.update(1.0);

        assertFalse(layer.isVisible(handle));
        assertEquals(1, objects.size());

        depths.add(asteroid).setZ(30.0);
        objects.update(1.0);

        assertFalse(layer.isVisible(handle));

        world.flush();
        objects.update(1.0);

        assertTrue(layer.isVisible(handle));
        assertPlace(handle, 3.0, 0.0, 30.0);
    }

    /**
     * An object removed from the world is drawn until the flush that removes it, and leaves the layer and the feed at
     * the next update; the other objects keep their handles and their places.
     */
    @Test
    void testRemovedObjectLeaves()
    {
        final long first = create(-1.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 30.0);
        world.flush();
        final int firstHandle = objects.attach(first, sprite);
        final int secondHandle = objects.attach(second, sprite);
        objects.update(1.0);

        assertEquals(2, render());

        world.remove(first);
        objects.update(1.0);

        assertEquals(2, objects.size());
        assertEquals(2, render());

        world.flush();
        objects.update(1.0);

        assertFalse(objects.isAttached(first));
        assertTrue(objects.isAttached(second));
        assertEquals(1, objects.size());
        assertEquals(1, layer.size());
        assertEquals(secondHandle, objects.getHandle(second));
        assertPlace(secondHandle, 1.0, 0.0, 30.0);
        assertEquals(1, render());
        assertThrows(IllegalArgumentException.class, () -> objects.getHandle(first));
        assertThrows(IllegalArgumentException.class, () -> layer.getX(firstHandle));
    }

    /**
     * A drawn object that loses its depth or its position leaves the layer and the feed at the next update, although
     * it is still alive.
     */
    @Test
    void testLostTraitLeaves()
    {
        final long flat = create(0.0, 0.0, 20.0);
        final long placeless = create(1.0, 0.0, 20.0);
        final long kept = create(2.0, 0.0, 20.0);
        world.flush();
        objects.attach(flat, sprite);
        objects.attach(placeless, sprite);
        objects.attach(kept, sprite);
        objects.update(1.0);

        depths.remove(flat);
        transformables.remove(placeless);
        world.flush();
        objects.update(1.0);

        assertTrue(world.isAlive(flat));
        assertFalse(objects.isAttached(flat));
        assertFalse(objects.isAttached(placeless));
        assertTrue(objects.isAttached(kept));
        assertEquals(1, objects.size());
        assertEquals(1, layer.size());
    }

    /**
     * An object attached and removed before its first flush is created and removed by that flush, and never alive: it
     * leaves at the next update, like an object that lived between two updates only.
     */
    @Test
    void testRemovedBeforeItsFlushLeaves()
    {
        final long ghost = create(0.0, 0.0, 20.0);
        final long brief = create(1.0, 0.0, 20.0);
        objects.attach(ghost, sprite);
        objects.attach(brief, sprite);
        world.remove(ghost);
        world.flush();

        assertFalse(world.isAlive(ghost));
        assertTrue(world.isAlive(brief));

        world.remove(brief);
        world.flush();
        objects.update(1.0);

        assertFalse(objects.isAttached(ghost));
        assertFalse(objects.isAttached(brief));
        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * The ID of an object already removed, or one that never named an object of the world, is neither alive nor
     * pending: attached, it is hidden until the first update, which takes it out (ADR-0299).
     */
    @Test
    void testIdOfNoObjectLeaves()
    {
        final long removed = create(0.0, 0.0, 20.0);
        world.flush();
        world.remove(removed);
        world.flush();
        final int handle = objects.attach(removed, sprite);
        objects.attach(Long.MAX_VALUE, other);

        assertTrue(objects.isAttached(removed));
        assertFalse(layer.isVisible(handle));
        assertEquals(2, layer.size());

        objects.update(1.0);

        assertFalse(objects.isAttached(removed));
        assertFalse(objects.isAttached(Long.MAX_VALUE));
        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * An object attached before its flush, which lived several steps between two frames and was removed before the
     * frame, leaves at that frame without ever being drawn; one attached before its flush and still waiting through
     * several updates stays hidden.
     */
    @Test
    void testLivedBetweenTwoFramesLeaves()
    {
        final long brief = create(0.0, 0.0, 20.0);
        objects.attach(brief, sprite);
        objects.update(1.0);
        world.flush();
        world.flush();
        world.remove(brief);
        world.flush();
        final long waiting = create(1.0, 0.0, 20.0);
        final int handle = objects.attach(waiting, sprite);

        objects.update(1.0);
        objects.update(1.0);

        assertFalse(objects.isAttached(brief));
        assertTrue(objects.isAttached(waiting));
        assertFalse(layer.isVisible(handle));
        assertEquals(1, layer.size());
    }

    /**
     * The feed follows the objects that wait for their flush whatever happens to the others meanwhile: some detached
     * while waiting, the feed cleared while some wait, then new ones attached. Each object that becomes alive is drawn,
     * and each one removed leaves.
     */
    @Test
    void testWaitingObjectsDetachedAndCleared()
    {
        final long first = create(0.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 20.0);
        objects.attach(first, sprite);
        objects.attach(second, sprite);
        objects.detach(first);
        objects.detach(second);
        world.flush();
        objects.update(1.0);

        assertEquals(0, objects.size());

        final long third = create(2.0, 0.0, 20.0);
        final long fourth = create(3.0, 0.0, 20.0);
        objects.attach(third, sprite);
        objects.attach(fourth, sprite);
        objects.clear();
        world.flush();
        objects.update(1.0);

        assertEquals(0, objects.size());
        assertEquals(0, layer.size());

        final long fifth = create(4.0, 0.0, 20.0);
        final long sixth = create(5.0, 0.0, 20.0);
        final int fifthHandle = objects.attach(fifth, sprite);
        objects.attach(sixth, sprite);
        objects.attach(third, sprite);
        world.remove(sixth);
        world.flush();
        objects.update(1.0);

        assertTrue(layer.isVisible(fifthHandle));
        assertFalse(objects.isAttached(sixth));
        assertTrue(layer.isVisible(objects.getHandle(third)));
        assertEquals(2, objects.size());
        assertEquals(2, render());

        final long seventh = create(6.0, 0.0, 20.0);
        objects.attach(seventh, sprite);
        world.flush();
        objects.update(1.0);

        assertEquals(3, render());
    }

    /**
     * A listener of the world may attach an object at the event of its creation, while other objects wait for their
     * flush and objects that are not attached become alive: each attached object is drawn at the next update.
     */
    @Test
    void testAttachedByAListenerOfTheWorld()
    {
        final long[] late = new long[1];
        world.addObjectListener(new ObjectListener()
        {
            @Override
            public void onCreated(long objectId)
            {
                if (objectId == late[0])
                {
                    objects.attach(objectId, other);
                }
            }
        });
        final long first = create(0.0, 0.0, 20.0);
        objects.attach(first, sprite);
        final long stranger = create(1.0, 0.0, 20.0);
        late[0] = create(2.0, 0.0, 20.0);
        final long last = create(3.0, 0.0, 20.0);
        objects.attach(last, sprite);

        world.flush();
        objects.update(1.0);

        assertFalse(objects.isAttached(stranger));
        assertTrue(objects.isAttached(late[0]));
        assertSame(other, layer.getSprite(objects.getHandle(late[0])));
        assertEquals(3, objects.size());
        assertEquals(3, render());

        world.remove(late[0]);
        world.remove(last);
        world.flush();
        objects.update(1.0);

        assertEquals(1, objects.size());
        assertEquals(1, render());
    }

    /**
     * A listener of the world may attach, at the event of an object, other objects that still wait for their flush in
     * that same flush. One removed before its flush leaves at the first update, and one that lives is drawn.
     */
    @Test
    void testWaitingObjectsAttachedByAListenerOfTheWorld()
    {
        final long[] created = new long[3];
        world.addObjectListener(new ObjectListener()
        {
            @Override
            public void onCreated(long objectId)
            {
                if (objectId == created[0])
                {
                    objects.attach(created[1], sprite);
                    objects.attach(created[2], other);
                }
            }
        });
        created[0] = create(0.0, 0.0, 20.0);
        created[1] = create(1.0, 0.0, 20.0);
        created[2] = create(2.0, 0.0, 20.0);
        world.remove(created[1]);

        world.flush();

        assertTrue(objects.isAttached(created[1]));
        assertTrue(objects.isAttached(created[2]));

        objects.update(1.0);

        assertFalse(objects.isAttached(created[1]));
        assertTrue(objects.isAttached(created[2]));
        assertEquals(1, objects.size());
        assertEquals(1, layer.size());
        assertEquals(1, render());
        assertPlace(objects.getHandle(created[2]), 2.0, 0.0, 20.0);

        world.remove(created[2]);
        world.flush();
        objects.update(1.0);

        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * An object that is alive when attached and removed from the world before any update leaves at the first update
     * after the flush: it was never drawn, and nothing stays behind.
     */
    @Test
    void testRemovedBeforeAnyUpdateLeaves()
    {
        final long asteroid = create(0.0, 0.0, 20.0);
        world.flush();
        objects.attach(asteroid, sprite);
        world.remove(asteroid);
        world.flush();

        objects.update(1.0);

        assertFalse(objects.isAttached(asteroid));
        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * An object that never had its two traits leaves when it is removed from the world, whether it was alive when
     * attached or became alive later.
     */
    @Test
    void testRemovedWithoutTraitsLeaves()
    {
        final long alive = world.create();
        world.flush();
        final long pending = world.create();
        transformables.add(pending);
        final int aliveHandle = objects.attach(alive, sprite);
        final int pendingHandle = objects.attach(pending, sprite);

        objects.update(1.0);
        world.flush();
        objects.update(1.0);

        assertEquals(2, objects.size());
        assertFalse(layer.isVisible(aliveHandle));
        assertFalse(layer.isVisible(pendingHandle));
        assertEquals(0, render());

        world.remove(alive);
        world.remove(pending);
        world.flush();
        objects.update(1.0);

        assertFalse(objects.isAttached(alive));
        assertFalse(objects.isAttached(pending));
        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * Detaching takes an object out of the layer at once, the others keeping their handles; detaching it again, an
     * object never attached or a value that is no ID changes nothing.
     */
    @Test
    void testDetach()
    {
        final long first = create(0.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 20.0);
        final long third = create(2.0, 0.0, 20.0);
        final long stranger = create(3.0, 0.0, 20.0);
        world.flush();
        final int firstHandle = objects.attach(first, sprite);
        objects.attach(second, sprite);
        final int thirdHandle = objects.attach(third, sprite);
        objects.update(1.0);

        objects.detach(second);

        assertFalse(objects.isAttached(second));
        assertEquals(2, objects.size());
        assertEquals(2, layer.size());
        assertEquals(firstHandle, objects.getHandle(first));
        assertEquals(thirdHandle, objects.getHandle(third));

        objects.detach(second);
        objects.detach(stranger);
        objects.detach(World.NO_OBJECT);
        objects.detach(-7L);
        objects.update(1.0);

        assertEquals(2, objects.size());
        assertEquals(2, render());
        assertPlace(thirdHandle, 2.0, 0.0, 20.0);
    }

    /**
     * A game that removes the handle of an attached object from the layer itself gets the refusal of the layer from
     * the update, then from the detaching, which takes the object out of the feed all the same: the feed goes on with
     * the others.
     */
    @Test
    void testHandleRemovedFromTheLayerByTheGame()
    {
        final long first = create(0.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 20.0);
        final long third = create(2.0, 0.0, 20.0);
        world.flush();
        objects.attach(first, sprite);
        final int handle = objects.attach(second, sprite);
        final int thirdHandle = objects.attach(third, sprite);
        objects.update(1.0);
        layer.remove(handle);

        assertThrows(IllegalArgumentException.class, () -> objects.update(1.0));
        assertTrue(objects.isAttached(second));
        assertThrows(IllegalArgumentException.class, () -> objects.detach(second));

        assertFalse(objects.isAttached(second));
        assertEquals(2, objects.size());

        transformables.get(third).setPosition(5.0, 0.0);
        objects.update(1.0);

        assertEquals(2, render());
        assertPlace(thirdHandle, 5.0, 0.0, 20.0);
    }

    /**
     * Objects that are gone leave the feed whatever the layer answers: when the game removed the handles of two of
     * them from the layer itself, the update removes the handle the layer still knows, then throws the first refusal
     * of the layer with the other one suppressed, and the feed goes on with the objects that live, in their order.
     */
    @Test
    void testGoneObjectsWhoseHandlesWereRemovedByTheGame()
    {
        final long[] ids = new long[6];
        final int[] handles = new int[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = create(i, 0.0, 20.0 + i);
        }
        world.flush();
        for (int i = 0; i < ids.length; i++)
        {
            handles[i] = objects.attach(ids[i], sprite);
        }
        objects.update(1.0);
        world.remove(ids[1]);
        world.remove(ids[3]);
        world.remove(ids[4]);
        world.flush();
        layer.remove(handles[1]);
        layer.remove(handles[4]);

        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                              () -> objects.update(1.0));

        assertEquals(1, refused.getSuppressed().length);
        assertEquals(3, objects.size());
        assertEquals(3, layer.size());
        for (final int kept : new int[]
        {
            0, 2, 5
        })
        {
            assertTrue(objects.isAttached(ids[kept]));
            assertEquals(handles[kept], objects.getHandle(ids[kept]));
        }

        objects.update(1.0);

        assertEquals(3, render());
        assertPlace(handles[5], 5.0, 0.0, 25.0);
    }

    /**
     * A game that clears the layer before the feed gets the refusal of the layer from the clearing of the feed, which
     * empties the feed all the same: the feed then takes other objects as a new one.
     */
    @Test
    void testLayerClearedBeforeTheFeed()
    {
        final long first = create(0.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 20.0);
        objects.attach(first, sprite);
        objects.attach(second, sprite);
        world.flush();
        objects.update(1.0);
        layer.clear();

        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, objects::clear);

        assertEquals(1, refused.getSuppressed().length);
        assertEquals(0, objects.size());
        assertFalse(objects.isAttached(first));

        objects.clear();
        final long third = create(2.0, 0.0, 20.0);
        objects.attach(third, sprite);
        world.flush();
        objects.update(1.0);

        assertEquals(1, objects.size());
        assertEquals(1, render());
    }

    /**
     * Attaching an attached object again changes its sprite and nothing else: the same handle, still drawn at its
     * place.
     */
    @Test
    void testAttachAgainChangesTheSprite()
    {
        final long asteroid = create(1.0, 2.0, 30.0);
        world.flush();
        final int handle = objects.attach(asteroid, sprite);
        objects.update(1.0);

        assertEquals(handle, objects.attach(asteroid, other));

        assertSame(other, layer.getSprite(handle));
        assertEquals(1, objects.size());
        assertEquals(1, layer.size());
        assertTrue(layer.isVisible(handle));
        assertPlace(handle, 1.0, 2.0, 30.0);
    }

    /**
     * The scale, the tint, the alpha and, once the object is drawn, the visibility set through the handle are the
     * game's: an update leaves them.
     */
    @Test
    void testValuesOfTheGameAreKept()
    {
        final long asteroid = create(0.0, 0.0, 20.0);
        world.flush();
        final int handle = objects.attach(asteroid, sprite);
        layer.setScale(handle, 2.0, -1.5);
        layer.setTint(handle, 0xFF804020);
        layer.setAlpha(handle, 0.5);

        objects.update(1.0);

        assertEquals(2.0, layer.getScaleX(handle));
        assertEquals(-1.5, layer.getScaleY(handle));
        assertEquals(0xFF804020, layer.getTint(handle));
        assertEquals(0.5, layer.getAlpha(handle));
        assertTrue(layer.isVisible(handle));

        layer.setVisible(handle, false);
        objects.update(1.0);

        assertFalse(layer.isVisible(handle));
        assertTrue(objects.isAttached(asteroid));
    }

    /**
     * The feed finds each object whatever the order its objects were attached in, grows beyond the capacity of the
     * layer, and still does after objects in the middle left.
     */
    @Test
    void testManyObjectsInAnyOrder()
    {
        final int count = 23;
        final long[] ids = new long[count];
        for (int i = 0; i < count; i++)
        {
            ids[i] = create(i, -i, 20.0 + i);
        }
        world.flush();
        final int[] handles = new int[count];
        for (int i = 0; i < count; i++)
        {
            final int shuffled = i * 7 % count;
            handles[shuffled] = objects.attach(ids[shuffled], sprite);
        }
        objects.update(1.0);

        assertEquals(count, objects.size());
        assertEquals(count, layer.size());
        for (int i = 0; i < count; i++)
        {
            assertEquals(handles[i], objects.getHandle(ids[i]));
            assertPlace(handles[i], i, -i, 20.0 + i);
        }

        for (int i = 0; i < count; i += 3)
        {
            world.remove(ids[i]);
        }
        objects.detach(ids[10]);
        world.flush();
        objects.update(1.0);

        assertEquals(count - 8 - 1, objects.size());
        for (int i = 0; i < count; i++)
        {
            final boolean left = i % 3 == 0 || i == 10;

            assertEquals(!left, objects.isAttached(ids[i]));
            if (!left)
            {
                assertEquals(handles[i], objects.getHandle(ids[i]));
                assertPlace(handles[i], i, -i, 20.0 + i);
            }
        }
    }

    /**
     * An object created after another was removed takes its place in the world under a new ID: the old ID leaves the
     * feed, and the new object is not attached until the game attaches it.
     */
    @Test
    void testIdGivenAgainByTheWorld()
    {
        final long old = create(0.0, 0.0, 20.0);
        world.flush();
        objects.attach(old, sprite);
        objects.update(1.0);
        world.remove(old);
        world.flush();
        final long young = create(5.0, 0.0, 50.0);
        world.flush();

        objects.update(1.0);

        assertFalse(objects.isAttached(old));
        assertFalse(objects.isAttached(young));
        assertEquals(0, layer.size());

        final int handle = objects.attach(young, sprite);
        objects.update(1.0);

        assertPlace(handle, 5.0, 0.0, 50.0);
    }

    /**
     * Clearing takes every attached object out of the layer and leaves the objects the game added itself, which an
     * update never moves; the feed is used again afterwards.
     */
    @Test
    void testClearLeavesTheObjectsOfTheGame()
    {
        final int scenery = layer.add(sprite, -3.0, 0.0, 26.0);
        final long first = create(0.0, 0.0, 20.0);
        final long second = create(1.0, 0.0, 20.0);
        world.flush();
        objects.attach(first, sprite);
        objects.attach(second, sprite);
        objects.update(1.0);

        assertEquals(3, layer.size());
        assertPlace(scenery, -3.0, 0.0, 26.0);

        objects.clear();

        assertEquals(0, objects.size());
        assertEquals(1, layer.size());
        assertFalse(objects.isAttached(first));
        assertPlace(scenery, -3.0, 0.0, 26.0);

        final int handle = objects.attach(second, sprite);
        objects.update(1.0);

        assertEquals(1, objects.size());
        assertPlace(handle, 1.0, 0.0, 20.0);
    }

    /**
     * A {@code null} argument, a value that is no object ID and an object that is not attached are refused, and
     * nothing is changed.
     */
    @Test
    void testInvalidArguments()
    {
        final long asteroid = create(0.0, 0.0, 20.0);
        world.flush();

        assertThrows(IllegalArgumentException.class, () -> new DepthObjects(null, transformables, depths, layer));
        assertThrows(IllegalArgumentException.class, () -> new DepthObjects(world, null, depths, layer));
        assertThrows(IllegalArgumentException.class, () -> new DepthObjects(world, transformables, null, layer));
        assertThrows(IllegalArgumentException.class, () -> new DepthObjects(world, transformables, depths, null));
        assertThrows(IllegalArgumentException.class, () -> objects.attach(World.NO_OBJECT, sprite));
        assertThrows(IllegalArgumentException.class, () -> objects.attach(-3L, sprite));
        assertThrows(IllegalArgumentException.class, () -> objects.attach(asteroid, null));
        assertThrows(IllegalArgumentException.class, () -> objects.getHandle(asteroid));
        assertFalse(objects.isAttached(asteroid));
        assertFalse(objects.isAttached(World.NO_OBJECT));
        assertEquals(0, objects.size());
        assertEquals(0, layer.size());
    }

    /**
     * An interpolation factor outside {@code [0, 1]} is refused before anything is written.
     *
     * @param alpha The factor.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.001, 1.001, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testAlphaOutsideItsRange(double alpha)
    {
        final long asteroid = create(1.0, 1.0, 20.0);
        world.flush();
        final int handle = objects.attach(asteroid, sprite);
        objects.update(1.0);
        transformables.get(asteroid).setPosition(9.0, 9.0);

        assertThrows(IllegalArgumentException.class, () -> objects.update(alpha));
        assertPlace(handle, 1.0, 1.0, 20.0);
    }

    /**
     * A position between two that overflows is not finite, refused by the layer: the update fails, the object keeps its last place, the
     * object that was gone before it has left, and once the position is finite again the feed goes on.
     */
    @Test
    void testPositionNotFinite()
    {
        final long gone = create(0.0, 0.0, 20.0);
        final long broken = create(1.0, 0.0, 20.0);
        final long after = create(2.0, 0.0, 20.0);
        world.flush();
        objects.attach(gone, sprite);
        final int brokenHandle = objects.attach(broken, sprite);
        final int afterHandle = objects.attach(after, sprite);
        objects.update(1.0);
        world.remove(gone);
        world.flush();
        transformables.get(broken).place(-Double.MAX_VALUE, 0.0);
        transformables.get(broken).setPosition(Double.MAX_VALUE, 0.0);
        transformables.get(after).setPosition(4.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> objects.update(0.5));

        assertFalse(objects.isAttached(gone));
        assertEquals(2, objects.size());
        assertEquals(2, layer.size());
        assertPlace(brokenHandle, 1.0, 0.0, 20.0);
        assertPlace(afterHandle, 2.0, 0.0, 20.0);

        transformables.get(broken).setPosition(3.0, 0.0);
        objects.update(1.0);

        assertPlace(brokenHandle, 3.0, 0.0, 20.0);
        assertPlace(afterHandle, 4.0, 0.0, 20.0);
    }
}
