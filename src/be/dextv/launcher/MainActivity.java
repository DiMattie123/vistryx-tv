// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Het app-icoon: in DeX opent het tv-scherm, op de tablet zelf de instellingen. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Dex.isDex(this)) {
            Dex.openTv(this, getDisplay().getDisplayId());
        } else {
            startActivity(new Intent(this, SetupActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}
