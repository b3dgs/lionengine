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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link Command} and {@link Setup} as they travel.
 */
final class CommandTest
{
    /** The command tested. */
    private final Command command = new Command();
    /** What is read of it. */
    private final Command read = new Command();

    /**
     * Writes a command.
     *
     * @return The bytes.
     */
    private byte[] write()
    {
        final byte[] bytes = new byte[Command.MAX_BYTES];
        final int length = command.write(bytes);
        return Arrays.copyOf(bytes, length);
    }

    /**
     * Tests that every value comes back, bit for bit.
     */
    @Test
    void testRoundTrip()
    {
        command.setDrive(-1);
        command.setTurn(1);
        command.setCharge(true);
        command.setCrop(Crop.BEAN);
        command.shoot(Math.PI, 1.0 / 3.0);
        final byte[] bytes = write();
        assertEquals(Command.MAX_BYTES, bytes.length);
        assertTrue(read.join(bytes));
        assertEquals(-1, read.getDrive());
        assertEquals(1, read.getTurn());
        assertTrue(read.isCharge());
        assertEquals(Crop.BEAN, read.getCrop());
        assertTrue(read.isShot());
        assertTrue(read.isAimed());
        assertEquals(Math.PI, read.getAngle());
        assertEquals(1.0 / 3.0, read.getPower());
        assertFalse(read.isIdle());
    }

    /**
     * Tests what asks nothing, and the length of what asks little.
     */
    @Test
    void testIdle()
    {
        assertTrue(command.isIdle());
        command.setDrive(1);
        assertFalse(command.isIdle());
        assertFalse(command.isMomentary());
        assertEquals(1, write().length);
        command.clear();
        command.setAngle(3.0);
        assertFalse(command.isIdle());
        command.clear();
        command.setCrop(Crop.CLOD);
        assertTrue(command.isMomentary());
        assertFalse(command.isIdle());
    }

    /**
     * Tests that a second command of the same step replaces what is held and keeps the crop and the shot.
     */
    @Test
    void testJoin()
    {
        command.setDrive(1);
        command.setCrop(Crop.GRAPES);
        command.shoot(40.0, 0.5);
        assertTrue(read.join(write()));
        command.clear();
        command.setTurn(-1);
        assertTrue(read.join(write()));
        assertEquals(0, read.getDrive());
        assertEquals(-1, read.getTurn());
        assertEquals(Crop.GRAPES, read.getCrop());
        assertTrue(read.isShot());
        assertEquals(40.0, read.getAngle());
        assertEquals(0.5, read.getPower());
        read.clear();
        assertTrue(read.isIdle());
    }

    /**
     * Tests the bytes that are no command.
     */
    @Test
    void testRefused()
    {
        command.setCrop(Crop.BEAN);
        command.shoot(10.0, 0.5);
        final byte[] bytes = write();
        for (int length = 0; length < bytes.length; length++)
        {
            assertFalse(read.join(Arrays.copyOf(bytes, length)));
        }
        assertFalse(read.join(Arrays.copyOf(bytes, bytes.length + 1)));
        final byte[] crop = bytes.clone();
        crop[1 + Double.BYTES] = Crop.COUNT;
        assertFalse(read.join(crop));
        crop[1 + Double.BYTES] = -1;
        assertFalse(read.join(crop));
        assertFalse(read.join(new byte[] {
            0b0011
        }));
        assertFalse(read.join(new byte[] {
            0b1100
        }));
        command.clear();
        command.setAngle(Double.NaN);
        assertFalse(read.join(write()));
        command.shoot(1.0, Double.POSITIVE_INFINITY);
        assertFalse(read.join(write()));
        assertTrue(read.isIdle());
        assertNull(read.getCrop());
    }

    /**
     * Tests the text of a setup.
     */
    @Test
    void testSetup()
    {
        final Setup setup = new Setup(Landscape.ISLES, Seat.PLAYER, Seat.COMPUTER, Skill.HARD);
        assertEquals("ISLES PLAYER COMPUTER HARD", setup.encode());
        assertEquals(setup, Setup.decode(setup.encode()));
        assertThrows(IllegalArgumentException.class, () -> Setup.decode(""));
        assertThrows(IllegalArgumentException.class, () -> Setup.decode("ISLES PLAYER COMPUTER"));
        assertThrows(IllegalArgumentException.class, () -> Setup.decode("MOON PLAYER COMPUTER HARD"));
    }

    /**
     * Tests that a match gives the same hashes when its commands travelled, and others for other commands.
     */
    @Test
    void testHash()
    {
        try (Fixtures one = new Fixtures(); Fixtures two = new Fixtures())
        {
            final Setup setup = new Setup(Landscape.BLUFFS, Seat.PLAYER, Seat.COMPUTER, Skill.NORMAL);
            final Match first = new Match(one.getData());
            final Match second = new Match(two.getData());
            first.start(8L, setup);
            second.start(8L, Setup.decode(setup.encode()));
            for (int step = 0; step < 4000; step++)
            {
                command.clear();
                command.setDrive(step / 50 % 3 - 1);
                command.setCharge(step % 90 < 40);
                read.clear();
                assertTrue(read.join(write()));
                first.update(Fixtures.STEP, command);
                second.update(Fixtures.STEP, read);
                assertEquals(first.getHash(), second.getHash(), "Step " + step);
            }
            assertTrue(first.getTurn() > 2);
            second.start(9L, setup);
            assertNotEquals(first.getHash(), second.getHash());
        }
    }
}
