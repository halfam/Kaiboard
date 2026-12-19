# Keep Android entry points referenced by AndroidManifest.xml
-keep public class es.halfam.kaiboard.android.MainActivity {
    public <init>();
}

-keep public class es.halfam.kaiboard.android.ime.RandomKeyInputMethodService {
    public <init>();
}

# Keep core model enums and their generated lookup/entry methods
-keep enum com.randomkey.core.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static ** getEntries();
}
-keepclassmembers enum com.randomkey.core.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static ** getEntries();
}
