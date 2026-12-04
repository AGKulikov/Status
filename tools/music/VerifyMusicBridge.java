/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import java.io.File;
import java.util.*;

/** Resolve the actual bridge DEX ABI before native invokes can be installed. */
public final class VerifyMusicBridge {
 static final Map<String,List<String>> REQUIRED=new LinkedHashMap<>();
 static {
  REQUIRED.put("onTelemetry",Arrays.asList("Ljava/lang/String;","Ljava/util/Map;"));
  REQUIRED.put("onGroupedTelemetry",Collections.singletonList("Ljava/lang/Object;"));
  REQUIRED.put("onNativeLog",Arrays.asList("Ljava/lang/String;","Ljava/lang/String;","Ljava/lang/Throwable;"));
  REQUIRED.put("onAvailability",Collections.singletonList("Ljava/lang/Object;"));
  REQUIRED.put("onCreationResult",Collections.singletonList("Ljava/lang/Object;"));
  REQUIRED.put("onQueueApplied",Collections.singletonList("Ljava/lang/Object;"));
 }
 public static void main(String[] args)throws Exception {
  verify(DexFileFactory.loadDexFile(new File(args[0]),Opcodes.forApi(28)));
  System.out.println("Music6 bridge ABI: 6 public static concrete void hooks PASS");
 }
 static void verify(DexFile dex) {
  Set<String> found=new HashSet<>();int owners=0;
  for(ClassDef cls:dex.getClasses())if(cls.getType().equals(PatchMusicDecision.BRIDGE)) {
   owners++;if((cls.getAccessFlags()&1)==0)throw new IllegalStateException("Non-public Music bridge");
   for(Method method:cls.getMethods())if(REQUIRED.containsKey(method.getName())
       && method.getParameterTypes().equals(REQUIRED.get(method.getName()))
       && method.getReturnType().equals("V") && (method.getAccessFlags()&9)==9
       && (method.getAccessFlags()&(0x100|0x400))==0 && method.getImplementation()!=null)found.add(method.getName());
  }
  if(owners!=1 || !found.equals(REQUIRED.keySet()))throw new IllegalStateException("Music6 bridge ABI incomplete: "+found);
 }
}
