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

/** Reviewed Music7 policy seam: only the already computed offline creation delay. */
public final class PatchMusicColdStart {
 static final String OWNER="Lru/natro/music/ColdStartWaveGrace;";
 static final String HASH="ed7bd918dd1a25e3e4b86c4f0a1670c8e3e63f548642852ed065d6e26309fa9d";
 public static void main(String[] args)throws Exception {
  if(args.length!=3)throw new IllegalArgumentException("input output bridge");
  StringBuilder hash=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Paths.get(args[0]))))hash.append(String.format("%02x",b&255));
  if(!HASH.equals(hash.toString()))throw new IllegalStateException("Unreviewed native DEX");
  verifyBridge(DexFileFactory.loadDexFile(Paths.get(args[2]).toFile(),Opcodes.forApi(28)));
  DexFile before=DexFileFactory.loadDexFile(Paths.get(args[0]).toFile(),Opcodes.forApi(28));
  DexPool.writeTo(args[1],patch(before));
  verifyRestoration(before,DexFileFactory.loadDexFile(Paths.get(args[1]).toFile(),Opcodes.forApi(28)));
  System.out.println("Music7 cold-start delay: exact native seam + full canonical restoration PASS");
 }
 static void verifyBridge(DexFile dex) {
  int count=0;for(ClassDef c:dex.getClasses())if(c.getType().equals(OWNER)&&(c.getAccessFlags()&1)!=0)
   for(Method m:c.getMethods())if(m.getName().equals("delay")&&m.getParameterTypes().toString().equals("[J]")&&m.getReturnType().equals("J")&&(m.getAccessFlags()&9)==9&&m.getImplementation()!=null)count++;
  if(count!=1)throw new IllegalStateException("Missing cold-start bridge ABI");
 }
 static DexFile patch(DexFile dex)throws Exception {
  List<ClassDef> classes=new ArrayList<>();int hits=0;
  for(ClassDef c:dex.getClasses()){
   List<Method> methods=new ArrayList<>();
   for(Method m:c.getMethods()) {
    MethodImplementation body=m.getImplementation();
    if(c.getType().equals("Lprs;")&&m.getName().equals("j")&&m.getParameterTypes().toString().equals("[Ljava/lang/Object;]")&&m.getReturnType().equals("Ljava/lang/Object;")&&body!=null) {
     List<Instruction> ins=new ArrayList<>();body.getInstructions().forEach(ins::add);int at=-1,reg=-1;
     for(int i=0;i<ins.size();i++)if(ins.get(i) instanceof ReferenceInstruction){
      Reference ref=((ReferenceInstruction)ins.get(i)).getReference();
      if(ref instanceof MethodReference && ((MethodReference)ref).getDefiningClass().equals(OWNER))throw new IllegalStateException("Already patched");
      if(ins.get(i).getOpcode()==Opcode.IGET_WIDE&&ref.toString().equals("Lilx;->f:J")){
       if(at!=-1||i+2>=ins.size()||ins.get(i+1).getOpcode()!=Opcode.IPUT||!(ins.get(i+2) instanceof ReferenceInstruction)
        ||!((ReferenceInstruction)ins.get(i+2)).getReference().toString().equals("Ljlq;->w(JLkotlin/coroutines/Continuation;)Ljava/lang/Object;"))throw new IllegalStateException("Delay schema mismatch");
       reg=((OneRegisterInstruction)ins.get(i)).getRegisterA();at=i+1;
       if(!(ins.get(i+2) instanceof FiveRegisterInstruction)||((FiveRegisterInstruction)ins.get(i+2)).getRegisterC()!=reg||((FiveRegisterInstruction)ins.get(i+2)).getRegisterD()!=reg+1)throw new IllegalStateException("Delay register mismatch");
      }
     }
     if(at<0||reg+1>=body.getRegisterCount())throw new IllegalStateException("Missing delay anchor");
     MutableMethodImplementation changed=new MutableMethodImplementation(body);
     changed.addInstruction(at,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,reg,2,new ImmutableMethodReference(OWNER,"delay",Collections.singletonList("J"),"J")));
     changed.addInstruction(at+1,new BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE,reg));
     int address=0;for(int j=0;j<at;j++)address+=ins.get(j).getCodeUnits();
     methods.add(PatchMusicDecision.copy(m,PatchMusicDecision.shiftDebug(body,changed,address,4)));hits++;
    } else methods.add(m);
   }
   classes.add(PatchMusicDecision.copy(c,methods));
  }
  if(hits!=1)throw new IllegalStateException("Wrong policy hook count");
  return new ImmutableDexFile(dex.getOpcodes(),classes);
 }
 static void verifyRestoration(DexFile before,DexFile after)throws Exception {
  List<ClassDef> classes=new ArrayList<>();int hits=0;
  for(ClassDef c:after.getClasses()){
   List<Method> methods=new ArrayList<>();for(Method m:c.getMethods()){
    MethodImplementation body=m.getImplementation();MutableMethodImplementation restored=null;int address=0,hook=-1;
    if(body!=null){List<Instruction> ins=new ArrayList<>();body.getInstructions().forEach(ins::add);
     for(int i=0;i<ins.size();i++) {Instruction x=ins.get(i);
      if(x instanceof ReferenceInstruction&&((ReferenceInstruction)x).getReference() instanceof MethodReference&&((MethodReference)((ReferenceInstruction)x).getReference()).getDefiningClass().equals(OWNER)){
       if(restored!=null||x.getOpcode()!=Opcode.INVOKE_STATIC_RANGE||i+1>=ins.size()||ins.get(i+1).getOpcode()!=Opcode.MOVE_RESULT_WIDE||((OneRegisterInstruction)ins.get(i+1)).getRegisterA()!=((RegisterRangeInstruction)x).getStartRegister())throw new IllegalStateException("Policy restoration mismatch");
       restored=new MutableMethodImplementation(body);restored.removeInstruction(i+1);restored.removeInstruction(i);hook=address;hits++;
      }address+=x.getCodeUnits();
     }
    }
    methods.add(restored==null?m:PatchMusicDecision.copy(m,PatchMusicDecision.shiftDebug(body,restored,hook+4,-4)));
   }classes.add(PatchMusicDecision.copy(c,methods));
  }
  if(hits!=1)throw new IllegalStateException("Wrong policy restoration count");
  Path a=Files.createTempFile("music7-before-",".dex"),b=Files.createTempFile("music7-restored-",".dex");
  try{DexPool.writeTo(a.toString(),before);DexPool.writeTo(b.toString(),new ImmutableDexFile(before.getOpcodes(),classes));if(!Arrays.equals(Files.readAllBytes(a),Files.readAllBytes(b)))throw new IllegalStateException("Native bytes changed outside policy hook");}finally{Files.delete(a);Files.delete(b);}
 }
}
