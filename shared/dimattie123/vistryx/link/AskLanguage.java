// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

/** The first time: choose a language first, with English already selected. */
public final class AskLanguage {
    private AskLanguage() {}

    /** Does nothing if a language was already chosen. After the choice, done runs. */
    public static void show(final Activity a, final Runnable done) {
        if (Language.chosen(a)) return;
        String[] names = new String[Language.ORDER.length];
        for (int i = 0; i < names.length; i++) names[i] = Language.NAMES[Language.ORDER[i]];
        final int[] at = {0};
        new AlertDialog.Builder(a).setTitle(Language.t("language.choose")).setCancelable(false)
                .setSingleChoiceItems(names, 0, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int n) { at[0] = n; }
                }).setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int n) {
                        Language.set(a, Language.CODES[Language.ORDER[at[0]]]);
                        done.run();
                    }
                }).show();
    }
}
