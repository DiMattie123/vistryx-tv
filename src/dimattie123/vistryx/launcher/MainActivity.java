// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Het app-icoon: in DeX opent het tv-scherm, op de tablet zelf de instellingen. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Dex.isDex(this)) {
            Dex.openTv(this, Dex.display(this).getDisplayId());
        } else {
            startActivity(new Intent(this, SetupActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}
