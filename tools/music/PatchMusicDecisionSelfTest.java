import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import java.util.*;
import java.nio.file.*;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
public final class PatchMusicDecisionSelfTest {
 static DexFile fixture(boolean availability,boolean anchor) {
  String owner=availability?"Lqlx;":"Liqr;";
  List<Instruction> ins=new ArrayList<>();
  if(availability) {
   ins.add(new ImmutableInstruction21c(Opcode.CHECK_CAST,30,new ImmutableTypeReference(anchor?"Las8;":"Lchanged;")));
   ins.add(new ImmutableInstruction3rc(Opcode.INVOKE_VIRTUAL_RANGE,30,1,new ImmutableMethodReference("Ljava/lang/Enum;","ordinal",Collections.emptyList(),"I")));
   ins.add(new ImmutableInstruction11x(Opcode.MOVE_RESULT,0));ins.add(new ImmutableInstruction11x(Opcode.RETURN,0));
  }else {
   ins.add(new ImmutableInstruction11n(Opcode.CONST_4,0,0));
   ins.add(new ImmutableInstruction31t(Opcode.PACKED_SWITCH,0,11));
   ins.add(new ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL,2,0,1,0,0,0,new ImmutableMethodReference("Lfox;","d",Collections.singletonList("Lwds;"),"Z")));
   ins.add(new ImmutableInstruction11x(Opcode.MOVE_RESULT,4));
   ins.add(new ImmutableInstruction21c(Opcode.CONST_STRING,6,new ImmutableStringReference(anchor?"WaveProlongationOperation":"Changed")));
   ins.add(new ImmutableInstruction11x(Opcode.RETURN_OBJECT,2));
   ins.add(new ImmutableInstruction10x(Opcode.NOP));
   ins.add(new ImmutablePackedSwitchPayload(Collections.singletonList(new ImmutableSwitchElement(0,9))));
  }
  int units=0;for(Instruction i:ins)units+=i.getCodeUnits();
  List<com.android.tools.smali.dexlib2.iface.debug.DebugItem> debug=new ArrayList<>();
  // Model decoded native debug entries through the last payload/instruction start.
  int lastStart=units-ins.get(ins.size()-1).getCodeUnits();
  for(int address=0;address<=lastStart;address++)debug.add(new com.android.tools.smali.dexlib2.immutable.debug.ImmutableLineNumber(address,address+1));
  Method m=new ImmutableMethod(owner,availability?"g":"invokeSuspend",availability?Collections.emptyList():Collections.singletonList(new ImmutableMethodParameter("Ljava/lang/Object;",null,null)),availability?"Z":"Ljava/lang/Object;",1,null,null,new ImmutableMethodImplementation(32,ins,null,debug));
  return new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef(owner,1,"Ljava/lang/Object;",null,null,null,null,Collections.singletonList(m))));
 }
 static DexFile bridge(String defect) {
  List<Method> methods=new ArrayList<>();
  for(Map.Entry<String,List<String>> e:VerifyMusicBridge.REQUIRED.entrySet()) {
   boolean target=e.getKey().equals("onAvailability");if(target && defect.equals("missing"))continue;
   List<ImmutableMethodParameter> params=new ArrayList<>();for(String type:e.getValue())params.add(new ImmutableMethodParameter(target && defect.equals("signature")?"Ljava/lang/String;":type,null,null));
   methods.add(new ImmutableMethod(PatchMusicDecision.BRIDGE,e.getKey(),params,target && defect.equals("return")?"I":"V",target && defect.equals("instance")?1:9,null,null,new ImmutableMethodImplementation(8,Collections.singletonList(new ImmutableInstruction10x(Opcode.RETURN_VOID)),null,null)));
  }
  return new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef(PatchMusicDecision.BRIDGE,1,"Ljava/lang/Object;",null,null,null,null,methods)));
 }
 public static void main(String[] args)throws Exception {
  VerifyMusicBridge.verify(bridge("valid"));
  for(String defect:new String[]{"missing","signature","return","instance"}) {
   try{VerifyMusicBridge.verify(bridge(defect));throw new AssertionError("Bad ABI accepted: "+defect);}catch(IllegalStateException expected){}
  }
  for(boolean available:new boolean[]{true,false}) {
   String kind=available?"availability":"creation";DexFile before=fixture(available,true),after=PatchMusicDecision.patch(before,kind);
   int count=0;
   for(ClassDef c:after.getClasses())for(Method m:c.getMethods())for(Instruction i:m.getImplementation().getInstructions())
    if(i instanceof ReferenceInstruction && ((ReferenceInstruction)i).getReference() instanceof MethodReference && ((MethodReference)((ReferenceInstruction)i).getReference()).getDefiningClass().equals(PatchMusicDecision.BRIDGE)) {
     RegisterRangeInstruction call=(RegisterRangeInstruction)i;
     if(call.getRegisterCount()!=1 || call.getStartRegister()!=(available?30:2))throw new AssertionError("Wrong live register");count++;
    }
   if(count!=1)throw new AssertionError("Missing observation");
   PatchMusicDecision.verifyRestoration(before,after);
   Path serialized=Files.createTempFile("music5-fixture-",".dex");
   try{DexPool.writeTo(serialized.toString(),after);PatchMusicDecision.verifyRestoration(before,DexFileFactory.loadDexFile(serialized.toFile(),Opcodes.forApi(28)));}finally{Files.delete(serialized);}
   try{PatchMusicDecision.patch(after,kind);throw new AssertionError("Double patch accepted");}catch(IllegalStateException expected){}
   try{PatchMusicDecision.patch(fixture(available,false),kind);throw new AssertionError("Unknown schema accepted");}catch(IllegalStateException expected){}
   try{PatchMusicDecision.patch(before,available?"creation":"availability");throw new AssertionError("Wrong class accepted");}catch(IllegalStateException expected){}
  }
  System.out.println("Music5 decision hook fixtures PASS (2 mappings/debug restoration, 6 schema rejection + 4 ABI rejection cases)");
 }
}
