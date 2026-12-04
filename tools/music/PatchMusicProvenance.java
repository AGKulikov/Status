/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Music6: observe the committed native result after StateFlow.k returns normally. */
public final class PatchMusicProvenance {
 static final Set<String> APPLIED=Collections.singleton("onQueueApplied");
 static final Set<String> ALL=new HashSet<>(Arrays.asList("onAvailability","onQueueApplied"));
 public static void main(String[] args)throws Exception {
  if(args.length!=2)throw new IllegalArgumentException("input output");
  StringBuilder hash=new StringBuilder();
  for(byte b:MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Paths.get(args[0]))))hash.append(String.format("%02x",b&255));
  if(!PatchMusicDecision.HASHES.get("availability").equals(hash.toString()))throw new IllegalStateException("Unreviewed native DEX");
  DexFile before=DexFileFactory.loadDexFile(Paths.get(args[0]).toFile(),Opcodes.forApi(28));
  verifyModeFields(before);
  DexFile after=PatchMusicDecision.patch(patchApplied(before),"availability");
  DexPool.writeTo(args[1],after);
  PatchMusicDecision.verifyRestoration(before,DexFileFactory.loadDexFile(Paths.get(args[1]).toFile(),Opcodes.forApi(28)),ALL,2);
  System.out.println("Music6 availability + committed queue: 2 hooks, full canonical DEX restoration PASS");
 }
 static void verifyModeFields(DexFile dex) {
  int checked=0;
  for(ClassDef cls:dex.getClasses())if(cls.getType().equals("Lqox;") || cls.getType().equals("Lpox;")) {
   int fields=0;
   for(Field field:cls.getFields())if(field.getName().equals("c")) {
    String wanted=cls.getType().equals("Lqox;")?"Z":"Lgox;";
    if(!field.getType().equals(wanted) || (field.getAccessFlags()&0x19)!=0x11)
     throw new IllegalStateException("Native mode field schema mismatch");
    fields++;
   }
   if(fields!=1)throw new IllegalStateException("Missing native mode field");checked++;
  }
  if(checked!=2)throw new IllegalStateException("Missing native mode classes");
 }
 static DexFile patchApplied(DexFile dex)throws Exception {
  List<ClassDef> classes=new ArrayList<>();int hooks=0;
  for(ClassDef cls:dex.getClasses()) {
   List<Method> methods=new ArrayList<>();
   for(Method method:cls.getMethods()) {
    MethodImplementation body=method.getImplementation();
    if(cls.getType().equals("Lcr7;") && method.getName().equals("m")
       && method.getParameterTypes().toString().equals("[Lrox;, La67;]")
       && method.getReturnType().equals("Ljava/lang/Object;") && (method.getAccessFlags()&8)==0 && body!=null) {
     List<Instruction> instructions=new ArrayList<>();body.getInstructions().forEach(instructions::add);
     int at=-1,reg=-1;
     for(int i=0;i<instructions.size();i++) {
      Instruction ins=instructions.get(i);
      if(!(ins instanceof ReferenceInstruction))continue;
      Reference ref=((ReferenceInstruction)ins).getReference();
      if(ref instanceof MethodReference && ((MethodReference)ref).getDefiningClass().equals(PatchMusicDecision.BRIDGE))
       throw new IllegalStateException("Already patched");
      if(!ref.toString().equals("Lypt;->k(Ljava/lang/Object;)V"))continue;
      if(at!=-1)throw new IllegalStateException("Ambiguous queue commit");
      if(ins.getOpcode()!=Opcode.INVOKE_VIRTUAL || i==0 || i+1>=instructions.size())throw new IllegalStateException("Queue commit schema mismatch");
      Instruction previous=instructions.get(i-1),next=instructions.get(i+1);
      if(previous.getOpcode()!=Opcode.IGET_OBJECT || !((ReferenceInstruction)previous).getReference().toString().equals("Loq8;->r:Lypt;")
         || ((OneRegisterInstruction)previous).getRegisterA()!=((FiveRegisterInstruction)ins).getRegisterC()
         || next.getOpcode()!=Opcode.INSTANCE_OF || !((ReferenceInstruction)next).getReference().toString().equals("Lpox;"))
       throw new IllegalStateException("Queue commit boundary mismatch");
      // v8 is the same completed Lrox on normal and coroutine-resume paths.
      // Native commit has already returned; rejected/null/suspended paths skip this.
      reg=((TwoRegisterInstruction)next).getRegisterB();at=i+1;
     }
     if(at<0 || reg>=body.getRegisterCount())throw new IllegalStateException("Missing queue commit");
     MutableMethodImplementation changed=new MutableMethodImplementation(body);
     changed.addInstruction(at,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,reg,1,
       new ImmutableMethodReference(PatchMusicDecision.BRIDGE,"onQueueApplied",Collections.singletonList("Ljava/lang/Object;"),"V")));
     changed.addInstruction(at+1,new BuilderInstruction10x(Opcode.NOP));
     int address=0;for(int i=0;i<at;i++)address+=instructions.get(i).getCodeUnits();
     methods.add(PatchMusicDecision.copy(method,PatchMusicDecision.shiftDebug(body,changed,address,4)));hooks++;
    }else methods.add(method);
   }
   classes.add(PatchMusicDecision.copy(cls,methods));
  }
  if(hooks!=1)throw new IllegalStateException("Native queue schema mismatch: "+hooks);
  DexFile result=new ImmutableDexFile(dex.getOpcodes(),classes);
  PatchMusicDecision.verifyRestoration(dex,result,APPLIED,1);return result;
 }
}
