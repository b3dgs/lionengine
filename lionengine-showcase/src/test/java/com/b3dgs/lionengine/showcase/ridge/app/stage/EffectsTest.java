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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests what the stage shows for the events of a match: the particles, the lights, the shake, the numbers, the dots of
 * the aim and the small map.
 */
final class EffectsTest
{
    /** Layer of the texts. */
    private static final int TEXT = 90;
    /** Layer of the small map. */
    private static final int MAP = 80;
    /** A blast in the air, horizontal place in meters. */
    private static final double X = 20.0;
    /** A blast in the air, vertical place in meters. */
    private static final double Y = 20.0;

    /** The rules. */
    private final Fixtures fixtures = new Fixtures();
    /** The renderer. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The resources. */
    private final Resources resources = PackagedResources.create(RidgeData.class);
    /** The images. */
    private final ImageCache cache = new ImageCache(resources, renderer.getTextureStore());
    /** The sheets of the font. */
    private final SheetGroup sheets = new SheetGroup(cache);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(StageCamera.WIDTH, StageCamera.HEIGHT, 512);
    /** The font. */
    private final BitmapFont font = new FontLoader(resources).load(sheets,
                                                                   new ResourceKey("fonts/proportional.fnt"));
    /** The text drawer. */
    private final GameText text = new GameText(font, TEXT, commands);
    /** The stage. */
    private final Stage stage = new Stage(resources, cache, renderer.getTextureStore(), fixtures.getData());
    /** The match. */
    private Match match = fixtures.start(5L, Landscape.FIELDS);

    /**
     * Releases the pictures, then the data.
     */
    @AfterEach
    void close()
    {
        stage.release();
        sheets.release();
        fixtures.close();
    }

    /**
     * Shows an event.
     *
     * @param kind The kind.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @param value The value.
     * @param crop The crop, {@code null} for none.
     * @param cart The cart.
     */
    private void show(EventKind kind, double x, double y, double value, Crop crop, int cart)
    {
        Fixtures.tell(match, kind, x, y, value, crop, cart);
        stage.show(0);
    }

    /**
     * Moves the stage.
     *
     * @param seconds The time, in seconds.
     */
    private void pass(double seconds)
    {
        for (int i = 0; i < Math.round(seconds / Fixtures.STEP); i++)
        {
            stage.update(Fixtures.STEP);
        }
    }

    /**
     * Draws a frame.
     *
     * @param layer A layer.
     * @return A copy of the commands of the layer.
     */
    private List<RenderCommand> frame(int layer)
    {
        commands.clear();
        stage.render(commands, text, 1.0);
        stage.renderNumbers(text);
        stage.renderMinimap(commands, MAP);
        return read(layer);
    }

