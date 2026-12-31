// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.res.Configuration;

/** Kleuren van de menu's en het schermtoetsenbord. */
final class Theme {
    static final int DARK = 0, LIGHT = 1, AUTO = 2;

    final boolean light;
    final int panel, text, sub, focus, onFocus, key, keyAlt, shade, rail, selected;

    private Theme(boolean light) {
        this.light = light;
        panel = light ? 0xFFF8F9FA : 0xFF1E2128;
        text = light ? 0xFF1F2328 : 0xFFF1F3F4;
        sub = light ? 0xFF5A626C : 0xFFB4B9C2;
        focus = light ? 0xFF1A5FD0 : 0xFFF1F3F4;
        onFocus = light ? 0xFFFFFFFF : 0xFF17191E;
        key = light ? 0xFFFFFFFF : 0xFF343842;
        keyAlt = light ? 0xFFDDE1E6 : 0xFF292D36;
        rail = light ? 0xFFECEFF3 : 0xFF17191F;
        selected = light ? 0xFFD9E0E8 : 0xFF2B2F39;
        shade = light ? 0x66000000 : 0x99000000;
    }

    static Theme of(Context c, Store s) {
        int t = s.theme();
        if (t == AUTO) {
            int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return new Theme(night != Configuration.UI_MODE_NIGHT_YES);
        }
        return new Theme(t == LIGHT);
    }
}
