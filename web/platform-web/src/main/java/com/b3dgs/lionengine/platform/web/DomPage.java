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
package com.b3dgs.lionengine.platform.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.webgl.WebGLRenderingContext;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Page of a browser, with the canvas of the game.
 */
final class DomPage implements Page
{
    /**
     * Makes the object of a canvas.
     *
     * @param id The identifier of the canvas in the page.
     * @return The object, {@code null} if the page has no such canvas.
     */
    @JSBody(params = "id", script = """
        var canvas = document.getElementById(id);
        if (!canvas || !canvas.getContext) {
            return null;
        }
        var wantedFull = false, askedFull = false, wantedLock = false, end = new AbortController();
        // Kept before the caret of the field, so that a keyboard always has something to erase.
        var kept = String.fromCharCode(160, 160), field = document.createElement('input');
        var wantedText = false, moving = false, erasing = false, listenTexts = null, listenKeys = null;
        function moveFocus(target) {
            moving = true;
            if (document.activeElement === target) {
                target.blur();
            }
            target.focus({preventScroll: true});
            moving = false;
        }
        function resetField() {
            field.value = kept;
            field.setSelectionRange(kept.length, kept.length);
        }
        function readField() {
            var value = field.value, same = 0;
            while (same < kept.length && value[same] === kept[same]) {
                same++;
            }
            if (same < kept.length) {
                listenTexts(1, '', kept.length - same);
                if (!erasing) {
                    listenKeys('Backspace', true, '', '');
                    listenKeys('Backspace', false, '', '');
                }
            }
            if (value.length > same) {
                listenTexts(0, value.substring(same), 0);
            }
            resetField();
        }
        function isFull() {
            return document.fullscreenElement === canvas;
        }
        function askFull() {
            if (wantedFull && !isFull() && !askedFull) {
                askedFull = true;
                canvas.requestFullscreen({navigationUI: 'hide'}).then(function() {
                    askedFull = false;
                    if (!wantedFull) {
                        document.exitFullscreen();
                    }
                }, function() {
                    askedFull = false;
                });
            }
        }
        function askLock() {
            if (wantedLock && document.pointerLockElement !== canvas && canvas.requestPointerLock) {
                var asked = canvas.requestPointerLock();
                if (asked && asked.catch) {
                    asked.catch(function() { });
                }
            }
        }
        function ratioX() {
            var width = canvas.clientWidth;
            return width > 0 ? canvas.width / width : 1;
        }
        function ratioY() {
            var height = canvas.clientHeight;
            return height > 0 ? canvas.height / height : 1;
        }
        function listen(target, type, listener) {
            target.addEventListener(type, listener, {passive: false, signal: end.signal});
        }
        return {
            open: function(keys, signals, texts) {
                listenKeys = keys;
                listenTexts = texts;
                field.type = 'text';
                ['autocomplete', 'autocorrect', 'autocapitalize'].forEach(function(name) {
                    field.setAttribute(name, 'off');
                });
                field.setAttribute('enterkeyhint', 'done');
                field.setAttribute('aria-hidden', 'true');
                field.spellcheck = false;
                field.tabIndex = -1;
                // The size of the characters keeps a phone from zooming on the field.
                field.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;padding:0;border:0;opacity:0;'
                                      + 'font-size:16px;pointer-events:none';
                canvas.insertAdjacentElement('afterend', field);
                resetField();
                canvas.tabIndex = 0;
                canvas.style.touchAction = 'none';
                canvas.style.outline = 'none';
                canvas.style.userSelect = 'none';
                canvas.style.webkitUserSelect = 'none';
                // What the key prints, where the event tells it: alone, or with a control or a system key.
                function label(event, down) {
                    var plain = down && event.key && Array.from(event.key).length === 1 && !event.altKey;
                    return plain && !event.shiftKey && !event.getModifierState('AltGraph') ? event.key : '';
                }
                // The game moves the caret and selects: the field keeps its own caret at its end.
                function isEdit(event, code) {
                    return ['ArrowLeft', 'ArrowRight', 'Home', 'End', 'Delete'].indexOf(code) >= 0
                           || !event.altKey && event.key.toLowerCase() === 'a';
                }
                function key(event, down) {
                    var command = event.ctrlKey || event.metaKey || event.altKey;
                    var typed = !command || event.getModifierState('AltGraph');
                    var single = event.key && Array.from(event.key).length === 1;
                    if (!command && ['F5', 'F11', 'F12'].indexOf(event.code) < 0) {
                        event.preventDefault();
                    }
                    if (!event.isComposing) {
                        keys(event.code || '', down, down && typed && single ? event.key : '', label(event, down));
                    }
                    if (down) {
                        if (event.code === 'Backspace') {
                            texts(1, '', 1);
                        }
                        askFull();
                    }
                }
                function fieldKey(event, down) {
                    var code = event.code || (['Enter', 'Backspace'].indexOf(event.key) < 0 ? '' : event.key);
                    var command = event.ctrlKey || event.metaKey || event.altKey;
                    var text = event.isComposing || event.keyCode === 229 || event.key.length === 1;
                    if (code === 'Backspace') {
                        erasing = down;
                    } else if (command ? isEdit(event, code) : !text && event.key !== 'Dead') {
                        event.preventDefault();
                    }
                    if (!event.isComposing && code) {
                        keys(code, down, '', label(event, down));
                    }
                }
                function focused(event) {
                    if (!moving) {
                        signals(7, 0, 0, 0, event.type === 'focus' ? 1 : 0);
                    }
                }
                listen(field, 'keydown', function(event) { fieldKey(event, true); });
                listen(field, 'keyup', function(event) { fieldKey(event, false); });
                listen(field, 'input', function(event) {
                    if (!event.isComposing) {
                        readField();
                    }
                });
                listen(field, 'paste', function(event) {
                    event.preventDefault();
                    texts(3, event.clipboardData ? event.clipboardData.getData('text/plain') : '', 0);
                });
                listen(field, 'compositionupdate', function(event) {
                    texts(2, event.data || '', (event.data || '').length);
                });
                listen(field, 'compositionend', function() {
                    if (wantedText) {
                        readField();
                    }
                    texts(2, '', 0);
                });
                listen(field, 'focus', focused);
                listen(field, 'blur', focused);
                listen(canvas, 'mousedown', function(event) {
                    if (wantedText) {
                        // Keeps the focus on the field.
                        event.preventDefault();
                    }
                });
                function point(event, kind) {
                    var box = canvas.getBoundingClientRect();
                    signals(kind, event.pointerId | 0, (event.clientX - box.left) * ratioX(),
                            (event.clientY - box.top) * ratioY(), event.buttons | 0);
                }
                function pointer(event, touch) {
                    if (event.pointerType !== 'mouse') {
                        point(event, touch);
                    } else if (document.pointerLockElement === canvas) {
                        signals(5, 0, event.movementX * ratioX(), event.movementY * ratioY(), 0);
                        point(event, 0);
                    } else {
                        point(event, 0);
                    }
                }
                listen(canvas, 'keydown', function(event) { key(event, true); });
                listen(canvas, 'keyup', function(event) { key(event, false); });
                listen(canvas, 'pointerdown', function(event) {
                    event.preventDefault();
                    if (!wantedText) {
                        canvas.focus({preventScroll: true});
                    }
                    try {
                        canvas.setPointerCapture(event.pointerId);
                    } catch (error) {
                        // The pointer is already gone.
                    }
                    pointer(event, 2);
                    if (event.pointerType === 'mouse') {
                        askLock();
                    }
                });
                listen(canvas, 'pointermove', function(event) { pointer(event, 3); });
                listen(canvas, 'pointerup', function(event) {
                    pointer(event, 4);
                    if (wantedText && document.activeElement !== field) {
                        moveFocus(field);
                    }
                    askFull();
                });
                listen(canvas, 'pointercancel', function(event) { pointer(event, 4); });
                listen(canvas, 'pointerleave', function(event) {
                    if (event.pointerType === 'mouse') {
                        signals(1, 0, 0, 0, 0);
                    }
                });
                listen(canvas, 'contextmenu', function(event) { event.preventDefault(); });
                listen(canvas, 'wheel', function(event) {
                    event.preventDefault();
                    signals(6, 0, event.deltaY / [100, 3, 1][event.deltaMode], 0, 0);
                });
                listen(canvas, 'focus', focused);
                listen(canvas, 'blur', focused);
                listen(canvas, 'webglcontextlost', function(event) {
                    event.preventDefault();
                    signals(8, 0, 0, 0, 0);
                });
                listen(canvas, 'webglcontextrestored', function() { signals(9, 0, 0, 0, 0); });
                listen(document, 'fullscreenchange', function() {
                    if (!isFull()) {
                        wantedFull = false;
                    }
                });
                canvas.focus({preventScroll: true});
            },
            next: function(visible) {
                return new Promise(function(resolve) {
                    if (document.hidden === visible) {
                        resolve(null);
                        return;
                    }
                    var frame = 0;
                    function done() {
                        document.removeEventListener('visibilitychange', done);
                        cancelAnimationFrame(frame);
                        resolve(null);
                    }
                    document.addEventListener('visibilitychange', done);
                    frame = requestAnimationFrame(done);
                });
            },
            isVisible: function() {
                return !document.hidden;
            },
            fit: function() {
                var ratio = window.devicePixelRatio || 1;
                var width = Math.round(canvas.clientWidth * ratio), height = Math.round(canvas.clientHeight * ratio);
                if (canvas.width !== width || canvas.height !== height) {
                    canvas.width = width;
                    canvas.height = height;
                }
            },
            getWidth: function() {
                return canvas.width;
            },
            getHeight: function() {
                return canvas.height;
            },
            isFullScreenSupported: function() {
                return !!(canvas.requestFullscreen && document.fullscreenEnabled);
            },
            setFullScreen: function(full) {
                wantedFull = full;
                if (full) {
                    askFull();
                } else if (isFull()) {
                    document.exitFullscreen();
                }
            },
            isFullScreen: function() {
                return wantedFull;
            },
            setCaptured: function(captured) {
                wantedLock = captured;
                if (captured) {
                    askLock();
                } else if (document.pointerLockElement === canvas) {
                    document.exitPointerLock();
                }
            },
            setCursorVisible: function(visible) {
                canvas.style.cursor = visible ? '' : 'none';
            },
            setTextEntry: function(started) {
                var last = wantedText;
                wantedText = started;
                if (started) {
                    moveFocus(field);
                } else if (last) {
                    if (document.activeElement === field) {
                        moveFocus(canvas);
                    }
                    resetField();
                }
            },
            setCaret: function(x, y, height) {
                var box = canvas.getBoundingClientRect();
                field.style.left = box.left + x / ratioX() + 'px';
                field.style.top = box.top + y / ratioY() + 'px';
                field.style.height = Math.max(1, height / ratioY()) + 'px';
            },
            copy: function(text) {
                function copyEvent() {
                    document.addEventListener('copy', function(event) {
                        event.preventDefault();
                        event.stopPropagation();
                        event.clipboardData.setData('text/plain', text);
                    }, {once: true, capture: true});
                    document.execCommand('copy');
                }
                // The first one needs a page served with https, or on the computer itself.
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(text).catch(copyEvent);
                } else {
                    copyEvent();
                }
            },
            getCoveredHeight: function() {
                var shown = window.visualViewport;
                if (!shown || Math.abs(shown.scale - 1) > 0.01) {
                    return 0;
                }
                var bottom = Math.min(window.innerHeight, canvas.getBoundingClientRect().bottom);
                return Math.max(0, Math.round((bottom - shown.offsetTop - shown.height) * ratioY()));
            },
            close: function() {
                end.abort();
                field.remove();
                this.setFullScreen(false);
                this.setCaptured(false);
                this.setCursorVisible(true);
            },
            getGl: function() {
                return canvas.getContext('webgl', {alpha: false, antialias: false, depth: false, stencil: false});
            }
        };
        """)
    private static native PageCanvas find(String id);

