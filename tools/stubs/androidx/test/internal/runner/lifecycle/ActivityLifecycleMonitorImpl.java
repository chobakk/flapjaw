package androidx.test.internal.runner.lifecycle;
import androidx.test.runner.lifecycle.*; import android.app.Activity; import java.util.*;
public class ActivityLifecycleMonitorImpl implements ActivityLifecycleMonitor {
  final Map<Activity,Stage> stages=new WeakHashMap<>(); final List<ActivityLifecycleCallback> cbs=new ArrayList<>();
  public void addLifecycleCallback(ActivityLifecycleCallback c){cbs.add(c);} public void removeLifecycleCallback(ActivityLifecycleCallback c){cbs.remove(c);}
  public Stage getLifecycleStageOf(Activity a){return stages.get(a);}
  public Collection<Activity> getActivitiesInStage(Stage s){List<Activity> l=new ArrayList<>(); for(Map.Entry<Activity,Stage> e:stages.entrySet()) if(e.getValue()==s) l.add(e.getKey()); return l;}
  public void signalLifecycleChange(Stage s, Activity a){stages.put(a,s); for(ActivityLifecycleCallback c:new ArrayList<>(cbs)) c.onActivityLifecycleChanged(a,s);}
}
