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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthOrder}: the farthest first and ties in order of addition, on orders that are right, nearly
 * right (the insertion sort) and shuffled (the merge sort), against a reference sort; removed objects leaving at the
 * update, a handle given again taking back its entry, the clearing and the growth (REQ-DEPTH-002, ADR-0250,
 * ADR-0252).
 */
final class DepthOrderTest
{
    /** Key of the image of the sprite that marks a live handle. */
    private static final ResourceKey IMAGE = new ResourceKey("images/dot.png");
    /** Multiplier of the fixed sequence of the shuffles (Knuth, MMIX). */
    private static final long MULTIPLIER = 6_364_136_223_846_793_005L;
    /** Increment of the fixed sequence of the shuffles. */
    private static final long INCREMENT = 1_442_695_040_888_963_407L;

    /** Sprites by handle: {@code null} for a removed object. */
    private Sprite[] sprites;
    /** Depths by handle. */
    private double[] depths;
    /** Orders of addition by handle. */
    private long[] serials;
    /** The order under test. */
    private DepthOrder order;
    /** The sprite of every live handle. */
    private Sprite sprite;
    /** The image of the sprite. */
    private Image image;
    /** The next order of addition. */
    private long serial;
    /** The state of the fixed sequence of the shuffles. */
    private long state;

    /**
     * Creates the test.
     */
    DepthOrderTest()
    {
        super();
    }

