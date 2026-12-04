/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.*;
import com.android.tools.smali.dexlib2.immutable.debug.ImmutableLineNumber;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import java.nio.file.*;
import java.util.*;

/** Synthetic DEX only. Also executes the small emitted wrapper opcode set, including handlers. */
public final class PatchStartupPhasesSelfTest {
    static DexFile fixture(PatchStartupPhases.Target t) {
        List<ImmutableMethodParameter> params=new ArrayList<>();
        for(String p:t.params)params.add(new ImmutableMethodParameter(p,Collections.singleton(new ImmutableAnnotation(AnnotationVisibility.RUNTIME,"Lexample/KeepParam;",Collections.emptySet())),"nativeArg"));
        int flags=AccessFlags.PUBLIC.getValue()|(t.isStatic?AccessFlags.STATIC.getValue():AccessFlags.FINAL.getValue());
        Method method=new ImmutableMethod(t.owner,t.method,params,"V",flags,Collections.singleton(new ImmutableAnnotation(AnnotationVisibility.RUNTIME,"Lexample/Keep;",Collections.emptySet())),null,
                new ImmutableMethodImplementation(4,Arrays.asList(new ImmutableInstruction10x(Opcode.NOP),
                        new ImmutableInstruction10x(Opcode.RETURN_VOID)),null,Collections.singletonList(new ImmutableLineNumber(0,47))));
        return new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef(
                t.owner,1,"Ljava/lang/Object;",null,"fixture.java",null,null,Collections.singletonList(method))));
    }
    static void expectRejected(RunnableWithException action)throws Exception {
        try {action.run();throw new AssertionError("Mutation/missing target accepted");}
        catch(IllegalStateException expected) { }
    }
    interface RunnableWithException {void run()throws Exception;}
    static void execute(MethodImplementation body,boolean originalThrows,String hookThrows)throws Exception {
        Map<Integer,Instruction> code=new HashMap<>();int end=0;
        for(Instruction i:body.getInstructions()){code.put(end,i);end+=i.getCodeUnits();}
        Object original=new Object(),diagnostic=new Object(),pending=null;
        Object[] regs=new Object[body.getRegisterCount()];
        for(int i=2;i<regs.length;i++)regs[i]=new Object();
        Object[] params=regs.clone(); int pc=0,calls=0,steps=0;boolean returned=false;Object escaped=null;
        while(pc<end && steps++<40) {
            Instruction i=code.get(pc);Object thrown=null;int next=pc+i.getCodeUnits();
            switch(i.getOpcode()) {
                case INVOKE_STATIC: case INVOKE_STATIC_RANGE: case INVOKE_DIRECT_RANGE:
                    MethodReference ref=(MethodReference)((ReferenceInstruction)i).getReference();
                    if(ref.getDefiningClass().equals(PatchStartupPhases.BRIDGE)) {
                        if(ref.getName().endsWith(hookThrows))thrown=diagnostic;
                    } else {
                        calls++;RegisterRangeInstruction invoke=(RegisterRangeInstruction)i;
                        if(invoke.getStartRegister()!=2||invoke.getRegisterCount()!=regs.length-2)
                            throw new AssertionError("Native parameter forwarding changed");
                        for(int r=2;r<regs.length;r++)if(regs[r]!=params[r])throw new AssertionError("Parameter overwritten");
                        if(originalThrows)thrown=original;
                    }
                    break;
                case MOVE_EXCEPTION: regs[((OneRegisterInstruction)i).getRegisterA()]=pending;pending=null;break;
                case THROW: thrown=regs[((OneRegisterInstruction)i).getRegisterA()];break;
                case GOTO: next=pc+((OffsetInstruction)i).getCodeOffset();break;
                case RETURN_VOID: returned=true;pc=end;continue;
                default: throw new AssertionError("Unexpected wrapper opcode "+i.getOpcode());
            }
            if(thrown!=null) {
                boolean caught=false;
                for(TryBlock<? extends ExceptionHandler> block:body.getTryBlocks())
                    if(pc>=block.getStartCodeAddress()&&pc<block.getStartCodeAddress()+block.getCodeUnitCount()) {
                        if(block.getExceptionHandlers().size()!=1||block.getExceptionHandlers().get(0).getExceptionType()!=null)
                            throw new AssertionError("Only local catch-all boundaries expected");
                        pending=thrown;next=block.getExceptionHandlers().get(0).getHandlerCodeAddress();caught=true;break;
                    }
                if(!caught){escaped=thrown;break;}
            }
            pc=next;
        }
        if(calls!=1||returned==originalThrows||(originalThrows?escaped!=original:escaped!=null))
            throw new AssertionError("Native return/throw identity changed");
    }
    public static void main(String[] args)throws Exception {
        Path dir=Files.createTempDirectory("startup-dex-fixture");int paths=0;
        try {
            for(String lane:Arrays.asList("classes4.dex","classes8.dex","classes15.dex")) {
                PatchStartupPhases.Target t=PatchStartupPhases.target(lane);
                DexFile before=fixture(t), patched=PatchStartupPhases.transform(before,t,false);
                Path file=dir.resolve(lane);DexPool.writeTo(file.toString(),patched);
                DexFile after=DexFileFactory.loadDexFile(file.toFile(),Opcodes.forApi(28));
                PatchStartupPhases.verify(before,after,t);
                for(ClassDef c:after.getClasses())for(Method m:c.getMethods())if(m.getName().equals(t.method)) {
                    if(m.getImplementation().getTryBlocks().size()!=4)throw new AssertionError("Fail-open boundaries");
                    for(boolean failure:new boolean[]{false,true})for(String hook:new String[]{"none","Enter","Return","Throw"}) {
                        execute(m.getImplementation(),failure,hook);paths++;
                    }
                }
                expectRejected(()->PatchStartupPhases.transform(after,t,false));
                expectRejected(()->PatchStartupPhases.transform(new ImmutableDexFile(Opcodes.forApi(28),Collections.emptyList()),t,false));
                expectRejected(()->PatchStartupPhases.verify(before,before,t));
                // A changed native body is not accepted merely because a valid wrapper exists.
                ClassDef c=after.getClasses().iterator().next();List<Method> methods=new ArrayList<>();
                for(Method m:c.getMethods())methods.add(m.getName().startsWith(PatchStartupPhases.ORIGINAL)
                        ?PatchStartupPhases.copy(m,m.getName(),m.getAccessFlags(),new ImmutableMethodImplementation(4,
                          Collections.singletonList(new ImmutableInstruction10x(Opcode.RETURN_VOID)),null,null)):m);
                DexFile tampered=new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef(
                        c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods)));
                expectRejected(()->PatchStartupPhases.verify(before,tampered,t));
                List<Method> stripped=new ArrayList<>();
                for(Method m:c.getMethods())stripped.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),
                        m.getReturnType(),m.getAccessFlags(),Collections.emptySet(),m.getHiddenApiRestrictions(),m.getImplementation()));
                DexFile noMetadata=new ImmutableDexFile(Opcodes.forApi(28),Collections.singletonList(new ImmutableClassDef(
                        c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),stripped)));
                expectRejected(()->PatchStartupPhases.verify(before,noMetadata,t));
            }
        } finally {try(java.util.stream.Stream<Path> files=Files.walk(dir)){files.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(Exception e){throw new RuntimeException(e);}});}}
        System.out.println("Startup DEX fixtures PASS:3 lanes,24 return/throw/failing-hook paths,15 rejection cases");
    }
}
