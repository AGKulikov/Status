package android.content.pm;
import android.content.ComponentName;
import java.util.*;
public class PackageManager {
    public static final int MATCH_DIRECT_BOOT_AWARE=1, MATCH_DIRECT_BOOT_UNAWARE=2;
    public static class NameNotFoundException extends Exception {}
    public final Map<String,String> entries=new LinkedHashMap<>();
    public PackageManager() {
        entries.put("dezz.status.widget.servicemode.LauncherTrampolineActivity","launcher");
        entries.put("dezz.status.widget.LauncherActivity","home");
    }
    public List<ResolveInfo> queryIntentActivities(android.content.Intent query,int flags) {
        if((flags & MATCH_DISABLED_COMPONENTS)==0) throw new AssertionError("needs disabled aliases");
        List<ResolveInfo> result=new ArrayList<>();
        entries.forEach((name,category)->{
            if(category.equals(query.category))result.add(new ResolveInfo(query.pkg,name));
        });
        return result;
    }
    public ResolveInfo.ActivityInfo getActivityInfo(ComponentName component, int flags) throws NameNotFoundException {
        if (!entries.containsKey(component.name)) throw new NameNotFoundException();
        return new ResolveInfo("ru.natro.statuswidget",component.name).activityInfo;
    }
    public static final int MATCH_DISABLED_COMPONENTS=512, DONT_KILL_APP=1,
        COMPONENT_ENABLED_STATE_DEFAULT=0, COMPONENT_ENABLED_STATE_ENABLED=1,
        COMPONENT_ENABLED_STATE_DISABLED=2, COMPONENT_ENABLED_STATE_DISABLED_USER=3;
    public final Map<String,ApplicationInfo> apps = new HashMap<>();
    public final Map<String,Integer> states = new HashMap<>();
    public int launcherState = 0;
    public int componentWrites, failComponentWrite;
    public final Map<String,Integer> components = new HashMap<>();
    public ApplicationInfo getApplicationInfo(String pkg,int flags) throws Exception {
        ApplicationInfo app = apps.get(pkg);if(app==null)throw new Exception("not installed");return app;
    }
    public int getApplicationEnabledSetting(String pkg) { return states.getOrDefault(pkg,0); }
    public int getComponentEnabledSetting(ComponentName name) {return components.getOrDefault(name.name,0);}
    public void setComponentEnabledSetting(ComponentName name,int state,int flags) {
        if(++componentWrites==failComponentWrite)throw new IllegalStateException("simulated component write failure");
        components.put(name.name,state);
        if(name.name.endsWith("LauncherTrampolineActivity"))launcherState=state;
    }
    public void add(String pkg,int state,int flags) {
        ApplicationInfo app=new ApplicationInfo();app.packageName=pkg;app.flags=flags;apps.put(pkg,app);state(pkg,state);
    }
    public void state(String pkg,int state) { states.put(pkg,state);apps.get(pkg).enabled=state==0||state==1; }
}