    /**
     * Reads the commands of a layer.
     *
     * @param layer A layer.
     * @return A copy of the commands of the layer.
     */
    private List<RenderCommand> read(int layer)
    {
        final List<RenderCommand> found = new ArrayList<>();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            final RenderCommand command = new RenderCommand();
            commands.read(rank, command);
            if (command.getLayer() == layer)
            {
                found.add(command);
            }
        }
        return found;
    }

    /**
     * Returns the particles.
     *
     * @return The particles.
     */
    private Particles particles()
    {
        return stage.getExtras().particles();
    }

    /**
     * A blast plays the effect of its size at its place with a light that fades, spills its crop and shakes the view.
     *
     * @param radius The radius of the blast, in meters.
     * @param size The size of the effect.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.75, 0", "1.5, 1", "3, 2"
    })
    void testBlast(double radius, int size)
    {
        stage.start(match);
        frame(StageLayers.AIR);
        final double center = stage.getCenterX();
        show(EventKind.BLAST, X, Y, radius, Crop.APPLE, Events.NO_CART);
        for (int i = 0; i < 3; i++)
        {
            assertEquals(i == size ? 1 : 0, particles().getBlast(i).getPlaying());
        }
        final ParticleEmitter juice = particles().get(Particles.JUICE);
        assertEquals((int) (9 * radius), juice.getCount());
        assertEquals(X, juice.getX());
        pass(Fixtures.STEP);
        final List<RenderCommand> light = frame(StageLayers.AIR).stream()
                                                                .filter(c -> c.getBlend() == BlendMode.ADDITIVE)
                                                                .filter(c -> c.getSourceWidth() == 64)
                                                                .filter(c -> c.getPivotX() == 32.0F)
                                                                .toList();
        assertTrue(light.stream().anyMatch(c -> c.getTint() == 0xFFFFC070));
        assertNotEquals(center, stage.getCenterX());
        pass(2.5);
        assertEquals(0, juice.getCount());
        assertEquals(0, particles().getBlast(size).getCount());
        assertTrue(frame(StageLayers.AIR).stream().noneMatch(c -> c.getTint() == 0xFFFFC070));
        final double calm = stage.getCenterX();
        pass(0.1);
        assertEquals(calm, stage.getCenterX(), 1.0E-6);
    }

    /**
     * The other events throw what they are made of.
     *
     * @param kind The event.
     * @param part What it throws.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "HEAP, 0", "LOST, 2", "CRATE_LOST, 2", "FIRE, 3", "BOUNCE, 5", "CRATE_LANDED, 5", "SPLASH, 6", "SUNK, 6"
    })
    void testParts(EventKind kind, int part)
    {
        stage.start(match);
        assertEquals(0, particles().get(part).getCount());
        show(kind, X, Y, 1.5, Crop.CLOD, 0);
        assertTrue(particles().get(part).getCount() > 0);
        assertEquals(X, particles().get(part).getX());
    }

    /**
     * The wind of the match is the one of the particles, and brings more leaves as it grows.
     */
    @Test
    void testWind()
    {
        stage.start(match);
        Fixtures.setWind(match, 0);
        pass(Fixtures.STEP);
        final double calm = particles().get(Particles.LEAVES).getRateScale();
        assertEquals(0.0, particles().get(Particles.CLODS).getWindX());
        Fixtures.setWind(match, -Tuning.WIND_MOST);
        pass(Fixtures.STEP);
        assertTrue(particles().get(Particles.LEAVES).getRateScale() > 5.0 * calm);
        assertTrue(particles().get(Particles.CLODS).getWindX() < -3.0);
        assertTrue(particles().getBlast(1).getEmitter(0).getWindX() < -3.0);
        pass(3.0);
        assertTrue(particles().get(Particles.LEAVES).getCount() > 20);
    }

    /**
     * What a heap throws falls on the tiles of the match, where they are, and not through them.
     */
    @Test
    void testFloor()
    {
        stage.start(match);
        final double ground = match.getFloor(X, Tuning.HEIGHT - 1.0);
        assertTrue(ground > 0.0);
        show(EventKind.HEAP, X, ground + 1.0, 1.5, Crop.CLOD, 0);
        final ParticleEmitter clods = particles().get(Particles.CLODS);
        assertTrue(clods.getCount() > 0);
        int landed = 0;
        for (int step = 0; step < 240; step++)
        {
            stage.update(Fixtures.STEP);
            for (int i = 0; i < clods.getLandingCount(); i++)
            {
                assertEquals(match.getFloor(clods.getLandingX(i), clods.getLandingY(i) + Tuning.TILE / 2.0),
                             clods.getLandingY(i),
                             1.0E-9);
                landed++;
            }
        }
        assertTrue(landed > 0);
    }

    /**
     * On the bluffs by night each living cart has its lantern.
     */
    @Test
    void testLanterns()
    {
        match = fixtures.start(5L, Landscape.BLUFFS);
        stage.start(match);
        assertEquals(Tuning.CARTS, frame(StageLayers.AIR).stream().filter(c -> c.getTint() == 0xFFFFB050).count());
    }

    /**
     * The damage of a cart is shown over it for its time, then nothing, two at once one over the other.
     */
    @Test
    void testNumbers()
    {
        stage.start(match);
        final Cart cart = match.getCart(0);
        final Numbers numbers = stage.getExtras().numbers();
        final int others = frame(TEXT).size();
        show(EventKind.HURT, cart.getX(1.0), cart.getY(1.0), 62.0, Crop.APPLE, 0);
        assertEquals(1, numbers.getShown());
        // Two digits and their shadow, twice as large
        assertEquals(others + 4, frame(TEXT).size());
        assertEquals(4L, frame(TEXT).stream().filter(c -> c.getScaleX() == 2.0F).count());
        // The match alone, as it is drawn under the menu and under the pause, writes none
        commands.clear();
        stage.render(commands, text, 1.0);
        assertEquals(others, read(TEXT).size());
        show(EventKind.LAND, cart.getX(1.0), cart.getY(1.0), 7.0, null, 0);
        assertEquals(2, numbers.getShown());
        pass(Numbers.TIME - 0.1);
        assertEquals(2, numbers.getShown());
        pass(0.2);
        assertEquals(0, numbers.getShown());
        assertEquals(others, frame(TEXT).size());
        show(EventKind.PICKUP, cart.getX(1.0), cart.getY(1.0), 25.0, null, 0);
        show(EventKind.PICKUP, cart.getX(1.0), cart.getY(1.0), 2.0, Crop.CARROT, 0);
        assertEquals(1, numbers.getShown());
    }

    /**
     * The small map shows a dot by living cart and a ground that changes where a tile is dug.
     */
    @Test
    void testMinimap()
    {
        stage.start(match);
        final long dots = frame(MAP).stream().filter(c -> isCrew(c.getTint())).count();
        assertEquals(Tuning.CARTS, dots);
        assertTrue(frame(MAP).stream().allMatch(c -> c.getX() >= Minimap.X - 6 && c.getY() >= Minimap.Y - 6));
        final int before = stage.getExtras().minimap().getTexture();
        pass(0.2);
        assertEquals(before, stage.getExtras().minimap().getTexture());
        int row = 0;
        while (match.getMap().isEmpty(80, row))
        {
            row++;
        }
        match.getMap().clear(80, row);
        pass(0.2);
        assertNotEquals(before, stage.getExtras().minimap().getTexture());
        assertTrue(Stage.isOnMinimap(Minimap.X, Minimap.Y));
        assertFalse(Stage.isOnMinimap(Minimap.X + 400.0, Minimap.Y));
    }

    /**
     * Tells whether a color is the one of a crew on the small map.
     *
     * @param color The color.
     * @return {@code true} if so.
     */
    private static boolean isCrew(int color)
    {
        return color == Minimap.CREWS[0] || color == Minimap.CREWS[1];
    }

    /**
     * The computer that aims has no dots, even asked for.
     */
    @Test
    void testPreview()
    {
        stage.start(match);
        stage.setPreview(true, 0.0);
        fixtures.play(match, Phase.AIM);
        pass(Fixtures.STEP);
        final int count = stage.getExtras().preview().getCount();
        assertEquals(match.getSeat(match.getCrew()) == com.b3dgs.lionengine.showcase.ridge.Seat.PLAYER, count > 5);
        stage.setPreview(false, 0.0);
        pass(Fixtures.STEP);
        assertEquals(0, stage.getExtras().preview().getCount());
    }
}
