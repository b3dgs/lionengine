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
package com.b3dgs.lionengine.level;

import java.util.List;

import com.b3dgs.lionengine.JsonWriter;

/**
 * The writing of the entries, the checkpoints and the exits of an object layer (REQ-EDIT-014, ADR-0428), in the order
 * of the file, each list only when it is not empty, the members in the order of {@link LevelSchema}, a transition
 * {@link Transition#FADE} left out.
 */
final class PlacesWriter
{
    /**
     * Writes the entries, the checkpoints and the exits of an object layer.
     *
     * @param writer The writer.
     * @param layer The layer.
     */
    static void write(JsonWriter writer, ObjectLayer layer)
    {
        final List<LevelEntry> entries = layer.entries();
        if (!entries.isEmpty())
        {
            writer.name(LevelSchema.ENTRIES.getName()).beginArray();
            for (int i = 0; i < entries.size(); i++)
            {
                final LevelEntry entry = entries.get(i);
                writer.beginObject();
                writer.name(LevelSchema.ENTRY_NAME.getName()).value(entry.name());
                writePoint(writer, LevelSchema.ENTRY_POINT.getName(), entry.x(), entry.y());
                writer.endObject();
            }
            writer.endArray();
        }
        final List<LevelCheckpoint> checkpoints = layer.checkpoints();
        if (!checkpoints.isEmpty())
        {
            writer.name(LevelSchema.CHECKPOINTS.getName()).beginArray();
            for (int i = 0; i < checkpoints.size(); i++)
            {
                final LevelCheckpoint checkpoint = checkpoints.get(i);
                writer.beginObject();
                writer.name(LevelSchema.CHECKPOINT_NAME.getName()).value(checkpoint.name());
                writeArea(writer, checkpoint.area());
                writePoint(writer, LevelSchema.RESTART.getName(), checkpoint.restartX(), checkpoint.restartY());
                writer.name(LevelSchema.ORDER.getName()).value(checkpoint.order());
                writer.endObject();
            }
            writer.endArray();
        }
        writeExits(writer, layer.exits());
    }

    /**
     * Writes the exits, if not empty.
     *
     * @param writer The writer.
     * @param exits The exits.
     */
    private static void writeExits(JsonWriter writer, List<LevelExit> exits)
    {
        if (!exits.isEmpty())
        {
            writer.name(LevelSchema.EXITS.getName()).beginArray();
            for (int i = 0; i < exits.size(); i++)
            {
                final LevelExit exit = exits.get(i);
                writer.beginObject();
                writer.name(LevelSchema.EXIT_NAME.getName()).value(exit.name());
                writeArea(writer, exit.area());
                writer.name(LevelSchema.EXIT_LEVEL.getName()).value(exit.level().path());
                writer.name(LevelSchema.EXIT_ENTRY.getName()).value(exit.entry());
                if (exit.transition() != Transition.FADE)
                {
                    writer.name(LevelSchema.TRANSITION.getName()).value(exit.transition().name());
                }
                writer.endObject();
            }
            writer.endArray();
        }
    }

    /**
     * Writes a point.
     *
     * @param writer The writer.
     * @param name The name of the member.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private static void writePoint(JsonWriter writer, String name, double x, double y)
    {
        writer.name(name).beginArray();
        writer.value(x);
        writer.value(y);
        writer.endArray();
    }

    /**
     * Writes an area.
     *
     * @param writer The writer.
     * @param area The area.
     */
    private static void writeArea(JsonWriter writer, LevelArea area)
    {
        writer.name(LevelSchema.CHECKPOINT_AREA.getName()).beginArray();
        writer.value(area.x());
        writer.value(area.y());
        writer.value(area.width());
        writer.value(area.height());
        writer.endArray();
    }

    /**
     * Private constructor.
     */
    private PlacesWriter()
    {
        throw new UnsupportedOperationException();
    }
}
