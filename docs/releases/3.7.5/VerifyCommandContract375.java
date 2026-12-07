import com.android.tools.smali.dexlib2.iface.*;
import java.io.File;
import java.util.*;

/** Direct APK constants and instruction arguments, using reviewed dexlib reader. */
public final class VerifyCommandContract375 {
    public static void main(String[] args) throws Exception {
        Map<String,ClassDef> app = VerifyMapProtectedPair.load(new File(args[0]), false);
        Map<String,ClassDef> nav = VerifyMapProtectedPair.load(new File(args[1]), true);
        long cap = 32768L;
        VerifyMapProtectedPair.require(VerifyMapProtectedPair.field(app,
            VerifyMapProtectedPair.CONTRACT,"CAP_MANEUVER_COMMANDS","J")==cap,"Natro commands capability");
        VerifyMapProtectedPair.require(VerifyMapProtectedPair.field(nav,
            VerifyMapProtectedPair.CLIENT,"CAP_MANEUVER_COMMANDS","J")==cap,"Navigator commands capability");
        VerifyMapProtectedPair.Scan hello = VerifyMapProtectedPair.scan(
            VerifyMapProtectedPair.method(nav,VerifyMapProtectedPair.CLIENT,"sendHello"));
        long advertised=-1;
        for(VerifyMapProtectedPair.Call call:hello.calls) {
            if(VerifyMapProtectedPair.target(call.method,VerifyMapProtectedPair.BUNDLE,"putLong")
                && call.values.size()>2 && "capabilities".equals(call.values.get(1))
                && call.values.get(2) instanceof Long) advertised=(Long)call.values.get(2);
        }
        VerifyMapProtectedPair.require((advertised&cap)!=0 && advertised>=0,"advertised commands capability");
        List<String> producers=new ArrayList<>();
        ClassDef commands=VerifyMapProtectedPair.cls(nav,"Lru/natro/navigation/StockManeuverCommands;");
        for(Method m:commands.getMethods()) if(m.getImplementation()!=null) {
            for(VerifyMapProtectedPair.Call call:VerifyMapProtectedPair.scan(m).calls) {
                if(VerifyMapProtectedPair.target(call.method,"Lorg/json/JSONObject;","put")
                    && call.values.size()>2 && "schema".equals(call.values.get(1))
                    && Long.valueOf(1).equals(call.values.get(2))) producers.add(m.getName());
            }
        }
        VerifyMapProtectedPair.require(producers.contains("mapCard") && producers.size()>=2,"map and fixed schema1 producers");
        System.out.println("{\"natroCommandCapability\":32768,\"navigatorCommandCapability\":32768,\"advertisedCapabilities\":"+advertised+
            ",\"mapAndFixedSchema1InstructionArguments\":true,\"schemaProducerCount\":"+producers.size()+"}");
    }
}
