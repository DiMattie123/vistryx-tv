package androidx.test.internal.runner.lifecycle;
import androidx.test.runner.lifecycle.*;import android.app.Activity;import java.util.*;
public class ActivityLifecycleMonitorImpl implements ActivityLifecycleMonitor{final Map<Activity,Stage> m=new HashMap<>();final List<ActivityLifecycleCallback> l=new ArrayList<>();
public void addLifecycleCallback(ActivityLifecycleCallback c){l.add(c);}public void removeLifecycleCallback(ActivityLifecycleCallback c){l.remove(c);}public Stage getLifecycleStageOf(Activity a){return m.get(a);}
public Collection<Activity> getActivitiesInStage(Stage s){return new ArrayList<>();}
public void signalLifecycleChange(Stage s,Activity a){m.put(a,s);for(ActivityLifecycleCallback c:new ArrayList<>(l))c.onActivityLifecycleChanged(a,s);}}