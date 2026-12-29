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
package com.b3dgs.lionengine.editor.view.page;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * The changes of one page of a page file, each a group of operations for its document (ADR-0594): widgets placed,
 * added, removed and put in another order, and another arrangement. Made from the document at one revision, which must
 * be valid; the groups of one instance start from that revision, so that a drag states where a widget goes, not how
 * far it moved since the last step.
 *
 * <p>
 * Immutable. The reader of the format checks each group when the document applies it.
 * </p>
 *
 * @since 11.0.0
 */
public final class PageEdits
{
    /** The name of the document in a refusal. */
    private static final String DOCUMENT = "Document";
    /** The rectangle of a widget. */
    private static final String BOUNDS = "bounds";
    /** The links of a widget. */
    private static final String LINKS = "links";
    /** The columns of a grid. */
    private static final String COLUMNS = "columns";
    /** The pixels between the widgets of an arrangement. */
    private static final String SPACING = "spacing";
    /** A list without widgets. */
    private static final String EMPTY_LIST = "[]";
    /** Pixels between the widgets of a new arrangement. */
    private static final int NEW_SPACING = 4;
    /** Columns of a new grid. */
    private static final int NEW_COLUMNS = 2;
    /** Where a new arrangement of a page without widgets starts, and the size of its widgets. */
    private static final PageArea START = new PageArea(16, 16, 96, 14);

    /**
     * Creates the changes of a page.
     *
     * @param document The document of the page file, valid.
     * @param page The index of the page in the file.
     * @return The changes.
     * @throws IllegalArgumentException If the document is {@code null}.
     */
    public static PageEdits of(EditDocument document, int page)
    {
        Checks.notNull(document, DOCUMENT);
        return new PageEdits(document.getRoot(), page);
    }

    /**
     * Adds a page without widgets after the others.
     *
     * @param document The document of the page file, valid.
     * @return The change.
     * @throws IllegalArgumentException If the document is {@code null}.
     */
    public static OperationGroup addPage(EditDocument document)
    {
        Checks.notNull(document, DOCUMENT);
        final String id = PageJson.createId("page", PageJson.getObjects(document.getRoot(), PageJson.PAGES));
        final JsonObject page = PageJson.EMPTY.with(PageJson.ID, JsonValue.of(id))
                                              .with(PageJson.WIDGETS, new JsonReader().read(EMPTY_LIST, id));
        final JsonPointer end = JsonPointer.ROOT.child(PageJson.PAGES).child(JsonPointer.END);
        return new OperationGroup(List.of(Operation.add(end, page)), "Add page " + id);
    }

    /** The pages of the file. */
    private final List<JsonObject> pages;
    /** The page. */
    private final JsonObject page;
    /** The widgets of the page. */
    private final List<JsonObject> widgets;
    /** The pointer of the page. */
    private final JsonPointer pointer;

    /**
     * Creates the changes.
     *
     * @param root The root of the document.
     * @param index The index of the page.
     */
    private PageEdits(JsonObject root, int index)
    {
        super();

        pages = PageJson.getObjects(root, PageJson.PAGES);
        page = pages.get(index);
        widgets = PageJson.getObjects(page, PageJson.WIDGETS);
        pointer = JsonPointer.ROOT.child(PageJson.PAGES).child(index);
    }

    /**
     * Returns how the widgets of the page are placed.
     *
     * @return The arrangement.
     */
    public PageArrangement getArrangement()
    {
        PageArrangement found = PageArrangement.FREE;
        for (final PageArrangement arrangement : PageArrangement.values())
        {
            if (arrangement.getMember() != null && page.has(arrangement.getMember()))
            {
                found = arrangement;
            }
        }
        return found;
    }

    /**
     * Removes the page.
     *
     * @return The change, refused by the document when a button opens the page or it is the only one.
     */
    public OperationGroup removePage()
    {
        return group("Remove page ", page, List.of(Operation.remove(pointer)));
    }