    /**
     * Sets the title of the document.
     *
     * @param title The title.
     */
    @JSBody(params = "title", script = "document.title = title;")
    private static native void setDocumentTitle(String title);

    /**
     * Sets the icon of the document.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels.
     */
    @JSBody(params =
    {
        "width", "height", "argb"
    }, script = """
        var canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;
        var context = canvas.getContext('2d'), image = context.createImageData(width, height);
        for (var i = 0; i < argb.length; i++) {
            var color = argb[i];
            image.data[i * 4] = color >> 16 & 255;
            image.data[i * 4 + 1] = color >> 8 & 255;
            image.data[i * 4 + 2] = color & 255;
            image.data[i * 4 + 3] = color >>> 24;
        }
        context.putImageData(image, 0, 0);
        var link = document.querySelector('link[rel~="icon"]');
        if (!link) {
            link = document.createElement('link');
            link.rel = 'icon';
            document.head.appendChild(link);
        }
        link.type = 'image/png';
        link.href = canvas.toDataURL('image/png');
        """)
    private static native void setDocumentIcon(int width, int height, Int32Array argb);

    /** Canvas. */
    private final PageCanvas canvas;
    /** Context. */
    private final WebContext context;

    /**
     * Creates the page over its canvas.
     *
     * @param canvasId The identifier of the canvas.
     * @param logSink The log sink of the platform.
     * @throws IllegalStateException If the page has no such canvas, or the browser no WebGL.
     */
    DomPage(String canvasId, LogSink logSink)
    {
        super();
        canvas = find(canvasId);
        if (canvas == null)
        {
            throw new IllegalStateException("No canvas in the page: " + canvasId);
        }
        final WebGLRenderingContext gl = canvas.getGl();
        if (gl == null)
        {
            throw new IllegalStateException("The browser has no WebGL");
        }
        context = new WebContext(gl, logSink);
    }

