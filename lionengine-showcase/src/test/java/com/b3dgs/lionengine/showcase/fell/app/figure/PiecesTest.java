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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the parts that leave a body: they start where they were seen, land, rest, and a head is kicked.
 */
final class PiecesTest
{
    /** Precision of a place on the frame, in pixels. */
    private static final double PIXEL = 1.0e-3;

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Parts. */
    private final Pieces pieces = new Pieces(art);
    /** Body. */
    private final Figure figure = new Figure(art);
    /** View. */
    private final View view = new View();
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(Troupe.WIDTH, Troupe.HEIGHT, 256);

    /**
     * Creates the test.
     */
    PiecesTest()
    {
        super();
    }

    /**
     * Dresses a body that stands.
     */
    @BeforeEach
    void prepare()
    {
        view.set(320.0, 298.0, View.ART, CommandBuffer.NO_TINT);
        enter(Side.RIGHT, Weapon.AXE);
    }

    /**
     * Dresses the body.
     *
     * @param side The army.
     * @param weapon The weapon.
     */
    private void enter(Side side, Weapon weapon)
    {
        figure.enter(side, Loadout.of(weapon, false, ArmorGrade.PLATE));
        figure.place(1.0, 0.0);
        figure.getSkeleton().getBase().play(weapon.isTwoHanded() ? "stand-two" : "stand-one");
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * Advances the parts until they rest.
     */
    private void settle()
    {
        for (int i = 0; i < 1200; i++)
        {
            pieces.update(Fights.STEP);
        }
    }

    /**
     * A part starts exactly where its slots are drawn on the body, which loses them and shows its wound.
     *
     * @param cut What is cut.
     */
    @ParameterizedTest
    @EnumSource(Cut.class)
    void testCut(Cut cut)
    {
        final RenderCommand body = new RenderCommand();
        figure.render(commands, view, 1.0, 0.0, 0);
        final int whole = commands.size();
        commands.clear();
        final double jointX = view.getColumn(figure.getBoneX(cut.getJoint()));
        final double jointY = view.getLine(figure.getBoneHeight(cut.getJoint()));

        pieces.cut(figure, cut, Weapon.AXE, 1, 1.0);

        figure.render(commands, view, 1.0, 0.0, 0);
        assertEquals(whole - cut.getSlots().size() + 1, commands.size());
        commands.clear();
        pieces.render(commands, view, 1.0, 1, 2);
        assertEquals(cut.getSlots().size() + 1, commands.size());
        commands.readEntry(commands.size() - 1, body);
        assertEquals(jointX, body.getX(), PIXEL);
        assertEquals(jointY, body.getY(), PIXEL);
        assertEquals(-1.0, body.getScaleX(), PIXEL);
        assertEquals(2, body.getLayer());
    }

    /**
     * Each part comes to rest on the ground, behind the soldiers, whatever the weapon.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource(Weapon.class)
    void testRest(Weapon weapon)
    {
        for (final Cut cut : Cut.values())
        {
            enter(Side.LEFT, weapon);
            pieces.cut(figure, cut, weapon, -1, 0.5);
        }
        settle();

        assertEquals(3, pieces.getCount());
        for (int i = 0; i < pieces.getCount(); i++)
        {
            assertTrue(pieces.get(i).isResting(), i + " " + weapon);
            assertTrue(pieces.get(i).getY() < 0.6);
            assertTrue(pieces.get(i).getX() < 1.0);
        }
        final RenderCommand entry = new RenderCommand();
        pieces.render(commands, view, 1.0, 1, 5);
        commands.readEntry(0, entry);
        assertEquals(1, entry.getLayer());
        commands.clear();
        pieces.renderShadows(commands, view, 1.0, 0);
        assertEquals(3, commands.size());
        commands.readEntry(0, entry);
        assertEquals(298.0F, entry.getY());
        assertEquals(view.getColumn(pieces.get(0).getX()), entry.getX(), PIXEL);
    }

    /**
     * A shield breaks in two halves that part.
     */
    @Test
    void testSplit()
    {
        pieces.split(figure, 1);
        settle();

        assertEquals(2, pieces.getCount());
        assertTrue(pieces.get(0).getX() < pieces.get(1).getX());
        assertTrue(pieces.get(0).isResting());
        assertFalse(pieces.get(1).isHead());
    }

    /**
     * A soldier that walks into a head kicks it away, not one that leaves it, stands, or meets another part.
     */
    @Test
    void testKick()
    {
        pieces.cut(figure, Cut.HEAD, Weapon.AXE, 1, 0.0);
        settle();
        final Piece head = pieces.get(0);
        final double x = head.getX();
        figure.place(x - 0.3, 0.0);

        assertFalse(pieces.kick(figure, 0.0));
        assertFalse(pieces.kick(figure, -2.0));
        assertTrue(head.isResting());
        assertTrue(pieces.kick(figure, 2.0));
        assertFalse(pieces.kick(figure, 2.0));

        assertFalse(head.isResting());
        assertEquals(1, pieces.getBounces().getCount());
        assertTrue(pieces.getBounces().isHead(0));
        settle();
        assertTrue(head.getX() > x + 1.0);

        figure.place(head.getX() - 2.0, 0.0);
        assertFalse(pieces.kick(figure, 2.0));
    }

    /**
     * The oldest parts fade when there are too many, and a new match has none.
     */
    @Test
    void testFade()
    {
        for (int i = 0; i < 11; i++)
        {
            pieces.split(figure, 1);
        }
        pieces.update(0.5);
        assertEquals(22, pieces.getCount());
        assertEquals(0.5, pieces.get(0).getOpacity());
        assertEquals(1.0, pieces.get(2).getOpacity());
        pieces.update(0.6);
        pieces.render(commands, view, 1.0, 1, 5);
        assertEquals(20, commands.size());

        for (int i = 0; i < 3; i++)
        {
            pieces.split(figure, 1);
        }
        assertEquals(24, pieces.getCount());
        assertNotNull(pieces.get(23));

        pieces.clear();
        assertEquals(0, pieces.getCount());
    }
}