    /**
     * Returns the pointer of a widget.
     *
     * @param widget The index of the widget.
     * @return Its pointer in the document.
     */
    public JsonPointer getPointer(int widget)
    {
        return pointer.child(PageJson.WIDGETS).child(widget);
    }

    /**
     * Moves or resizes a widget. In a free page its bounds take the rectangle; in an arranged one the arrangement moves
     * and all its widgets take the size, by as much as the rectangle changed.
     *
     * @param widget The index of the widget.
     * @param from Its rectangle at the revision of these changes.
     * @param area Its new rectangle.
     * @return The change; those of one drag replace the same members, so that a document merges them.
     */
    public OperationGroup place(int widget, PageArea from, PageArea area)
    {
        final PageArrangement arrangement = getArrangement();
        final JsonPointer target;
        final PageArea placed;
        if (arrangement == PageArrangement.FREE)
        {
            target = getPointer(widget).child(BOUNDS);
            placed = area;
        }
        else
        {
            target = pointer.child(arrangement.getMember());
            final PageArea cell = PageJson.read(page.get(arrangement.getMember()).asObject());
            placed = new PageArea(cell.x() + area.x() - from.x(),
                                  cell.y() + area.y() - from.y(),
                                  Math.max(1, cell.width() + area.width() - from.width()),
                                  Math.max(1, cell.height() + area.height() - from.height()));
        }
        return group("Place ",
                     widgets.get(widget),
                     List.of(Operation.replace(target.child(PageJson.X), JsonValue.of(placed.x())),
                             Operation.replace(target.child(PageJson.Y), JsonValue.of(placed.y())),
                             Operation.replace(target.child(PageJson.WIDTH), JsonValue.of(placed.width())),
                             Operation.replace(target.child(PageJson.HEIGHT), JsonValue.of(placed.height()))));
    }

    /**
     * Adds a widget after the others, with an id no widget of the file has.
     *
     * @param kind The kind of the widget.
     * @param area Its rectangle, used by a free page only.
     * @return The change.
     */
    public OperationGroup add(PageWidgetKind kind, PageArea area)
    {
        final List<JsonObject> all = new ArrayList<>();
        for (final JsonObject other : pages)
        {
            all.addAll(PageJson.getObjects(other, PageJson.WIDGETS));
        }
        JsonObject widget = PageJson.EMPTY.with(PageJson.ID, JsonValue.of(PageJson.createId(kind.getPrefix(), all)))
                                          .with("label", JsonValue.of(kind.getTitle()));
        if (getArrangement() == PageArrangement.FREE)
        {
            widget = widget.with(BOUNDS, PageJson.write(area));
        }
        final JsonPointer list = pointer.child(PageJson.WIDGETS);
        final List<Operation> operations = new ArrayList<>();
        if (!page.has(PageJson.WIDGETS))
        {
            operations.add(Operation.add(list, new JsonReader().read(EMPTY_LIST, PageJson.WIDGETS)));
        }
        operations.add(Operation.add(list.child(JsonPointer.END), kind.write(widget)));
        return group("Add ", widget, operations);
    }

    /**
     * Removes a widget, and the links of the others to it.
     *
     * @param widget The index of the widget.
     * @return The change.
     */
    public OperationGroup remove(int widget)
    {
        final JsonObject removed = widgets.get(widget);
        final String id = PageJson.getId(removed);
        final List<Operation> operations = new ArrayList<>();
        for (int i = 0; i < widgets.size(); i++)
        {
            final JsonValue links = widgets.get(i).get(LINKS);
            if (i != widget && links != null)
            {
                removeLinks(operations, getPointer(i).child(LINKS), links.asObject(), id);
            }
        }
        operations.add(Operation.remove(getPointer(widget)));
        return group("Remove ", removed, operations);
    }

