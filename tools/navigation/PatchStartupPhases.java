/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Pinned passive wrappers. Original method bodies/debug/try blocks are retained verbatim. */
public final class PatchStartupPhases {
    static final String BRIDGE = "Lru/natro/navigation/NavigatorStartupHooks;";
    static final String ORIGINAL = "natro$startup$original$";
    static final class Target {
        final String lane, owner, method, prefix, digest;
        final List<String> params;
        final boolean isStatic;
        Target(String lane, String owner, String method, String prefix, String digest, boolean isStatic, String... params) {
            this.lane=lane; this.owner=owner; this.method=method; this.prefix=prefix; this.digest=digest;
            this.isStatic=isStatic; this.params=Arrays.asList(params);
        }
    }
    static Target target(String lane) {
        switch(lane) {
            case "classes4.dex": return new Target(lane,"Lru/yandex/yandexmaps/app/MapActivity;","onCreate","map",
                    "68f78d368c8051dc69cf689a3e4703c0c421740c29ca44af292e72243684216c",false,"Landroid/os/Bundle;");
            case "classes8.dex": return new Target(lane,"Lru/yandex/yandexnavi/NaviApplication;","onCreate","application",
                    "d8212ed318b43e9381e14efcd64d5cfd14d8865607f29c35ca94d8cd8eb0eadc",false);
            case "classes15.dex": return new Target(lane,"Lcom/yandex/runtime/Runtime;","init","runtime",
                    "aac286e3fe694ad9fb4144b6736bb5ca9a22f26d138dcbb0f2385dd19fa81388",true,
                    "Landroid/content/Context;","Ljava/lang/String;");
            default: throw new IllegalArgumentException("Unreviewed DEX lane");
        }
    }
    static boolean signature(Method m, Target t, String name) {
        return m.getDefiningClass().equals(t.owner) && m.getName().equals(name)
                && m.getParameterTypes().equals(t.params) && m.getReturnType().equals("V");
    }
    static ImmutableMethod copy(Method m,String name,int flags,MethodImplementation body) {
        return new ImmutableMethod(m.getDefiningClass(),name,m.getParameters(),m.getReturnType(),flags,
                m.getAnnotations(),m.getHiddenApiRestrictions(),body);
    }
    private static void hook(MethodImplementationBuilder b, Target t, String suffix) {
        b.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,
                new ImmutableMethodReference(BRIDGE,t.prefix+suffix,Collections.emptyList(),"V")));
    }
    /** Each optional callback has its own catch-all. The original throwable stays in v0. */
    static MethodImplementation wrapper(Target t) {
        int words=t.params.size()+(t.isStatic?0:1);
        MethodImplementationBuilder b=new MethodImplementationBuilder(words+2);
        b.addLabel("enter"); hook(b,t,"Enter"); b.addLabel("enterEnd");
        b.addInstruction(new BuilderInstruction10t(Opcode.GOTO,b.getLabel("body")));
        b.addLabel("enterError"); b.addInstruction(new BuilderInstruction11x(Opcode.MOVE_EXCEPTION,1));
        b.addLabel("body");
        b.addInstruction(new BuilderInstruction3rc(t.isStatic?Opcode.INVOKE_STATIC_RANGE:Opcode.INVOKE_DIRECT_RANGE,
                2,words,new ImmutableMethodReference(t.owner,ORIGINAL+t.method,t.params,"V")));
        b.addLabel("bodyEnd");
        b.addLabel("returned"); hook(b,t,"Return"); b.addLabel("returnedEnd");
        b.addInstruction(new BuilderInstruction10t(Opcode.GOTO,b.getLabel("done")));
        b.addLabel("returnedError"); b.addInstruction(new BuilderInstruction11x(Opcode.MOVE_EXCEPTION,1));
        b.addLabel("done"); b.addInstruction(new BuilderInstruction10x(Opcode.RETURN_VOID));
        b.addLabel("failed"); b.addInstruction(new BuilderInstruction11x(Opcode.MOVE_EXCEPTION,0));
        b.addLabel("thrown"); hook(b,t,"Throw"); b.addLabel("thrownEnd");
        b.addInstruction(new BuilderInstruction10t(Opcode.GOTO,b.getLabel("rethrow")));
        b.addLabel("thrownError"); b.addInstruction(new BuilderInstruction11x(Opcode.MOVE_EXCEPTION,1));
        b.addLabel("rethrow"); b.addInstruction(new BuilderInstruction11x(Opcode.THROW,0));
        b.addCatch(b.getLabel("enter"),b.getLabel("enterEnd"),b.getLabel("enterError"));
        b.addCatch(b.getLabel("body"),b.getLabel("bodyEnd"),b.getLabel("failed"));
        b.addCatch(b.getLabel("returned"),b.getLabel("returnedEnd"),b.getLabel("returnedError"));
        b.addCatch(b.getLabel("thrown"),b.getLabel("thrownEnd"),b.getLabel("thrownError"));
        return b.getMethodImplementation();
    }
    static DexFile transform(DexFile dex,Target t,boolean restore) {
        List<ClassDef> classes=new ArrayList<>(); int hits=0;
        for(ClassDef cls:dex.getClasses()) {
            if(!cls.getType().equals(t.owner)) {classes.add(cls);continue;}
            Method entry=null,original=null;
            for(Method m:cls.getMethods()) {
                if(signature(m,t,t.method)) entry=m;
                if(m.getName().startsWith(ORIGINAL)) {
                    if(!signature(m,t,ORIGINAL+t.method)||original!=null)throw new IllegalStateException("Unexpected original alias");
                    original=m;
                }
            }
            if(entry==null || entry.getImplementation()==null || (restore != (original!=null))
                    || AccessFlags.STATIC.isSet(entry.getAccessFlags())!=t.isStatic
                    || AccessFlags.SYNCHRONIZED.isSet(entry.getAccessFlags())
                    || AccessFlags.DECLARED_SYNCHRONIZED.isSet(entry.getAccessFlags()))
                throw new IllegalStateException("Method ABI/already-patched mismatch");
            List<Method> methods=new ArrayList<>();
            for(Method m:cls.getMethods()) {
                if(signature(m,t,ORIGINAL+t.method))continue;
                if(!signature(m,t,t.method)) {methods.add(m);continue;}
                hits++;
                if(restore) methods.add(copy(entry,t.method,entry.getAccessFlags(),original.getImplementation()));
                else {
                    methods.add(copy(entry,t.method,entry.getAccessFlags(),wrapper(t)));
                    int flags=(entry.getAccessFlags() & ~(AccessFlags.PUBLIC.getValue()|AccessFlags.PROTECTED.getValue()))
                            | AccessFlags.PRIVATE.getValue() | AccessFlags.SYNTHETIC.getValue();
                    methods.add(copy(entry,ORIGINAL+t.method,flags,entry.getImplementation()));
                }
            }
            classes.add(new ImmutableClassDef(cls.getType(),cls.getAccessFlags(),cls.getSuperclass(),cls.getInterfaces(),
                    cls.getSourceFile(),cls.getAnnotations(),cls.getFields(),methods));
        }
        if(hits!=1) throw new IllegalStateException("Expected one exact target");
        return new ImmutableDexFile(dex.getOpcodes(),classes);
    }
    static byte[] canonical(DexFile dex) throws Exception {
        MemoryDataStore out=new MemoryDataStore(); DexPool.writeTo(out,dex); return out.getData();
    }
    static void verify(DexFile before,DexFile after,Target t) throws Exception {
        if(!Arrays.equals(canonical(transform(before,t,false)),canonical(after)))
            throw new IllegalStateException("Unexpected native instructions/metadata or wrapper");
        if(!Arrays.equals(canonical(before),canonical(transform(after,t,true))))
            throw new IllegalStateException("Native body restoration differs");
    }
    public static void main(String[] args)throws Exception {
        if(args.length!=4||!(args[0].equals("patch")||args[0].equals("verify")))
            throw new IllegalArgumentException("patch|verify LANE BASELINE_DEX OUTPUT_DEX");
        Target t=target(args[1]);byte[] input=Files.readAllBytes(Paths.get(args[2]));
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        if(!digest.equals(t.digest))throw new IllegalStateException("Unreviewed native DEX SHA-256");
        DexFile before=DexFileFactory.loadDexFile(Paths.get(args[2]).toFile(),Opcodes.forApi(28));
        if(args[0].equals("patch"))DexPool.writeTo(args[3],transform(before,t,false));
        DexFile after=DexFileFactory.loadDexFile(Paths.get(args[3]).toFile(),Opcodes.forApi(28));
        verify(before,after,t);
        System.out.println(t.lane+": one wrapper, 3 fail-open callbacks, original method/body restoration PASS");
    }
}
