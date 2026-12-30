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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.SystemClock;
import android.os.Vibrator;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.input.android.AndroidInput;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs {@code AndroidInput} on Android API 26 (ADR-0122, REQ-IN-002, REQ-IN-004, REQ-IN-005): the cases of the
 * {@code InputDeviceContract} of {@code input-api} replicated in JUnit 4 (detached at creation, press, hold and
 * release, key repeat, a tap within one step, detach, change of state, focus loss, the index and connection, the touch
 * positions converted at delivery with their exit and detach, taps posted from the main thread while the steps run on
 * another thread, each seen by exactly one step), and the Android parts the JVM tests cannot reach: the key mapping
 * through the surface with the keys passed on to the system, the touch pointers of multi-touch events and a pinch read
 * from them, the limit of ten touches and the cancel, a gamepad connected by its first event with its buttons, axes and
 * hat, and the back key, a close request unless bound. The events are synthesized {@link KeyEvent} and
 * {@link MotionEvent} dispatched to the surface on the main thread; the platform is started with a loop driver that
 * does nothing, so the test thread is the runtime thread: it delivers the inbox and advances the states. Expected
 * values are the ones of the JVM tests of {@code input-android} (AndroidCodesTest, AndroidTouchesTest,
 * AndroidGamepadsTest, AndroidRouterTest, AndroidRouterContractTest).
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidInputTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Android device id of the synthesized gamepad, no real device. */
    private static final int GAMEPAD = 7_000;
    /** Taps of the threaded test. */
    private static final int TAPS = 200;
    /** Steps per iteration of the threaded test, in turn. */
    private static final int[] STEPS =
    {
        0, 1, 3
    };
    /** Waiting limit in milliseconds. */
    private static final long TIMEOUT = 20_000L;
    /** Time given to the on-screen keyboard to show, in milliseconds. */
    private static final long KEYBOARD = 15_000L;
    /** Polling period in milliseconds. */
    private static final long POLL = 20L;
    /** Tolerance of the axis values, read from the float values of an event. */
    private static final double EPSILON = 1E-6;
    /** Digital action bound to space. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action bound to the letter A. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Digital action bound to the left pointer button. */
    private static final Action TOUCH = new Action(2, "touch", ActionKind.DIGITAL);
    /** Digital action bound to gamepad A. */
    private static final Action BUTTON = new Action(3, "button", ActionKind.DIGITAL);
    /** Digital action bound to the left D-pad button. */
    private static final Action PAD_LEFT = new Action(4, "pad_left", ActionKind.DIGITAL);
    /** Analog action bound to the left stick X, without dead zone. */
    private static final Action STEER = new Action(5, "steer", ActionKind.ANALOG);
    /** Analog action bound to the right trigger, without dead zone. */
    private static final Action THROTTLE = new Action(6, "throttle", ActionKind.ANALOG);
    /** Digital action bound to the back key, in the bindings that bind it. */
    private static final Action BACK = new Action(7, "back", ActionKind.DIGITAL);

    /**
     * Returns the bindings of the tests.
     *
     * @param back {@code true} to bind {@link Key#BACK}.
     * @return The bindings.
     */
    private static Bindings bindings(boolean back)
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                             .bind(FIRE, Key.A)
                                                             .bind(TOUCH, PointerButton.LEFT)
                                                             .bind(BUTTON, GamepadButton.A)
                                                             .bind(PAD_LEFT, GamepadButton.DPAD_LEFT)
                                                             .bindAxis(STEER, GamepadAxis.LEFT_X, 1, 0.0)
                                                             .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0);
        if (back)
        {
            builder.bind(BACK, Key.BACK);
        }
        return builder.build();
    }

    /**
     * Returns the state of an action as text: down, pressed, released.
     *
     * @param state The state.
     * @param action The action.
     * @return The text, for example {@code "D P -"}.
     */
    private static String edges(InputState state, Action action)
    {
        return (state.isDown(action) ? "D" : "-")
               + (state.wasPressed(action) ? " P" : " -")
               + (state.wasReleased(action) ? " R" : " -");
    }

    /**
     * Creates a key event of a keyboard.
     *
     * @param action {@link KeyEvent#ACTION_DOWN} or {@link KeyEvent#ACTION_UP}.
     * @param keyCode The Android key code.
     * @param repeat The repeat count.
     * @return The event.
     */
    private static KeyEvent key(int action, int keyCode, int repeat)
    {
        return new KeyEvent(0L,
                            0L,
                            action,
                            keyCode,
                            repeat,
                            0,
                            KeyCharacterMap.VIRTUAL_KEYBOARD,
                            0,
                            0,
                            android.view.InputDevice.SOURCE_KEYBOARD);
    }

    /**
     * Creates a key event of the synthesized gamepad.
     *
     * @param action {@link KeyEvent#ACTION_DOWN} or {@link KeyEvent#ACTION_UP}.
     * @param keyCode The Android key code.
     * @return The event.
     */
    private static KeyEvent pad(int action, int keyCode)
    {
        return new KeyEvent(0L, 0L, action, keyCode, 0, 0, GAMEPAD, 0, 0, android.view.InputDevice.SOURCE_GAMEPAD);
    }

    /**
     * Creates a touch event.
     *
     * @param action The action, with the pointer index for a pointer going down or up.
     * @param ids The Android pointer ids, one per pointer of the event.
     * @param xs The horizontal positions, in pixels of the surface.
     * @param ys The vertical positions, in pixels of the surface.
     * @return The event, to recycle.
     */
    private static MotionEvent touch(int action, int[] ids, float[] xs, float[] ys)
    {
        final MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[ids.length];
        final MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = ids[i];
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = xs[i];
            coords[i].y = ys[i];
            coords[i].pressure = 1.0F;
            coords[i].size = 1.0F;
        }
        return MotionEvent.obtain(0L,
                                  0L,
                                  action,
                                  ids.length,
                                  properties,
                                  coords,
                                  0,
                                  0,
                                  1.0F,
                                  1.0F,
                                  0,
                                  0,
                                  android.view.InputDevice.SOURCE_TOUCHSCREEN,
                                  0);
    }

    /**
     * Creates a touch event of one pointer.
     *
     * @param action The action.
     * @param id The Android pointer id.
     * @param x The horizontal position, in pixels of the surface.
     * @param y The vertical position, in pixels of the surface.
     * @return The event, to recycle.
     */
    private static MotionEvent touch(int action, int id, float x, float y)
    {
        return touch(action, new int[]
        {
            id
        }, new float[]
        {
            x
        }, new float[]
        {
            y
        });
    }

    /**
     * Returns the action of a pointer going down or up, with its index in the event.
     *
     * @param action {@link MotionEvent#ACTION_POINTER_DOWN} or {@link MotionEvent#ACTION_POINTER_UP}.
     * @param index The index of the pointer in the event.
     * @return The action.
     */
    private static int pointerAction(int action, int index)
    {
        return action | index << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
    }

    /**
     * Creates a joystick event of the synthesized gamepad.
     *
     * @param axes The Android axes, each followed by its value in {@code values}.
     * @param values The values of the axes.
     * @return The event, to recycle.
     */
    private static MotionEvent joystick(int[] axes, float[] values)
    {
        final MotionEvent.PointerProperties[] properties =
        {
            new MotionEvent.PointerProperties()
        };
        properties[0].id = 0;
        properties[0].toolType = MotionEvent.TOOL_TYPE_UNKNOWN;
        final MotionEvent.PointerCoords[] coords =
        {
            new MotionEvent.PointerCoords()
        };
        for (int i = 0; i < axes.length; i++)
        {
            coords[0].setAxisValue(axes[i], values[i]);
        }
        return MotionEvent.obtain(0L,
                                  0L,
                                  MotionEvent.ACTION_MOVE,
                                  1,
                                  properties,
                                  coords,
                                  0,
                                  0,
                                  1.0F,
                                  1.0F,
                                  GAMEPAD,
                                  0,
                                  android.view.InputDevice.SOURCE_JOYSTICK,
                                  0);
    }

    /** Platform under test, started on the activity. */
    private AndroidPlatform platform;
    /** Input under test. */
    private AndroidInput input;
    /** Surface of the platform. */
    private View view;
    /** Inbox of the platform, delivered by the test thread. */
    private Inbox inbox;
    /** Loop driver of the platform, doing nothing. */
    private Driver driver;
    /** Activity of the platform. */
    private ActivityScenario<GameActivity> scenario;

    /**
     * Creates the test.
     */
    public AndroidInputTest()
    {
        super();
    }

    /**
     * Starts the platform and its input on the test activity, then delivers the inbox until the surface reported its
     * size.
     */
    @Before
    public void setUp()
    {
        scenario = ActivityScenario.launch(GameActivity.class);
        driver = new Driver();
        scenario.onActivity(activity ->
        {
            final AndroidLogSink sink = new AndroidLogSink();
            inbox = new GameLoop(LoopConfig.DEFAULT, new Log(sink), step ->
            {
                // The test advances the states itself.
            }, (alpha, delta) ->
            {
                // Nothing is drawn.
            }).getInbox();
            platform = new AndroidPlatform(activity,
                                           WIDTH,
                                           HEIGHT,
                                           new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                              null,
                                                              null,
                                                              ScalingPolicy.FIT,
                                                              Collections.emptyList()),
                                           sink);
            input = new AndroidInput(platform, inbox);
            platform.start(driver, inbox);
            view = platform.getView();
        });
        final long end = SystemClock.uptimeMillis() + TIMEOUT;
        while (platform.getSurfaceWidth() == 0 && SystemClock.uptimeMillis() < end)
        {
            inbox.deliverAll();
            SystemClock.sleep(POLL);
        }
        assertTrue(platform.getSurfaceWidth() > 0);
    }

    /**
     * Closes the activity.
     */
    @After
    public void tearDown()
    {
        scenario.close();
    }

    /**
     * Dispatches key events to the surface on the main thread.
     *
     * @param events The events.
     * @return Whether the surface consumed the last one.
     */
    private boolean dispatch(KeyEvent... events)
    {
        final AtomicBoolean consumed = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
        {
            for (final KeyEvent event : events)
            {
                consumed.set(view.dispatchKeyEvent(event));
            }
        });
        return consumed.get();
    }

    /**
     * Dispatches a touch event to the surface on the main thread, then recycles it.
     *
     * @param event The event.
     */
    private void dispatch(MotionEvent event)
    {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> view.dispatchTouchEvent(event));
        event.recycle();
    }

    /**
     * Dispatches a joystick event to the surface on the main thread, then recycles it.
     *
     * @param event The event.
     * @return Whether the surface consumed it.
     */
    private boolean dispatchGeneric(MotionEvent event)
    {
        final AtomicBoolean consumed = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation()
                               .runOnMainSync(() -> consumed.set(view.dispatchGenericMotionEvent(event)));
        event.recycle();
        return consumed.get();
    }

    /**
     * Presses and releases a key of a keyboard.
     *
     * @param keyCode The Android key code.
     * @param down {@code true} for a press.
     */
    private void key(int keyCode, boolean down)
    {
        dispatch(key(down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, keyCode, 0));
    }

    /**
     * Gives the loss of the window focus to the surface, as the system does.
     */
    private void focusLost()
    {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> view.dispatchWindowFocusChanged(false));
    }

    /**
     * Delivers the inbox and runs one step of a state.
     *
     * @param state The state.
     */
    private void step(InputState state)
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Returns the geometry of the presented frame, read on the test thread, the runtime thread of this test.
     *
     * @return The geometry.
     */
    private PresentationGeometry geometry()
    {
        return platform.getPresentationGeometry();
    }

    /**
     * The arguments and the thread of the creation are checked; the device is detached, index 0, always connected,
     * with its gamepad slots after it.
     */
    @Test
    public void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new AndroidInput(null, inbox));
        assertThrows(IllegalStateException.class, () -> new AndroidInput(platform, inbox));
        assertFalse(input.isAttached());
        assertEquals(0, input.getIndex());
        assertTrue(input.isConnected());
        assertEquals(InputState.DEVICES - 1, input.getGamepadCount());
        for (int slot = 0; slot < input.getGamepadCount(); slot++)
        {
            assertEquals(slot + 1, input.getGamepad(slot).getIndex());
        }
        assertThrows(IllegalArgumentException.class, () -> input.getGamepad(-1));
        assertThrows(IllegalArgumentException.class, () -> input.getGamepad(InputState.DEVICES - 1));
        assertEquals(0L, input.getDroppedCount());
        assertThrows(IllegalArgumentException.class, () -> input.attach(null));
    }

    /**
     * A device starts detached and drops its events; once attached, a key held before counts from its next press
     * (contract case).
     */
    @Test
    public void testDetachedAtCreation()
    {
        final InputState state = new InputState(bindings(false));

        key(KeyEvent.KEYCODE_SPACE, true);
        step(state);
        assertEquals("- - -", edges(state, JUMP));

        input.attach(state);
        assertTrue(input.isAttached());
        assertTrue(input.isAttachedTo(state));
        key(KeyEvent.KEYCODE_SPACE, true);
        step(state);
        assertEquals("- - -", edges(state, JUMP));

        key(KeyEvent.KEYCODE_SPACE, false);
        key(KeyEvent.KEYCODE_SPACE, true);
        step(state);
        assertEquals("D P -", edges(state, JUMP));
    }

    /**
     * A press, a hold and a release give one edge each, at the step after they arrived; a repeated key down is no
     * press; a tap within one step gives both edges (contract cases).
     */
    @Test
    public void testPressRepeatTap()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);

        assertTrue(dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE, 0)));
        assertEquals("- - -", edges(state, JUMP));
        step(state);
        assertEquals("D P -", edges(state, JUMP));
        assertTrue(dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE, 1)));
        step(state);
        assertEquals("D - -", edges(state, JUMP));
        key(KeyEvent.KEYCODE_SPACE, false);
        step(state);
        assertEquals("- - R", edges(state, JUMP));
        step(state);
        assertEquals("- - -", edges(state, JUMP));

        key(KeyEvent.KEYCODE_A, true);
        key(KeyEvent.KEYCODE_A, false);
        step(state);
        assertEquals("- P R", edges(state, FIRE));
    }

    /**
     * Detaching releases what the device holds at the next step and drops its events; attaching to another state
     * moves the device (contract cases).
     */
    @Test
    public void testDetachAndChangeState()
    {
        final InputState state = new InputState(bindings(false));
        final InputState other = new InputState(bindings(false));
        input.attach(state);
        key(KeyEvent.KEYCODE_SPACE, true);
        step(state);

        input.detach();
        assertFalse(input.isAttached());
        state.advance();
        assertEquals("- - R", edges(state, JUMP));
        key(KeyEvent.KEYCODE_A, true);
        step(state);
        assertEquals("- - -", edges(state, FIRE));

        input.attach(state);
        key(KeyEvent.KEYCODE_A, false);
        key(KeyEvent.KEYCODE_A, true);
        step(state);
        input.attach(other);
        assertTrue(input.isAttachedTo(other));
        assertFalse(input.isAttachedTo(state));
        state.advance();
        assertEquals("- - R", edges(state, FIRE));
        key(KeyEvent.KEYCODE_SPACE, false);
        key(KeyEvent.KEYCODE_SPACE, true);
        step(other);
        assertEquals("D P -", edges(other, JUMP));
    }

    /**
     * The keys of a keyboard map to the engine keys through the surface; the directional keys are the arrows; a key
     * without engine code is passed on to the system.
     */
    @Test
    public void testKeyMapping()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final int[][] keys =
        {
            {
                KeyEvent.KEYCODE_Z, Key.Z
            },
            {
                KeyEvent.KEYCODE_7, Key.DIGIT_7
            },
            {
                KeyEvent.KEYCODE_F12, Key.F12
            },
            {
                KeyEvent.KEYCODE_DPAD_LEFT, Key.LEFT
            },
            {
                KeyEvent.KEYCODE_DEL, Key.BACKSPACE
            },
            {
                KeyEvent.KEYCODE_FORWARD_DEL, Key.DELETE
            },
            {
                KeyEvent.KEYCODE_CTRL_RIGHT, Key.CONTROL_RIGHT
            },
            {
                KeyEvent.KEYCODE_ESCAPE, Key.ESCAPE
            }
        };
        for (final int[] pair : keys)
        {
            assertTrue(dispatch(key(KeyEvent.ACTION_DOWN, pair[0], 0)));
            step(state);
            assertEquals(pair[1], state.getPressedCode());
            assertTrue(dispatch(key(KeyEvent.ACTION_UP, pair[0], 0)));
        }
        step(state);

        assertFalse(dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP, 0),
                             key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP, 0)));
        assertFalse(dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_NUM_LOCK, 0)));
        step(state);
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }

    /**
     * Touches take the lowest free pointer index, positions converted at delivery with the presentation geometry and
     * flagged outside beyond the presented frame; pointer 0 is the left pointer button; a touch that ends keeps its
     * last position flagged outside; detaching flags the pointers outside (contract cases).
     */
    @Test
    public void testTouches()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final PresentationGeometry geometry = geometry();
        final int x = geometry.x() + geometry.width() / 4;
        final int y = geometry.y() + geometry.height() / 2;
        final int outside = -5;

        dispatch(touch(MotionEvent.ACTION_DOWN, 3, x, y));
        step(state);
        assertEquals(geometry.toLogicalX(x), state.getPointerX(0), 0.0);
        assertEquals(geometry.toLogicalY(y), state.getPointerY(0), 0.0);
        assertTrue(state.isPointerInside(0));
        assertEquals("D P -", edges(state, TOUCH));

        dispatch(touch(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), new int[]
        {
            3, 8
        }, new float[]
        {
            x, outside
        }, new float[]
        {
            y, y
        }));
        step(state);
        assertEquals(geometry.toLogicalX(outside), state.getPointerX(1), 0.0);
        assertEquals(geometry.contains(outside, y), state.isPointerInside(1));
        assertEquals("D - -", edges(state, TOUCH));

        dispatch(touch(pointerAction(MotionEvent.ACTION_POINTER_UP, 0), new int[]
        {
            3, 8
        }, new float[]
        {
            x + 2, outside
        }, new float[]
        {
            y, y
        }));
        step(state);
        assertEquals(geometry.toLogicalX(x + 2), state.getPointerX(0), 0.0);
        assertFalse(state.isPointerInside(0));
        assertEquals("- - R", edges(state, TOUCH));

        dispatch(touch(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), new int[]
        {
            8, 9
        }, new float[]
        {
            outside, x
        }, new float[]
        {
            y, y
        }));
        step(state);
        assertTrue(state.isPointerInside(0));
        assertEquals("D P -", edges(state, TOUCH));

        input.detach();
        state.advance();
        assertFalse(state.isPointerInside(0));
        assertFalse(state.isPointerInside(1));
        assertEquals("- - R", edges(state, TOUCH));
    }

    /**
     * Two touches of one multi-touch gesture reach two pointers, and a {@link PinchGesture} fed by them gives the ratio
     * of their logical distances as the scale of the step, then ends when one finger is lifted (REQ-IN-011, ADR-0353).
     */
    @Test
    public void testPinch()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final PinchGesture pinch = new PinchGesture();
        final PresentationGeometry geometry = geometry();
        final float middle = geometry.x() + geometry.width() / 2.0F;
        final float y = geometry.y() + geometry.height() / 2.0F;
        final float near = geometry.width() / 10.0F;
        final float far = geometry.width() / 5.0F;

        dispatch(touch(MotionEvent.ACTION_DOWN, 4, middle - near, y));
        dispatch(touch(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), new int[]
        {
            4, 6
        }, new float[]
        {
            middle - near, middle + near
        }, new float[]
        {
            y, y
        }));
        step(state);
        pinch.update(state, pointer -> true);
        assertTrue(pinch.wasStarted());
        assertEquals(0, pinch.getFirst());
        assertEquals(1, pinch.getSecond());
        final double before = geometry.toLogicalX(middle + near) - geometry.toLogicalX(middle - near);

        dispatch(touch(MotionEvent.ACTION_MOVE, new int[]
        {
            4, 6
        }, new float[]
        {
            middle - far, middle + far
        }, new float[]
        {
            y, y
        }));
        step(state);
        pinch.update(state, pointer -> true);
        final double after = geometry.toLogicalX(middle + far) - geometry.toLogicalX(middle - far);
        assertEquals(after / before, pinch.getScale(), EPSILON);
        assertEquals(geometry.toLogicalX(middle), pinch.getCenterX(), 1.0);

        dispatch(touch(pointerAction(MotionEvent.ACTION_POINTER_UP, 1), new int[]
        {
            4, 6
        }, new float[]
        {
            middle - far, middle + far
        }, new float[]
        {
            y, y
        }));
        step(state);
        pinch.update(state, pointer -> true);
        assertTrue(pinch.wasEnded());
        assertEquals(1.0, pinch.getScale(), 0.0);
        dispatch(touch(MotionEvent.ACTION_UP, 4, middle - far, y));
        step(state);
    }

    /**
     * Ten touches take the ten pointer indexes, an eleventh is ignored; a cancel ends every touch.
     */
    @Test
    public void testTouchLimitAndCancel()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final PresentationGeometry geometry = geometry();
        final int count = InputState.POINTERS + 1;
        final int[] ids = new int[count];
        final float[] xs = new float[count];
        final float[] ys = new float[count];
        for (int i = 0; i < count; i++)
        {
            ids[i] = i;
            xs[i] = geometry.x() + i;
            ys[i] = geometry.y() + geometry.height() / 2.0F;
            final int[] someIds = Arrays.copyOf(ids, i + 1);
            final float[] someXs = Arrays.copyOf(xs, i + 1);
            final float[] someYs = Arrays.copyOf(ys, i + 1);
            final int action = i == 0 ? MotionEvent.ACTION_DOWN : pointerAction(MotionEvent.ACTION_POINTER_DOWN, i);
            dispatch(touch(action, someIds, someXs, someYs));
        }
        step(state);
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            assertEquals(geometry.toLogicalX(xs[pointer]), state.getPointerX(pointer), 0.0);
            assertTrue(state.isPointerInside(pointer));
        }

        dispatch(touch(MotionEvent.ACTION_CANCEL, ids, xs, ys));
        step(state);
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            assertFalse(state.isPointerInside(pointer));
        }
        assertEquals("- - R", edges(state, TOUCH));
    }

    /**
     * Focus loss releases the keys, the left pointer button and the gamepad buttons and axes at the next step, keeps
     * the pointer positions and the attachment; a key pressed again counts (contract cases).
     */
    @Test
    public void testFocusLost()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final int slot = freeSlot();
        input.getGamepad(slot).attach(state);
        final PresentationGeometry geometry = geometry();
        final int x = geometry.x() + geometry.width() / 2;
        final int y = geometry.y() + geometry.height() / 2;
        key(KeyEvent.KEYCODE_SPACE, true);
        dispatch(touch(MotionEvent.ACTION_DOWN, 0, x, y));
        dispatch(pad(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A));
        dispatchGeneric(joystick(new int[]
        {
            MotionEvent.AXIS_RTRIGGER
        }, new float[]
        {
            0.5F
        }));
        step(state);
        assertEquals(0.5, state.getValue(THROTTLE), EPSILON);

        focusLost();
        step(state);
        assertEquals("- - R", edges(state, JUMP));
        assertEquals("- - R", edges(state, TOUCH));
        assertEquals("- - R", edges(state, BUTTON));
        assertEquals(0.0, state.getValue(THROTTLE), 0.0);
        assertTrue(state.isPointerInside(0));
        assertEquals(geometry.toLogicalX(x), state.getPointerX(0), 0.0);
        assertTrue(input.isAttached());

        key(KeyEvent.KEYCODE_SPACE, false);
        key(KeyEvent.KEYCODE_SPACE, true);
        step(state);
        assertEquals("D P -", edges(state, JUMP));
    }

    /**
     * The device of the keys and touches rumbles the vibrator of the phone, the manifest of this application declaring
     * {@code android.permission.VIBRATE}: it can when the phone has a vibrator, and a rumble and its stop reach the
     * system; a gamepad synthesized without a real device has no vibrator (REQ-IN-007, ADR-0202).
     */
    @Test
    public void testRumble()
    {
        final Vibrator vibrator = InstrumentationRegistry.getInstrumentation()
                                                         .getTargetContext()
                                                         .getSystemService(Vibrator.class);
        assertEquals(vibrator != null && vibrator.hasVibrator(), input.canRumble());
        input.rumble(0.5, 0.25, 0.05);
        input.rumble(0.0, 0.0, 0.05);
        input.stopRumble();
        assertThrows(IllegalArgumentException.class, () -> input.rumble(0.5, 0.5, 0.0));

        final InputState state = new InputState(bindings(false));
        final int slot = freeSlot();
        final InputDevice pad = input.getGamepad(slot);
        pad.attach(state);
        dispatch(pad(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A));
        step(state);
        assertTrue(pad.isConnected());
        assertFalse(pad.canRumble());
        pad.rumble(1.0, 1.0, 0.05);
        pad.stopRumble();
        focusLost();
        input.rumble(0.5, 0.5, 0.05);
        assertEquals(vibrator != null && vibrator.hasVibrator(), input.canRumble());
    }

    /**
     * The view accepts a text only while the entry is started; what the input method types, composes and erases reaches
     * the state, and its action is the enter key; nothing is left composed after a stop, whatever it still gives. The
     * keyboard covers a part of the surface once shown, nothing once the entry stops.
     */
    @Test
    public void testTextEntry()
    {
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.ENTER)
                                                                     .bind(FIRE, Key.BACKSPACE)
                                                                     .build());
        input.attach(state);
        final TextEntry entry = platform.getCapability(TextEntry.class);
        assertFalse(entry.isStarted());
        assertFalse(view.onCheckIsTextEditor());
        assertNull(view.onCreateInputConnection(new EditorInfo()));

        entry.start();
        final long end = SystemClock.uptimeMillis() + KEYBOARD;
        while (entry.getCoveredHeight() == 0 && SystemClock.uptimeMillis() < end)
        {
            SystemClock.sleep(POLL);
        }
        // A device set to use a physical keyboard may show none: the height is logged, not required.
        android.util.Log.i("lionengine", "keyboard covers " + entry.getCoveredHeight() + " of " + platform.getSurfaceHeight());
        assertTrue(entry.getCoveredHeight() < platform.getSurfaceHeight());

        final AtomicReference<InputConnection> link = new AtomicReference<>();
        onMain(() -> link.set(view.onCreateInputConnection(new EditorInfo())));
        assertTrue(view.onCheckIsTextEditor());
        final InputConnection connection = link.get();
        onMain(() ->
        {
            connection.commitText("ab\u00e9", 1);
            connection.setComposingText("kana", 0);
        });
        step(state);
        assertEquals("ab\u00e9", state.getTypedText().applyTo(new StringBuilder()).toString());
        assertEquals("kana", state.getComposition().getText());
        assertEquals(0, state.getComposition().getCaret());

        onMain(() ->
        {
            connection.finishComposingText();
            connection.deleteSurroundingText(6, 0);
            connection.performEditorAction(EditorInfo.IME_ACTION_DONE);
        });
        step(state);
        assertFalse(state.getComposition().isActive());
        assertEquals(2, state.getTypedText().getErasedCount());
        assertEquals(0, state.getTypedText().getCount());
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasPressed(FIRE));

        onMain(() -> connection.setComposingText("x", 1));
        entry.stop();
        onMain(connection::finishComposingText);
        step(state);
        assertFalse(state.getComposition().isActive());
        assertEquals(0, state.getTypedText().getCount());
        assertEquals(0, entry.getCoveredHeight());
        assertFalse(view.onCheckIsTextEditor());
    }

    /**
     * The buttons of an input method to paste, copy, cut and select reach the game as one edit each, while the entry is
     * started only.
     */
    @Test
    public void testInputMethodActions()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        platform.getCapability(Clipboard.class).setText("copied");
        final TextEntry entry = platform.getCapability(TextEntry.class);
        entry.start();
        final AtomicReference<InputConnection> link = new AtomicReference<>();
        final long end = SystemClock.uptimeMillis() + KEYBOARD;
        while (link.get() == null && SystemClock.uptimeMillis() < end)
        {
            onMain(() -> link.set(view.onCreateInputConnection(new EditorInfo())));
        }

        assertEquals(TextEdit.PASTE, perform(state, link.get(), android.R.id.paste));
        assertEquals("copied", state.getTextEdits().getText(0));
        assertEquals(TextEdit.COPY, perform(state, link.get(), android.R.id.copy));
        assertEquals(TextEdit.CUT, perform(state, link.get(), android.R.id.cut));
        assertEquals(TextEdit.SELECT_ALL, perform(state, link.get(), android.R.id.selectAll));

        entry.stop();
        onMain(() ->
        {
            // The entry stops on the main thread: nothing left to do here but to let it run first.
        });
        final AtomicBoolean done = new AtomicBoolean(true);
        onMain(() -> done.set(link.get().performContextMenuAction(android.R.id.copy)));
        assertFalse(done.get());
    }

    /**
     * Asks an action of the input method, then returns the only edit of the step.
     *
     * @param state The input state.
     * @param connection The link of the input method.
     * @param action The action.
     * @return The edit.
     */
    private TextEdit perform(InputState state, InputConnection connection, int action)
    {
        onMain(() -> assertTrue(connection.performContextMenuAction(action)));
        step(state);
        assertEquals(1, state.getTextEdits().getCount());
        return state.getTextEdits().getKind(0);
    }

    /**
     * A text copied is read back, and pasted by the shortcut of a keyboard while the entry is started, as one edit.
     */
    @Test
    public void testClipboard()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final Clipboard clipboard = platform.getCapability(Clipboard.class);
        clipboard.setText("copied");
        assertEquals("copied", clipboard.getText());

        final TextEntry entry = platform.getCapability(TextEntry.class);
        entry.start();
        dispatch(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT));
        dispatch(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_V));
        step(state);
        entry.stop();
        assertEquals("copied", state.getTextEdits().getText(state.getTextEdits().getCount() - 1));
    }

    /**
     * Runs an action on the main thread, after those already asked, and waits for it.
     *
     * @param action The action.
     */
    private static void onMain(Runnable action)
    {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
    }

    /**
     * A gamepad is connected by its first event in the lowest free slot, with the connection edge of the slot index;
     * its buttons, sticks, triggers (the larger of the trigger and gas axes) and hat reach the state; the keys of the
     * gamepad do not reach the keyboard device.
     */
    @Test
    public void testGamepad()
    {
        final InputState state = new InputState(bindings(false));
        final InputState keys = new InputState(bindings(false));
        input.attach(keys);
        final int slot = freeSlot();
        final InputDevice gamepad = input.getGamepad(slot);
        gamepad.attach(state);
        assertFalse(gamepad.isConnected());

        assertTrue(dispatch(pad(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A)));
        step(state);
        keys.advance();
        assertTrue(gamepad.isConnected());
        assertTrue(state.wasConnected(slot + 1));
        assertEquals("D P -", edges(state, BUTTON));
        assertEquals(InputState.NO_CODE, keys.getPressedCode());

        assertTrue(dispatchGeneric(joystick(new int[]
        {
            MotionEvent.AXIS_X, MotionEvent.AXIS_GAS, MotionEvent.AXIS_HAT_X
        }, new float[]
        {
            0.5F, 0.75F, -1.0F
        })));
        dispatch(pad(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_A));
        step(state);
        assertEquals(0.5, state.getValue(STEER), EPSILON);
        assertEquals(0.75, state.getValue(THROTTLE), EPSILON);
        assertEquals("D P -", edges(state, PAD_LEFT));
        assertEquals("- - R", edges(state, BUTTON));

        dispatchGeneric(joystick(new int[]
        {
            MotionEvent.AXIS_HAT_X
        }, new float[]
        {
            0.0F
        }));
        step(state);
        assertEquals("- - R", edges(state, PAD_LEFT));
        assertEquals(0.0, state.getValue(STEER), 0.0);
        assertFalse(state.wasConnected(slot + 1));
    }

    /**
     * The back key is the key {@link Key#BACK} and, while the attached state does not bind it, the close request of
     * the platform: the loop is stopped.
     */
    @Test
    public void testBackCloses()
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);

        assertTrue(dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)));
        assertTrue(dispatch(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)));
        step(state);
        assertEquals(Key.BACK, state.getPressedCode());
        assertTrue(driver.stopped.get());
    }

    /**
     * While the attached state binds {@link Key#BACK}, the back key is a key only: the close request is vetoed.
     */
    @Test
    public void testBackBound()
    {
        final InputState state = new InputState(bindings(true));
        input.attach(state);

        dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0));
        step(state);
        assertEquals("D P -", edges(state, BACK));
        dispatch(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0));
        step(state);
        assertEquals("- - R", edges(state, BACK));
        assertFalse(driver.stopped.get());
    }

    /**
     * Taps dispatched on the main thread while the test thread runs zero, one or several steps per delivery: each
     * press and release is seen by exactly one step (contract case).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testOtherThreadExactlyOnce() throws InterruptedException
    {
        final InputState state = new InputState(bindings(false));
        input.attach(state);
        final AtomicInteger pressed = new AtomicInteger();
        final AtomicInteger released = new AtomicInteger();
        final AtomicReference<AssertionError> failure = new AtomicReference<>();
        final Thread producer = new Thread(() ->
        {
            final long end = SystemClock.uptimeMillis() + TIMEOUT;
            for (int i = 0; i < TAPS && failure.get() == null; i++)
            {
                dispatch(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE, 0),
                         key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SPACE, 0));
                while (released.get() <= i && failure.get() == null)
                {
                    if (SystemClock.uptimeMillis() > end)
                    {
                        failure.set(new AssertionError("Tap not seen in time: " + i));
                    }
                    Thread.yield();
                }
            }
        });

        producer.start();
        int iteration = 0;
        while (producer.isAlive())
        {
            inbox.deliverAll();
            for (int i = 0; i < STEPS[iteration % STEPS.length]; i++)
            {
                state.advance();
                if (state.wasPressed(JUMP))
                {
                    pressed.incrementAndGet();
                }
                if (state.wasReleased(JUMP))
                {
                    released.incrementAndGet();
                }
            }
            iteration++;
        }
        producer.join();

        assertNull(failure.get());
        assertEquals(TAPS, pressed.get());
        assertEquals(TAPS, released.get());
    }

    /**
     * Returns the first gamepad slot not taken by a gamepad of the device, after a delivery of the inbox.
     *
     * @return The slot.
     */
    private int freeSlot()
    {
        inbox.deliverAll();
        int slot = 0;
        while (input.getGamepad(slot).isConnected())
        {
            slot++;
        }
        return slot;
    }

    /**
     * Loop driver of the test: runs nothing, so the test thread delivers the inbox; records a stop.
     */
    private static final class Driver implements LoopDriver
    {
        /** Whether the loop was stopped. */
        final AtomicBoolean stopped = new AtomicBoolean();

        /**
         * Creates the driver.
         */
        Driver()
        {
            super();
        }

        @Override
        public void iterate()
        {
            // The test thread delivers the inbox and advances the states.
        }

        @Override
        public boolean isRunning()
        {
            return !stopped.get();
        }

        @Override
        public void pause()
        {
            // Nothing runs.
        }

        @Override
        public void resume()
        {
            // Nothing runs.
        }

        @Override
        public void dropLag()
        {
            // Nothing runs.
        }

        @Override
        public void stop()
        {
            stopped.set(true);
        }

        @Override
        public void setTimeScale(double scale)
        {
            // Nothing runs.
        }
    }
}