    /**
     * Puts a widget at another place in the order of the page, the one of the keys and of the arrangement.
     *
     * @param widget The index of the widget.
     * @param index Its new index.
     * @return The change.
     */
    public OperationGroup reorder(int widget, int index)
    {
        return group("Reorder ", widgets.get(widget), List.of(Operation.move(getPointer(widget), getPointer(index))));
    }

    /**
     * Changes how the widgets are placed. A free page keeps them where they are shown; an arrangement starts at the top
     * left of them, with the size of the largest, or keeps the place, the size and the spacing of the one it replaces.
     *
     * @param arrangement The arrangement.
     * @param areas The rectangles of the widgets as shown, in the order of the page.
     * @return The change, {@code null} if the page is arranged so.
     */
    public OperationGroup arrange(PageArrangement arrangement, List<PageArea> areas)
    {
        final PageArrangement current = getArrangement();
        OperationGroup group = null;
        if (arrangement != current)
        {
            final List<Operation> operations = new ArrayList<>();
            final JsonObject layout;
            if (current == PageArrangement.FREE)
            {
                layout = PageJson.write(cover(areas)).with(SPACING, JsonValue.of(NEW_SPACING));
                for (int i = 0; i < areas.size(); i++)
                {
                    operations.add(Operation.remove(getPointer(i).child(BOUNDS)));
                }
            }
            else
            {
                layout = page.get(current.getMember()).asObject();
                operations.add(Operation.remove(pointer.child(current.getMember())));
            }
            if (arrangement == PageArrangement.FREE)
            {
                for (int i = 0; i < areas.size(); i++)
                {
                    operations.add(Operation.add(getPointer(i).child(BOUNDS), PageJson.write(areas.get(i))));
                }
            }
            else
            {
                operations.add(Operation.add(pointer.child(arrangement.getMember()), convert(layout, arrangement)));
            }
            group = group("Arrange ", page, operations);
        }
        return group;
    }

    /**
     * Returns where a new arrangement starts and the size of its widgets.
     *
     * @param areas The rectangles of the widgets.
     * @return The top left of them all with the largest width and height, or {@link #START} without widgets.
     */
    private static PageArea cover(List<PageArea> areas)
    {
        PageArea cover = areas.isEmpty() ? START : areas.get(0);
        for (final PageArea area : areas)
        {
            cover = new PageArea(Math.min(cover.x(), area.x()),
                                 Math.min(cover.y(), area.y()),
                                 Math.max(cover.width(), area.width()),
                                 Math.max(cover.height(), area.height()));
        }
        return cover;
    }

    /**
     * Converts the object of an arrangement to another one.
     *
     * @param layout The object, with its columns or not.
     * @param arrangement The other arrangement.
     * @return Its object, its columns stated for a grid only.
     */
    private static JsonObject convert(JsonObject layout, PageArrangement arrangement)
    {
        JsonObject converted = PageJson.write(PageJson.read(layout));
        if (layout.has(SPACING))
        {
            converted = converted.with(SPACING, layout.get(SPACING));
        }
        return arrangement == PageArrangement.GRID ? converted.with(COLUMNS, JsonValue.of(NEW_COLUMNS)) : converted;
    }

    /**
     * Removes the links of a widget to another one.
     *
     * @param operations The operations to add to.
     * @param pointer The pointer of the links.
     * @param links The links.
     * @param target The id of the other widget.
     */
    private static void removeLinks(List<Operation> operations, JsonPointer pointer, JsonObject links, String target)
    {
        for (int i = 0; i < links.size(); i++)
        {
            if (target.equals(links.getValue(i).asString()))
            {
                operations.add(Operation.remove(pointer.child(links.getKey(i))));
            }
        }
    }

    /**
     * Creates a change.
     *
     * @param label What it does.
     * @param element The page or the widget it is about.
     * @param operations The operations.
     * @return The change, its label naming the element.
     */
    private static OperationGroup group(String label, JsonObject element, List<Operation> operations)
    {
        return new OperationGroup(operations, label + PageJson.getId(element));
    }
}
