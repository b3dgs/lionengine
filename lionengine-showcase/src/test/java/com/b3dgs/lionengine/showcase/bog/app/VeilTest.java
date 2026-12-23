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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.bog.Arena;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of what the view shows of the fog (real-time-strategy.md, "Fog"; ADR-0286): the shroud and the veil with their
 * soft borders, the options of the fog, the buildings remembered under the veil, and the minimap under the fog.
 */
final class VeilTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Steps between two updates of the sight. */
    private static final int LOOK = Fixtures.SIGHT_PERIOD;

    /** The match on the open field. */
    private Arena arena;
    /** The game, for the view. */
    private Harness harness;

    /**
     * Closes the match and the game.
     */
    @AfterEach
    void close()
    {
        if (arena != null)
        {
            arena.close();
        }
        if (harness != null)
        {
            harness.close();
        }
    }

    /**
     * Creates the layers of the fog over the sheets of an arena, as the assets do.
     *
     * @param arena The arena.
     * @return The fog.
     */
    private static Veil veil(Arena arena)
    {
        return Veil.create(arena.getFixtures().getResources(), arena.getFixtures().getGroup());
    }

    /**
     * The shroud covers the cells not explored, its border soft; each cell explored is destroyed in it. The veil
     * covers the explored cells not seen now, written again at each update of the sight and auto-tiled where it
     * changed; with the fog {@link Fog#EXPLORED} it stays empty.
     */
    @Test
    void testShroudAndVeil()
    {
        arena = new Arena(Fog.FULL);
        final Match match = arena.getMatch();
        final Veil fog = veil(arena);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        arena.run(LOOK);
        fog.open(match, 1);
        final TileMap shroud = fog.getShroud();
        final TileMap veil = fog.getVeil();
        final int x = (int) MIDDLE;
        final int y = (int) MIDDLE;
        final int reach = MatchProbe.sightOf(Kind.GOBLIN_RAIDER);
        assertTrue(shroud.isEmpty(x, y));
        assertTrue(shroud.isEmpty(x + reach - 1, y));
        assertFalse(shroud.isEmpty(x + reach + 1, y));
        assertNotEquals(Veil.FULL, shroud.get(x + reach + 1, y));
        assertEquals(Veil.FULL, shroud.get(x + reach + 4, y));
        assertTrue(veil.isEmpty(x, y));

        match.getBoard().getPosition(raider).setPosition(MIDDLE + 8.0, MIDDLE);
        arena.run(LOOK);
        fog.update(match);
        assertTrue(shroud.isEmpty(x + 8 + reach - 1, y));
        assertFalse(veil.isEmpty(x - 2, y));
        assertTrue(veil.isEmpty(x + 8, y));
        assertNotEquals(Veil.FULL, veil.get(x + 8 - reach - 1, y));
        assertEquals(Veil.FULL, veil.get(x - 2, y));
        assertTrue(fog.isDrawn());
        fog.close();
    }

    /**
     * With the fog {@link Fog#EXPLORED} the veil stays empty and a side sees what it has explored; with
     * {@link Fog#OFF} it sees everything and nothing is drawn.
     */
    @Test
    void testOptions()
    {
        arena = new Arena(Fog.EXPLORED);
        final Match match = arena.getMatch();
        final Veil fog = veil(arena);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        arena.run(LOOK);
        fog.open(match, 1);
        match.getBoard().getPosition(raider).setPosition(MIDDLE + 20.0, MIDDLE);
        arena.run(LOOK);
        fog.update(match);
        assertTrue(MatchProbe.sees(match, 1, (int) MIDDLE, (int) MIDDLE));
        assertTrue(fog.getVeil().isEmpty((int) MIDDLE, (int) MIDDLE));
        assertTrue(fog.isDrawn());
        fog.close();
        arena.close();

        arena = new Arena(Fog.OFF);
        final Veil none = veil(arena);
        none.open(arena.getMatch(), 1);
        assertTrue(MatchProbe.sees(arena.getMatch(), 1, 0, Level.SIZE - 1));
        assertTrue(none.getShroud().isEmpty(0, Level.SIZE - 1));
        assertFalse(none.isDrawn());
        none.close();
    }

    /**
     * A building of another side once seen stays known under the veil, as it is now; a unit of another side is not
     * shown there.
     */
    @Test
    void testRemembered()
    {
        arena = new Arena(Fog.FULL);
        final Match match = arena.getMatch();
        final long farm = arena.building(Kind.GRAVEYARD, 2, (int) MIDDLE + 3, (int) MIDDLE);
        final long guard = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE + 3.0, MIDDLE - 1.0);
        assertFalse(Picking.isSeen(match, 1, farm));
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        arena.run(LOOK);
        assertTrue(Picking.isSeen(match, 1, farm));
        assertTrue(Picking.isSeen(match, 1, guard));
        match.getBoard().getPosition(raider).setPosition(MIDDLE - 20.0, MIDDLE);
        arena.run(LOOK);
        assertTrue(Picking.isSeen(match, 1, farm));
        assertTrue(match.getSight().knows(1, match.getBoard().getBuilding(farm)));
        assertFalse(Picking.isSeen(match, 1, guard));
        assertTrue(Picking.isSeen(match, 2, farm));
    }

    /**
     * Under the full fog the minimap shows the shroud over the cells not explored, no unit of the other side, and the
     * start of the other side as a frame of its color.
     */
    @Test
    void testMinimap()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        assertEquals(Fog.FULL, match.getSight().getFog());
        harness.frames(1);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = match.getBoard().getPosition(id);
            final float left = Minimap.toFrameX(position.getX()) - 1;
            final float top = Minimap.toFrameY(position.getY()) - 1;
            final boolean own = match.getBoard().getUnit(id).getSide() == Match.PLAYER;
            assertEquals(own,
                         frame.stream()
                              .anyMatch(entry -> entry.getLayer() == Paint.MINIMAP_MARK_LAYER
                                                 && entry.getX() == left
                                                 && entry.getY() == top));
        }
        assertTrue(frame.stream()
                        .anyMatch(entry -> entry.getLayer() == Paint.MINIMAP_MARK_LAYER
                                           && entry.getTint() == Paint.sideColor(Match.COMPUTER)));
        final Veil fog = scene.getView().getVeil();
        assertFalse(fog.getShroud().isEmpty(match.getLevel().getStartX(2), match.getLevel().getStartY(2)));
        assertTrue(fog.getShroud().isEmpty(match.getLevel().getStartX(1), match.getLevel().getStartY(1)));
    }
}
