/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import java.io.File;
import java.util.*;

/** Supplemental static check of the maneuver IPC and the 14 observed setters. */
public final class VerifyManeuverPair405 {
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected Natro and Navigator APK paths");
        var natro = VerifyMapProtectedPair.load(new File(args[0]), false);
        var navigator = VerifyMapProtectedPair.load(new File(args[1]), true);
        String client = VerifyMapProtectedPair.CLIENT;
        String cap = "CAP_MANEUVER_COMMANDS";
        check(VerifyMapProtectedPair.field(natro, VerifyMapProtectedPair.CONTRACT, cap, "J") == 0x8000L, "Natro field");
        check(VerifyMapProtectedPair.field(navigator, client, cap, "J") == 0x8000L, "Navigator field");
        var hello = VerifyMapProtectedPair.scan(VerifyMapProtectedPair.method(navigator, client, "sendHello"));
        List<Long> masks = new ArrayList<>();
        for (var call : hello.calls) {
            if (VerifyMapProtectedPair.target(call.method, VerifyMapProtectedPair.BUNDLE, "putLong")
                    && "capabilities".equals(call.values.get(1))) masks.add((Long)call.values.get(2));
        }
        check(masks.size() == 1 && (masks.get(0) & 0x8000L) != 0, "Missing capability in sendHello");
        String hook = "Lru/natro/navigation/StockManeuverCommands;";
        String json = "Lorg/json/JSONObject;";
        int writers = 0, readers = 0;
        for (var method : VerifyMapProtectedPair.cls(navigator, hook).getMethods()) {
            if (method.getImplementation() == null) continue;
            for (var call : VerifyMapProtectedPair.scan(method).calls) {
                if (VerifyMapProtectedPair.target(call.method, json, "put") && "schema".equals(call.values.get(1))
                        && Long.valueOf(1L).equals(call.values.get(2))) writers++;
            }
        }
        for (var method : VerifyMapProtectedPair.cls(natro, VerifyMapProtectedPair.APP+"navigation/StockManeuverCardState;").getMethods()) {
            if (method.getImplementation() != null && VerifyMapProtectedPair.argument(
                    VerifyMapProtectedPair.scan(method), json, "getInt", 1, "schema")) readers++;
        }
        check(writers > 0 && readers > 0, "Maneuver schema writer or reader missing");
        String owner="Lru/yandex/yandexnavi/ui/guidance/maneuver/ContextManeuverView;";
        var files = DexFileFactory.loadDexContainer(new File(args[1]), Opcodes.forApi(28));
        Map<String,ClassDef> view = new HashMap<>();
        for (String name : files.getDexEntryNames()) {
            for (ClassDef c : files.getEntry(name).getDexFile().getClasses()) {
                if (owner.equals(c.getType())) check(view.put(owner, c) == null, "Duplicate view class");
            }
        }
        var methods = new LinkedHashMap<String,String>();
        methods.put("setManeuver","onManeuver");
        methods.put("setLaneItems","onLanes");
        methods.put("setDirectionSignItems","onSigns");
        methods.put("setNextUpcomingDirectionSignItems","onFollowingSigns");
        for (String m : List.of("setContentVisible","setMode","setScale","setScreenSaverModeEnabled",
                "setCanBeVisible","setStyle","setMaxLines","setNextStreetCanBeLarge",
                "setDirectionSignRedisigned","setPresenter")) methods.put(m,"onChanged");
        for (var pair : methods.entrySet()) {
            Method wrapper = VerifyMapProtectedPair.method(view, owner, pair.getKey());
            String original = "natro$original$" + pair.getKey();
            VerifyMapProtectedPair.method(view, owner, original);
            VerifyMapProtectedPair.method(navigator, hook, pair.getValue());
            var calls = VerifyMapProtectedPair.scan(wrapper).calls;
            check(calls.size()==2 && VerifyMapProtectedPair.target(calls.get(0).method, owner, original)
                    && VerifyMapProtectedPair.target(calls.get(1).method, hook, pair.getValue()), pair.getKey());
        }
        System.out.printf("PASS capabilities=0x%x, command bit=0x8000, schema=1 writers=%d readers=%d, wrappers=%d%n",
                masks.get(0), writers, readers, methods.size());
    }
}