    /**
     * Creates an order and the arrays of its objects.
     *
     * @param capacity The capacity.
     */
    private void create(int capacity)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(1, 1, new int[1]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        sprite = new Sprite(image);
        sprites = new Sprite[capacity];
        depths = new double[capacity];
        serials = new long[capacity];
        order = new DepthOrder(capacity);
        serial = 0L;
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
     * Adds an object.
     *
     * @param handle The handle.
     * @param depth The depth.
     */
    private void add(int handle, double depth)
    {
        sprites[handle] = sprite;
        depths[handle] = depth;
        serials[handle] = serial;
        serial++;
        order.add(handle);
    }

    /**
     * Removes an object.
     *
     * @param handle The handle.
     */
    private void remove(int handle)
    {
        sprites[handle] = null;
        order.remove();
    }

    /**
     * Updates the order and returns it.
     *
     * @return The handles in draw order, as text.
     */
    private String updated()
    {
        order.update(sprites, depths, serials);
        final StringBuilder text = new StringBuilder();
        for (int rank = 0; rank < order.size(); rank++)
        {
            text.append(order.get(rank)).append(' ');
        }
        return text.toString().trim();
    }

    /**
     * Returns the next value of a fixed sequence that looks shuffled (a linear congruential generator): the same
     * values at each run.
     *
     * @param bound The bound, positive.
     * @return The value, from {@code 0} to the bound excluded.
     */
    private int next(int bound)
    {
        state = state * MULTIPLIER + INCREMENT;
        return (int) ((state >>> 33) % bound);
    }

    /**
     * Returns the order a reference sort gives to the live handles.
     *
     * @return The handles by decreasing depth then order of addition, as text.
     */
    private String expected()
    {
        final List<Integer> handles = new ArrayList<>();
        for (int handle = 0; handle < sprites.length; handle++)
        {
            if (sprites[handle] != null)
            {
                handles.add(Integer.valueOf(handle));
            }
        }
        // Adding 0.0 turns -0.0 into 0.0: both zeros are one depth, as for the order under test.
        handles.sort(Comparator.<Integer>comparingDouble(handle -> 0.0 - depths[handle.intValue()])
                               .thenComparingLong(handle -> serials[handle.intValue()]));
        final StringBuilder text = new StringBuilder();
        for (final Integer handle : handles)
        {
            text.append(handle).append(' ');
        }
        return text.toString().trim();
    }

    /**
     * The farthest object comes first, whatever the order of addition, and an empty order stays empty.
     */
    @Test
    void testFarthestFirst()
    {
        create(8);

        assertEquals("", updated());

        add(0, 5.0);
        add(1, 30.0);
        add(2, -4.0);
        add(3, 12.0);

        assertEquals("1 3 0 2", updated());
        assertEquals(4, order.size());
    }

    /**
     * Objects at the same depth keep their order of addition, also after one of them moved away and back: it keeps
     * its place among them.
     */
    @Test
    void testTiesInOrderOfAddition()
    {
        create(8);
        add(3, 10.0);
        add(0, 10.0);
        add(2, 10.0);
        add(1, 20.0);

        assertEquals("1 3 0 2", updated());

        depths[0] = 50.0;
        order.moved();

        assertEquals("0 1 3 2", updated());

        depths[0] = 10.0;
        order.moved();

        assertEquals("1 3 0 2", updated());
    }

    /**
     * An object that moves in depth takes its new place at the next update; without the notice the order is kept as
     * it was, since it does not look at the depths again.
     */
    @Test
    void testMoved()
    {
        create(4);
        add(0, 1.0);
        add(1, 2.0);
        add(2, 3.0);

        assertEquals("2 1 0", updated());

        depths[0] = 2.5;

        assertEquals("2 1 0", updated());

        order.moved();

        assertEquals("2 0 1", updated());
    }

    /**
     * Removed objects leave the order at the update, the others keeping theirs.
     */
    @Test
    void testRemove()
    {
        create(8);
        for (int handle = 0; handle < 6; handle++)
        {
            add(handle, handle * 2.0);
        }

        assertEquals("5 4 3 2 1 0", updated());

        remove(4);
        remove(0);
        remove(5);

        assertEquals("3 2 1", updated());
        assertEquals(3, order.size());

        remove(3);
        remove(2);
        remove(1);

        assertEquals("", updated());
    }

    /**
     * A handle removed and given again before the update takes back its entry, once, at its new depth and after the
     * objects added before it at that depth.
     */
    @Test
    void testHandleGivenAgain()
    {
        create(4);
        add(0, 10.0);
        add(1, 20.0);
        add(2, 30.0);
        updated();

        remove(2);
        add(2, 20.0);

        assertEquals("1 2 0", updated());
        assertEquals(3, order.size());

        remove(1);
        remove(0);
        add(0, 20.0);

        assertEquals("2 0", updated());
    }

    /**
     * Clearing empties the order, and the same handles can be added again.
     */
    @Test
    void testClear()
    {
        create(4);
        add(0, 1.0);
        add(1, 2.0);
        remove(1);
        order.clear();
        sprites[0] = null;

        assertEquals("", updated());
        assertEquals(0, order.size());

        add(1, 1.0);
        add(0, 2.0);

        assertEquals("0 1", updated());
    }

    /**
     * A grown order keeps its entries and takes the new handles.
     */
    @Test
    void testGrow()
    {
        create(2);
        add(0, 1.0);
        add(1, 2.0);
        updated();

        order.grow(5);
        sprites = Arrays.copyOf(sprites, 5);
        depths = Arrays.copyOf(depths, 5);
        serials = Arrays.copyOf(serials, 5);
        add(4, 1.5);
        add(2, 9.0);
        add(3, 0.5);

        assertEquals("2 1 4 0 3", updated());
    }

    /**
     * The two zeros are one depth: objects at {@code 0.0} and {@code -0.0} are drawn in order of addition, between a
     * farther and a nearer object, and still are once one of them changes the sign of its zero.
     */
    @Test
    void testSignedZeros()
    {
        create(5);
        add(0, -0.0);
        add(1, 0.0);
        add(2, -1.0);
        add(3, -0.0);
        add(4, 1.0);

        assertEquals("4 0 1 3 2", updated());
        assertEquals(expected(), updated());

        depths[1] = -0.0;
        depths[0] = 0.0;
        order.moved();

        assertEquals("4 0 1 3 2", updated());
    }

    /**
     * Any shuffle of depths, with many ties, comes out as the reference sort gives it: small orders through the
     * insertion sort, large ones through the merge sort.
     *
     * @param count The number of objects.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, 2, 3, 7, 16, 17, 100, 1000, 2000
    })
    void testShuffled(int count)
    {
        create(count);
        state = count * 31L + 7L;
        for (int handle = 0; handle < count; handle++)
        {
            add(handle, next(count / 2 + 1));
        }

        assertEquals(expected(), updated());

        for (int round = 0; round < 3; round++)
        {
            for (int handle = 0; handle < count; handle++)
            {
                depths[handle] = next(count / 2 + 1) - count / 4;
            }
            order.moved();

            assertEquals(expected(), updated());
        }
    }

    /**
     * A few objects moving through an order that is otherwise right, objects leaving and handles given again, round
     * after round: the order stays that of the reference sort.
     */
    @Test
    void testNearlySorted()
    {
        final int count = 500;
        create(count);
        state = 42L;
        for (int handle = 0; handle < count; handle++)
        {
            add(handle, handle);
        }

        assertEquals(expected(), updated());

        for (int round = 0; round < 50; round++)
        {
            for (int move = 0; move < 3; move++)
            {
                final int handle = next(count);
                if (sprites[handle] == null)
                {
                    add(handle, next(count));
                }
                else if (next(4) == 0)
                {
                    remove(handle);
                }
                else
                {
                    depths[handle] = next(count);
                    order.moved();
                }
            }

            assertEquals(expected(), updated());
        }
    }

    /**
     * Reversing a sorted order, the worst case of the insertion sort, gives the reference order through the merge
     * sort, for a number of objects that is not a power of two.
     */
    @Test
    void testReversed()
    {
        final int count = 777;
        create(count);
        for (int handle = 0; handle < count; handle++)
        {
            add(handle, handle);
        }

        assertEquals(expected(), updated());

        for (int handle = 0; handle < count; handle++)
        {
            depths[handle] = -handle;
        }
        order.moved();

        assertEquals(expected(), updated());
        assertEquals(0, order.get(0));
        assertEquals(count - 1, order.get(count - 1));
    }
}
