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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Hanger#FACTORY} (REQ-STD-024, REQ-RT-007, REQ-DEF-002, ADR-0137,
 * ADR-0426, ADR-0517).
 */
final class HangerFactoryContractTest extends TraitFactoryContract<Hanger>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** Name of the kinds parameter. */
    private static final String KINDS = "kinds";

    @Override
    protected TraitType<Hanger> getType()
    {
        return Hanger.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:hanger";
    }

    @Override
    protected TraitFactory<Hanger> createFactory()
    {
        return Hanger.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"handsX\": 0.35, \"handsY\": -0.1, \"catchDistance\": 0.2, \"delay\": 0.5, "
               + "\"climbDuration\": 0.3, \"grip\": 0.4, \"endMargin\": 0.6, \"kinds\": [1, 3]}";
    }

    @Override
    protected void assertParameters(Hanger trait)
    {
        assertEquals(0.35, trait.getHandsX(), EPSILON);
        assertEquals(-0.1, trait.getHandsY(), EPSILON);
        assertEquals(0.2, trait.getCatchDistance(), EPSILON);
        assertEquals(0.5, trait.getDelay(), EPSILON);
        assertEquals(0.3, trait.getClimbDuration(), EPSILON);
        assertEquals(0.4, trait.getGrip(), EPSILON);
        assertEquals(0.6, trait.getEndMargin(), EPSILON);
        assertEquals(0b1010, trait.getKinds());
        assertFalse(trait.isHanging());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Hanger trait)
    {
        assertEquals(0.0, trait.getHandsX(), EPSILON);
        assertEquals(0.0, trait.getHandsY(), EPSILON);
        assertEquals(0.0, trait.getCatchDistance(), EPSILON);
        assertEquals(Hanger.DEFAULT_DELAY, trait.getDelay(), EPSILON);
        assertEquals(0.0, trait.getClimbDuration(), EPSILON);
        assertEquals(0.0, trait.getGrip(), EPSILON);
        assertEquals(Hanger.NO_END_MARGIN, trait.getEndMargin());
        assertEquals(Hanger.ALL_KINDS, trait.getKinds());
        assertEquals(HangState.FREE, trait.getState());
        assertEquals(Hanger.NO_KIND, trait.getKind());
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{\"handsX\": \"left\"}", "handsX"),
                       new InvalidParameters("{\"catchDistance\": -1}", "catchDistance"),
                       new InvalidParameters("{\"delay\": -0.5}", "delay"),
                       new InvalidParameters("{\"climbDuration\": -1}", "climbDuration"),
                       new InvalidParameters("{\"grip\": -1}", "grip"),
                       new InvalidParameters("{\"endMargin\": -1}", "endMargin"),
                       new InvalidParameters("{\"kinds\": [32]}", KINDS),
                       new InvalidParameters("{\"kinds\": [-1]}", KINDS),
                       new InvalidParameters("{\"kinds\": 1}", KINDS),
                       new InvalidParameters("{\"state\": 1}", "state"));
    }
}