    /**
     * Gives a signal of the canvas to who listens.
     *
     * @param listener The listener.
     * @param capture Told the motion of the captured mouse.
     * @param kind What happened.
     * @param id The identity of the touch.
     * @param x The first value.
     * @param y The second value.
     * @param buttons The buttons held, or the focus.
     */
    private void signal(WebInputListener listener,
                        WebPointerCapture capture,
                        int kind,
                        int id,
                        double x,
                        double y,
                        int buttons)
    {
        switch (kind)
        {
            case PageCanvas.MOUSE -> listener.onMouse(x, y, buttons);
            case PageCanvas.LEAVE -> listener.onMouseLeave();
            case PageCanvas.TOUCH_DOWN -> listener.onTouchDown(id, x, y);
            case PageCanvas.TOUCH_MOVE -> listener.onTouchMove(id, x, y);
            case PageCanvas.TOUCH_UP -> listener.onTouchUp(id, x, y);
            case PageCanvas.MOTION -> capture.move(x, y);
            case PageCanvas.WHEEL -> listener.onWheel(x);
            case PageCanvas.FOCUS -> listener.onFocusChanged(buttons == 1);
            case PageCanvas.LOST -> context.lose();
            default -> context.restore();
        }
    }

    /**
     * Gives a change of a key to who listens.
     *
     * @param listener The listener.
     * @param code The place of the key.
     * @param down {@code true} if pressed.
     * @param text The character it types, empty if none.
     * @param label The character printed on it, empty if not known.
     */
    private static void key(WebInputListener listener, String code, boolean down, String text, String label)
    {
        if (text.isEmpty() && !label.isEmpty())
        {
            listener.onKeyLabel(code, label);
        }
        listener.onKey(code, down, text);
    }

