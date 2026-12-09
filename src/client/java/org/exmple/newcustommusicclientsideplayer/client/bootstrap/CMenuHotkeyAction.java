package org.exmple.newcustommusicclientsideplayer.client.bootstrap;

import com.mojang.blaze3d.platform.InputConstants;

enum CMenuHotkeyAction {
    TOGGLE, PAUSE, KILL, VOLUME_UP, VOLUME_DOWN, PREVIOUS, NEXT, OPEN, PASS;

    static CMenuHotkeyAction forPress(int key, boolean toggleChord, boolean enabled, boolean pause, boolean kill, boolean openMenu) {
        if (toggleChord) return TOGGLE;
        if (enabled) {
            if (kill) return KILL;
            if (pause) return PAUSE;
            switch (key) {
                case InputConstants.KEY_UP: return VOLUME_UP;
                case InputConstants.KEY_DOWN: return VOLUME_DOWN;
                case InputConstants.KEY_LEFT: return PREVIOUS;
                case InputConstants.KEY_RIGHT: return NEXT;
            }
        }
        return openMenu ? OPEN : PASS;
    }
}
