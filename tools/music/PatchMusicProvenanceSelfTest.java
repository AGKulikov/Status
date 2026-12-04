/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import com.android.tools.smali.dexlib2.immutable.debug.*;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import java.util.*;
import java.nio.file.*;

public final class PatchMusicProvenanceSelfTest {
 static DexFile fixture(String defect,int resultRegister) {
  List<Instruction> ins=new ArrayList<>();
  // A suspended/rejected path returns before the native commit; callback cannot run there.
  ins.add(new ImmutableInstruction21t(Opcode.IF_EQZ,0,3));
  ins.add(new ImmutableInstruction11x(Opcode.RETURN_OBJECT,0));
  for(int i=0;i<(defect.equals("duplicate")?2:1);i++) {
   ins.add(new ImmutableInstruction22c(Opcode.IGET_OBJECT,11,12,new ImmutableFieldReference("Loq8;",defect.equals("owner")?"changed":"r","Lypt;")));
   ins.add(new ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL,2,defect.equals("receiver")?10:11,9,0,0,0,new ImmutableMethodReference("Lypt;",defect.equals("missing")?"changed":"k",Collections.singletonList("Ljava/lang/Object;"),"V")));
   ins.add(new ImmutableInstruction22c(Opcode.INSTANCE_OF,11,resultRegister,new ImmutableTypeReference("Lpox;")));
  }
  ins.add(new ImmutableInstruction11x(Opcode.RETURN_OBJECT,9));
  List<ImmutableLineNumber> debug=Arrays.asList(new ImmutableLineNumber(0,100),new ImmutableLineNumber(6,101),new ImmutableLineNumber(9,102));
  Method m=new ImmutableMethod("Lcr7;",defect.equals("method")?"other":"m",Arrays.asList(new ImmutableMethodParameter("Lrox;",null,null),new ImmutableMethodParameter("La67;",null,null)),"Ljava/lang/Object;",1,null,null,new ImmutableMethodImplementation(32,ins,null,debug));
  return new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef("Lcr7;",1,"Ljava/lang/Object;",null,null,null,null,Collections.singletonList(m))));
 }
 static DexFile fields(String defect) {
  List<ClassDef> classes=new ArrayList<>();
  for(String name:new String[]{"Lqox;","Lpox;"}) {
   String type=name.equals("Lqox;")?"Z":"Lgox;";
   Field field=new ImmutableField(name,defect.equals("missing")?"other":"c",defect.equals("type")?"Ljava/lang/Object;":type,defect.equals("mutable")?1:defect.equals("static")?0x19:0x11,null,null,null);
   classes.add(new ImmutableClassDef(name,1,"Ljava/lang/Object;",null,null,null,Collections.singletonList(field),null));
  }
  return new ImmutableDexFile(Opcodes.forApi(28),classes);
 }
 public static void main(String[] args)throws Exception {
  PatchMusicProvenance.verifyModeFields(fields("valid"));
  for(String defect:new String[]{"missing","type","mutable","static"})
   try{PatchMusicProvenance.verifyModeFields(fields(defect));throw new AssertionError("Bad mode field accepted: "+defect);}catch(IllegalStateException expected){}
  for(int reg:new int[]{8,15}) {
   DexFile before=fixture("valid",reg),after=PatchMusicProvenance.patchApplied(before);
   int calls=0;
   for(ClassDef c:after.getClasses())for(Method m:c.getMethods()) {
    List<Instruction> list=new ArrayList<>();m.getImplementation().getInstructions().forEach(list::add);
    for(int i=0;i<list.size();i++)if(list.get(i) instanceof ReferenceInstruction
      && ((ReferenceInstruction)list.get(i)).getReference().toString().contains("->onQueueApplied")) {
     RegisterRangeInstruction call=(RegisterRangeInstruction)list.get(i);
     if(call.getStartRegister()!=reg || call.getRegisterCount()!=1)throw new AssertionError("Wrong live result");
     if(!((ReferenceInstruction)list.get(i-1)).getReference().toString().equals("Lypt;->k(Ljava/lang/Object;)V")
       || list.get(i+1).getOpcode()!=Opcode.NOP || list.get(i+2).getOpcode()!=Opcode.INSTANCE_OF)
      throw new AssertionError("Callback precedes completed native commit");
     calls++;
    }
   }
   if(calls!=1)throw new AssertionError("Wrong callback count");
   Path out=Files.createTempFile("music6-queue-fixture-",".dex");
   try{DexPool.writeTo(out.toString(),after);PatchMusicDecision.verifyRestoration(before,DexFileFactory.loadDexFile(out.toFile(),Opcodes.forApi(28)),PatchMusicProvenance.APPLIED,1);}finally{Files.delete(out);}
   try{PatchMusicProvenance.patchApplied(after);throw new AssertionError("Double patch accepted");}catch(IllegalStateException expected){}
  }
  for(String defect:new String[]{"missing","duplicate","owner","receiver","method"})
   try{PatchMusicProvenance.patchApplied(fixture(defect,8));throw new AssertionError("Bad boundary accepted: "+defect);}catch(IllegalStateException expected){}
  System.out.println("Music6 queue provenance fixtures PASS (post-commit register/debug restoration, 5 boundary + 4 field-schema rejections)");
 }
}
