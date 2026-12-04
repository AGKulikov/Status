/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.debug.*;
import com.android.tools.smali.dexlib2.immutable.debug.*;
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

/** Two passive observations on exact Music4 DEX. Native registers/branches are unchanged. */
public final class PatchMusicDecision {
 static final String BRIDGE="Lru/natro/music/NativeWaveDiagnostics;";
 static final Map<String,String> HASHES=new HashMap<>();
 static {
  HASHES.put("availability","e1c4d4c86430fa195462c6d530b2c5d5881350f5ee062a08675244f8b51f2275");
  HASHES.put("creation","668e55555f321aa2c1a6ffaa777358f4e8777da1a0006958d3e3f8b2f6ff957c");
 }
 public static void main(String[] args)throws Exception {
  if(args.length!=3 || !HASHES.containsKey(args[2]))throw new IllegalArgumentException("input output availability|creation");
  byte[] data=Files.readAllBytes(Paths.get(args[0]));
  StringBuilder digest=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(data))digest.append(String.format("%02x",b&255));
  if(!HASHES.get(args[2]).equals(digest.toString()))throw new IllegalStateException("Unreviewed native DEX");
  DexFile original=DexFileFactory.loadDexFile(Paths.get(args[0]).toFile(),Opcodes.forApi(28));
  DexFile patched=patch(original,args[2]);
  DexPool.writeTo(args[1],patched);
  verifyRestoration(original,DexFileFactory.loadDexFile(Paths.get(args[1]).toFile(),Opcodes.forApi(28)));
  System.out.println("Music5 "+args[2]+": one hook, full canonical DEX restoration PASS");
 }
 static DexFile patch(DexFile dex,String kind)throws Exception {
  boolean availability=kind.equals("availability");
  if(!availability && !kind.equals("creation"))throw new IllegalArgumentException("Unknown hook");
  List<ClassDef> classes=new ArrayList<>();int hooks=0;
  for(ClassDef cls:dex.getClasses()) {
   List<Method> methods=new ArrayList<>();
   for(Method method:cls.getMethods()) {
    MethodImplementation body=method.getImplementation();
    boolean target=cls.getType().equals(availability?"Lqlx;":"Liqr;")
        && method.getName().equals(availability?"g":"invokeSuspend")
        && method.getParameterTypes().toString().equals(availability?"[]":"[Ljava/lang/Object;]")
        && method.getReturnType().equals(availability?"Z":"Ljava/lang/Object;")
        && (method.getAccessFlags()&8)==0;
    if(target && body!=null) {
     List<Instruction> instructions=new ArrayList<>();body.getInstructions().forEach(instructions::add);
     int insertion=-1,reg=-1;
     for(int i=0;i<instructions.size();i++) {
      Instruction ins=instructions.get(i);
      if(ins instanceof ReferenceInstruction) {
       Reference ref=((ReferenceInstruction)ins).getReference();
       if(ref instanceof MethodReference && ((MethodReference)ref).getDefiningClass().equals(BRIDGE))
        throw new IllegalStateException("Already patched");
       boolean match=availability ? ins.getOpcode()==Opcode.CHECK_CAST && ref.toString().equals("Las8;")
         : ins.getOpcode()==Opcode.CONST_STRING && ref instanceof StringReference
             && ((StringReference)ref).getString().equals("WaveProlongationOperation");
       if(match) {
        if(insertion!=-1)throw new IllegalStateException("Ambiguous hook anchor");
        if(availability) {
         reg=((OneRegisterInstruction)ins).getRegisterA();insertion=i+1;
         if(i+1>=instructions.size() || !(instructions.get(i+1) instanceof ReferenceInstruction)
            || !((ReferenceInstruction)instructions.get(i+1)).getReference().toString().equals("Ljava/lang/Enum;->ordinal()I"))
          throw new IllegalStateException("Availability schema mismatch");
        } else {
         // Verified live v2 holds the completed Lrox result here. The native d() test
         // still chooses whether a failure can fall back; we never change its result.
         if(i<2 || instructions.get(i-1).getOpcode()!=Opcode.MOVE_RESULT
             || !(instructions.get(i-2) instanceof ReferenceInstruction)
             || !((ReferenceInstruction)instructions.get(i-2)).getReference().toString().equals("Lfox;->d(Lwds;)Z"))
          throw new IllegalStateException("Creation schema mismatch");
         insertion=i;reg=2;
        }
       }
      }
     }
     if(insertion<0 || reg>=body.getRegisterCount())throw new IllegalStateException("Missing native anchor");
     MutableMethodImplementation changed=new MutableMethodImplementation(body);
     changed.addInstruction(insertion,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,reg,1,
       new ImmutableMethodReference(BRIDGE,availability?"onAvailability":"onCreationResult",Collections.singletonList("Ljava/lang/Object;"),"V")));
     // Four code units preserve the alignment of every native switch/array payload.
     changed.addInstruction(insertion+1,new BuilderInstruction10x(Opcode.NOP));
     int address=0;for(int i=0;i<insertion;i++)address+=instructions.get(i).getCodeUnits();
     methods.add(copy(method,shiftDebug(body,changed,address,4)));hooks++;
    }else methods.add(method);
   }
   classes.add(copy(cls,methods));
  }
  if(hooks!=1)throw new IllegalStateException("Native schema mismatch: "+hooks);
  DexFile patched=new ImmutableDexFile(dex.getOpcodes(),classes);verifyRestoration(dex,patched);return patched;
 }
 // MutableMethodImplementation snaps unusual line entries inside an instruction to its
 // boundary. The pinned DEX contains such entries; preserve them with an exact offset map.
 static MethodImplementation shiftDebug(MethodImplementation source,MethodImplementation changed,int at,int delta) {
  List<DebugItem> debug=new ArrayList<>();
  for(DebugItem d:source.getDebugItems()) {
   int p=d.getCodeAddress();if(p>=at)p+=delta;
   if(d instanceof LineNumber)debug.add(new ImmutableLineNumber(p,((LineNumber)d).getLineNumber()));
   else if(d instanceof StartLocal){StartLocal x=(StartLocal)d;debug.add(new ImmutableStartLocal(p,x.getRegister(),x.getName(),x.getType(),x.getSignature()));}
   else if(d instanceof EndLocal){EndLocal x=(EndLocal)d;debug.add(new ImmutableEndLocal(p,x.getRegister(),x.getName(),x.getType(),x.getSignature()));}
   else if(d instanceof RestartLocal){RestartLocal x=(RestartLocal)d;debug.add(new ImmutableRestartLocal(p,x.getRegister(),x.getName(),x.getType(),x.getSignature()));}
   else if(d instanceof PrologueEnd)debug.add(new ImmutablePrologueEnd(p));
   else if(d instanceof EpilogueBegin)debug.add(new ImmutableEpilogueBegin(p));
   else if(d instanceof SetSourceFile)debug.add(new ImmutableSetSourceFile(p,((SetSourceFile)d).getSourceFile()));
   else throw new IllegalStateException("Unreviewed debug item");
  }
  return new ImmutableMethodImplementation(changed.getRegisterCount(),changed.getInstructions(),changed.getTryBlocks(),debug);
 }
 static Method copy(Method m,MethodImplementation body){return new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),body);}
 static ClassDef copy(ClassDef c,List<Method> methods){return new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods);}
 static void verifyRestoration(DexFile before,DexFile after)throws Exception {
  verifyRestoration(before,after,new HashSet<>(Arrays.asList("onAvailability","onCreationResult")),1);
 }
 static void verifyRestoration(DexFile before,DexFile after,Set<String> names,int expectedCount)throws Exception {
  List<ClassDef> classes=new ArrayList<>();int removed=0;
  for(ClassDef cls:after.getClasses()) {
   List<Method> methods=new ArrayList<>();
   for(Method method:cls.getMethods()) {
    MethodImplementation body=method.getImplementation();
    if(body!=null) {
     MutableMethodImplementation restored=null;int hookAddress=-1;
     List<Instruction> current=new ArrayList<>();body.getInstructions().forEach(current::add);
     for(int i=current.size()-1;i>=0;i--) {
      Instruction ins=current.get(i);
      if(ins instanceof ReferenceInstruction && ((ReferenceInstruction)ins).getReference() instanceof MethodReference) {
       MethodReference ref=(MethodReference)((ReferenceInstruction)ins).getReference();
       if(ref.getDefiningClass().equals(BRIDGE) && names.contains(ref.getName())){if(restored!=null)throw new IllegalStateException("Multiple observations in one native method");restored=new MutableMethodImplementation(body);hookAddress=0;for(int j=0;j<i;j++)hookAddress+=current.get(j).getCodeUnits();if(i+1>=current.size() || current.get(i+1).getOpcode()!=Opcode.NOP)throw new IllegalStateException("Missing diagnostic alignment NOP");restored.removeInstruction(i+1);restored.removeInstruction(i);removed++;}
      }
     }
     methods.add(restored==null?method:copy(method,shiftDebug(body,restored,hookAddress+4,-4)));
    }else methods.add(method);
   }
   classes.add(copy(cls,methods));
  }
  if(removed!=expectedCount)throw new IllegalStateException("Wrong restoration hook count");
  Path a=Files.createTempFile("music5-original-",".dex"),b=Files.createTempFile("music5-restored-",".dex");
  try {
   DexPool.writeTo(a.toString(),before);DexPool.writeTo(b.toString(),new ImmutableDexFile(before.getOpcodes(),classes));
   if(!Arrays.equals(Files.readAllBytes(a),Files.readAllBytes(b)))throw new IllegalStateException("Native body/metadata changed");
  }finally{Files.delete(a);Files.delete(b);}
 }
}
