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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;

/**
 * The end of a match (real-time-strategy.md, "End of a match"; ADR-0286), last in each step (slot {@value #SLOT}): a
 * side that has no building or site left and no worker left, or that surrendered, is defeated and its remaining units
 * die; the other side wins, or the match is a draw when both are defeated in the same step. Once the match has a
 * result, nothing changes it.
 */
final class Ending implements GameSystem
{
    /** Slot of the system: the last of a step. */
    static final int SLOT = 4800;

    /** The state of the match. */
    private final Realm realm;
    /** The objects. */
    private final Board board;
    /** The sides defeated at this step. */
    private final boolean[] beaten = new boolean[Side.COUNT];

    /**
     * Returns the end of a match.
     *
     * @param realm The state of the match.
     * @return The end.
     */
    static Ending create(Realm realm)
    {
        return new Ending(realm);
    }

    /**
     * Creates the end of a match.
     *
     * @param realm The state of the match.
     */
    Ending(Realm realm)
    {
        this.realm = realm;
        board = realm.getBoard();
    }

    @Override
    public void update(double stepSeconds)
    {
        if (realm.getResult() == Realm.PLAYING)
        {
            int count = 0;
            for (int side = 1; side <= Side.COUNT; side++)
            {
                beaten[side - 1] = realm.getSide(side).hasSurrendered() || !hasBase(side);
                count += beaten[side - 1] ? 1 : 0;
            }
            if (count == Side.COUNT)
            {
                defeat(1);
                defeat(2);
                realm.end(Realm.DRAW);
            }
            else if (count > 0)
            {
                final int loser = beaten[0] ? 1 : 2;
                defeat(loser);
                realm.end(Side.other(loser));
            }
        }
    }

    /**
     * Tells whether a side still has a building, a site or a worker.
     *
     * @param side The side.
     * @return {@code true} if it stands.
     */
    private boolean hasBase(int side)
    {
        boolean base = false;
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount() && !base; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            base = building.getSide() == side && building.isStanding();
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount() && !base; i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            base = unit.getSide() == side && !unit.isDead() && unit.getKind().isWorker();
        }
        return base;
    }

    /**
     * Defeats a side: its remaining units die.
     *
     * @param side The side.
     */
    private void defeat(int side)
    {
        realm.getSide(side).defeat();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            if (unit.getSide() == side && !unit.isDead())
            {
                realm.getGraves().kill(units.getId(i), 0);
            }
        }
    }
}
