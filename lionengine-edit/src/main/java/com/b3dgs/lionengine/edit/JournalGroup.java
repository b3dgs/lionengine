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
package com.b3dgs.lionengine.edit;

/**
 * One group of a {@link Journal}: a recorded group with the document it applied to, and the revision and the hash of
 * that document before it applied (ADR-0332 decision 5, REQ-EDIT-007, ADR-0345).
 *
 * <p>
 * The group is the one {@link EditDocument#apply(OperationGroup)}, {@link EditDocument#undo()} or
 * {@link EditDocument#redo()} returned, with its tests. The revision is reported on a replay and never compared; the
 * base is compared with the hash of the document the group is replayed on.
 * </p>
 *
 * <p>
 * Immutable and thread-safe. It has no value equality: an {@link OperationGroup} has none.
 * </p>
 *
 * @since 11.0.0
 */
public final class JournalGroup
{
    /** Resource key of the document. */
    private final String document;
    /** Revision of the document the group applied to. */
    private final int revision;
    /** Hash of the document the group applied to. */
    private final String base;
    /** The recorded group. */
    private final OperationGroup group;

    /**
     * Creates a group of a journal.
     *
     * @param document The resource key of the document, the text of {@code ResourceKey.path()} (never {@code null}
     *            or empty).
     * @param revision The revision of the document the group applied to, from {@code 0}.
     * @param base The hash of the document the group applied to, as {@link EditDocument#getHash()} gives it (never
     *            {@code null} or empty).
     * @param group The recorded group (never {@code null}).
     * @throws IllegalArgumentException If the document or the base is {@code null} or empty, the revision is negative
     *             or the group is {@code null}.
     */
    public JournalGroup(String document, int revision, String base, OperationGroup group)
    {
        if (document == null || document.isEmpty())
        {
            throw new IllegalArgumentException("Document must be given");
        }
        if (base == null || base.isEmpty())
        {
            throw new IllegalArgumentException("Base must be given");
        }
        if (group == null)
        {
            throw new IllegalArgumentException("Group must not be null");
        }
        if (revision < 0)
        {
            throw new IllegalArgumentException("Revision must not be negative: " + revision);
        }
        this.document = document;
        this.revision = revision;
        this.base = base;
        this.group = group;
    }

    /**
     * Returns the resource key of the document.
     *
     * @return The key, the text of {@code ResourceKey.path()} (never {@code null}).
     */
    public String getDocument()
    {
        return document;
    }

    /**
     * Returns the revision of the document the group applied to.
     *
     * @return The revision, from {@code 0}.
     */
    public int getRevision()
    {
        return revision;
    }

    /**
     * Returns the hash of the document the group applied to.
     *
     * @return The hash, {@code sha-256:} followed by the digits of the digest (never {@code null}).
     */
    public String getBase()
    {
        return base;
    }

    /**
     * Returns the recorded group.
     *
     * @return The group, with its label if it had one (never {@code null}).
     */
    public OperationGroup getGroup()
    {
        return group;
    }
}