    /**
     * Gives a change of the text field to who listens.
     *
     * @param listener The listener.
     * @param kind What happened.
     * @param text The text typed, composed or pasted.
     * @param value The number of characters erased, or the caret in the text composed.
     */
    private static void change(WebInputListener listener, int kind, String text, int value)
    {
        switch (kind)
        {
            case PageCanvas.TYPED -> listener.onText(text);
            case PageCanvas.ERASED -> listener.onErase(value);
            case PageCanvas.PASTED -> listener.onPaste(text);
            default -> listener.onComposition(text, value);
        }
    }

    @Override
    public GlContext getContext()
    {
        return context;
    }

    @Override
    public boolean isReady()
    {
        return context.isReady();
    }

    @Override
    public void open(WebInputListener listener, WebPointerCapture capture)
    {
        canvas.open((code, down, text, label) -> key(listener, code, down, text, label),
                    (kind, id, x, y, buttons) -> signal(listener, capture, kind, id, x, y, buttons),
                    (kind, text, value) -> change(listener, kind, text, value));
    }

    @Override
    public void await(boolean visible)
    {
        canvas.next(visible).await();
    }

    @Override
    public boolean isVisible()
    {
        return canvas.isVisible();
    }

    @Override
    public void fit()
    {
        canvas.fit();
    }

    @Override
    public int getWidth()
    {
        return canvas.getWidth();
    }

    @Override
    public int getHeight()
    {
        return canvas.getHeight();
    }

    @Override
    public boolean isFullScreenSupported()
    {
        return canvas.isFullScreenSupported();
    }

    @Override
    public void setFullScreen(boolean full)
    {
        canvas.setFullScreen(full);
    }

    @Override
    public boolean isFullScreen()
    {
        return canvas.isFullScreen();
    }

    @Override
    public void setCaptured(boolean captured)
    {
        canvas.setCaptured(captured);
    }

    @Override
    public void setCursorVisible(boolean visible)
    {
        canvas.setCursorVisible(visible);
    }

    @Override
    public void setTextEntry(boolean started)
    {
        canvas.setTextEntry(started);
    }

    @Override
    public void setCaret(int x, int y, int height)
    {
        canvas.setCaret(x, y, height);
    }

    @Override
    public void copy(String text)
    {
        canvas.copy(text);
    }

    @Override
    public int getCoveredHeight()
    {
        return canvas.getCoveredHeight();
    }

    @Override
    public void setTitle(String title)
    {
        setDocumentTitle(title);
    }

    @Override
    public void setIcon(int width, int height, int[] argb)
    {
        setDocumentIcon(width, height, Int32Array.copyFromJavaArray(argb));
    }

    @Override
    public void close()
    {
        canvas.close();
    }
}
