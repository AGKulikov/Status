/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import com.android.tools.smali.dexlib2.immutable.debug.*;
import java.util.*;
public class PatchMusicColdStartSelfTest {
 static DexFile fixture(String defect) {
  List<Instruction> ins=new ArrayList<>();
  for(int n=0;n<(defect.equals("duplicate")?2:1);n++) {
   ins.add(new ImmutableInstruction22c(Opcode.IGET_WIDE,7,10,new ImmutableFieldReference("Lilx;",defect.equals("field")?"other":"f","J")));
   ins.add(new ImmutableInstruction22c(Opcode.IPUT,6,9,new ImmutableFieldReference("Lprs;","k","I")));
   ins.add(new ImmutableInstruction35c(Opcode.INVOKE_STATIC,3,defect.equals("register")?6:7,8,9,0,0,new ImmutableMethodReference("Ljlq;","w",Arrays.asList("J","Lkotlin/coroutines/Continuation;"),"Ljava/lang/Object;")));
  }
  ins.add(new ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT,10));ins.add(new ImmutableInstruction11x(Opcode.RETURN_OBJECT,10));
  Method m=new ImmutableMethod("Lprs;",defect.equals("method")?"other":"j",Collections.singletonList(new ImmutableMethodParameter("Ljava/lang/Object;",null,null)),"Ljava/lang/Object;",2,null,null,new ImmutableMethodImplementation(12,ins,null,Arrays.asList(new ImmutableLineNumber(0,10),new ImmutableLineNumber(4,11))));
  return new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef("Lprs;",1,"Ljava/lang/Object;",null,null,null,null,Collections.singletonList(m))));
 }
 public static void main(String[] args)throws Exception {
  DexFile original=fixture("");DexFile patched=PatchMusicColdStart.patch(original);PatchMusicColdStart.verifyRestoration(original,patched);
  try{PatchMusicColdStart.patch(patched);throw new AssertionError("double patch");}catch(IllegalStateException expected){}
  for(String bad:new String[]{"field","method","duplicate","register"})try{PatchMusicColdStart.patch(fixture(bad));throw new AssertionError(bad);}catch(IllegalStateException expected){}
  try{PatchMusicColdStart.verifyBridge(original);throw new AssertionError("missing ABI");}catch(IllegalStateException expected){}
  if(args.length==1){DexFile actual=DexFileFactory.loadDexFile(new java.io.File(args[0]),Opcodes.forApi(28));PatchMusicColdStart.verifyRestoration(actual,PatchMusicColdStart.patch(actual));}
  System.out.println("Music7 policy schema/register/double-patch/ABI/debug/full-restoration PASS");
 }
}
