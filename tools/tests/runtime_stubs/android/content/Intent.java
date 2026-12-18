package android.content;
public class Intent {
    public static final String ACTION_MAIN="main", CATEGORY_HOME="home", CATEGORY_LAUNCHER="launcher",
        CATEGORY_LEANBACK_LAUNCHER="leanback";
    public String pkg, category;
    public Intent(String action) {}
    public Intent setPackage(String pkg) { this.pkg=pkg;return this; }
    public Intent addCategory(String name) { category=name;return this; }
}
