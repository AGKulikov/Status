package android.content.pm;
public class ResolveInfo {
    public static class ActivityInfo { public String packageName, name; }
    public ActivityInfo activityInfo = new ActivityInfo();
    public ResolveInfo(String pkg, String name) {
        activityInfo.packageName=pkg; activityInfo.name=name;
    }
}
