/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import com.android.tools.smali.dexlib2.immutable.value.*;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Tiny project-owned DEX fixtures; no Navigator or application APK content is copied. */
public final class MapProtectedPairFixtures {
    static final String A="Ldezz/status/widget/",N="Lru/natro/navigation/",B="Landroid/os/Bundle;";
    static final String E=A+"navigation/NavigationHudEndpointService;",P=A+"navigation/MapProtectedAreasPublisher;";
    static final String C=N+"NavigationBridgeClient;",R=N+"HudMapRenderer;",O=N+"MapOverlayPlacementCoordinator;";
    static final String COL=A+"navigation/MapProtectedAreasCollector;";
    static String mutation;
    static boolean is(String name){return mutation.equals(name);}
    static MethodImplementationBuilder body(){return new MethodImplementationBuilder(16);}
    static void literal(MethodImplementationBuilder b,int reg,int value){b.addInstruction(new BuilderInstruction31i(Opcode.CONST,reg,value));}
    static void wide(MethodImplementationBuilder b,int reg,long value){b.addInstruction(new BuilderInstruction51l(Opcode.CONST_WIDE,reg,value));}
    static void string(MethodImplementationBuilder b,int reg,String value){b.addInstruction(new BuilderInstruction21c(Opcode.CONST_STRING,reg,new ImmutableStringReference(value)));}
    static void call(MethodImplementationBuilder b,String owner,String method){
        b.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,new ImmutableMethodReference(owner,method,Collections.emptyList(),"V")));
    }
    static void bundle(MethodImplementationBuilder b,String method,String key){
        string(b,1,key);
        List<String> params=Arrays.asList("Ljava/lang/String;",method.equals("putBoolean")?"Z":"[F");
        if(method.startsWith("get"))params=method.equals("getBoolean")?Arrays.asList("Ljava/lang/String;","Z"):Arrays.asList("Ljava/lang/String;");
        String returns=method.equals("getBoolean")?"Z":method.equals("getFloatArray")?"[F":"V";
        int count=method.equals("getFloatArray")?2:3;
        b.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_VIRTUAL,count,0,1,2,0,0,new ImmutableMethodReference(B,method,params,returns)));
    }
    static Method method(String owner,String name,MethodImplementationBuilder b){
        b.addInstruction(new BuilderInstruction10x(Opcode.RETURN_VOID));
        return new ImmutableMethod(owner,name,Collections.emptyList(),"V",9,Collections.emptySet(),Collections.emptySet(),b.getMethodImplementation());
    }
    static ClassDef cls(String owner,List<Field> fields,Method... methods){
        return new ImmutableClassDef(owner,1,"Ljava/lang/Object;",Collections.emptyList(),null,Collections.emptySet(),fields,Arrays.asList(methods));
    }
    static List<Field> fields(String owner,String side){
        List<Field> result=new ArrayList<>();
        if(!is(side+"_cap_missing")) result.add(new ImmutableField(owner,"CAP_MAP_PROTECTED_AREAS","J",25,
                new ImmutableLongEncodedValue(is(side+"_cap_wrong")?32768L:131072L),Collections.emptySet(),Collections.emptySet()));
        if(!is(side+"_msg_missing")) result.add(new ImmutableField(owner,"MSG_MAP_PROTECTED_AREAS","I",25,
                new ImmutableIntEncodedValue(is(side+"_msg_wrong")?22:23),Collections.emptySet(),Collections.emptySet()));
        return result;
    }
    static List<ClassDef> natro(){
        List<ClassDef> classes=new ArrayList<>();String contract=A+"navigation/NavigationBridgeContract;";
        classes.add(cls(contract,fields(contract,"natro")));
        MethodImplementationBuilder send=body();
        send.addInstruction(new BuilderInstruction22c(Opcode.IGET_WIDE,0,4,new ImmutableFieldReference(E.substring(0,E.length()-1)+"$Client;","capabilities","J")));
        wide(send,2,is("natro_gate_old")?32768L:131072L);
        send.addInstruction(new BuilderInstruction23x(Opcode.AND_LONG,0,0,2));
        bundle(send,"putFloatArray","map_viewport");
        bundle(send,"putFloatArray",is("natro_key_missing")?"old_rectangles":"map_protected_rects");
        bundle(send,"putBoolean","map_cluster");literal(send,1,is("natro_send_old")?22:23);
        send.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC,3,0,1,2,0,0,new ImmutableMethodReference(E,"send",Arrays.asList("Landroid/os/Messenger;","I","Landroid/os/Bundle;"),"Z")));
        MethodImplementationBuilder admission=body();call(admission,"Landroid/os/Handler;","postDelayed");
        classes.add(cls(E,Collections.emptyList(),method(E,"sendProtectedAreas",send),method(E,"publishMapProtectedAreas",admission)));
        MethodImplementationBuilder publish=body();if(!is("natro_publish_missing"))call(publish,E,"publishMapProtectedAreas");
        classes.add(cls(P,Collections.emptyList(),method(P,"publish",publish)));
        for(String owner:Arrays.asList(A+"hud/HudCompositeView;",A+"instrument/InstrumentPanelView;")){
            MethodImplementationBuilder b=body();call(b,P,"publish");classes.add(cls(owner,Collections.emptyList(),method(owner,"publishGeometry",b)));
        }
        for(String owner:Arrays.asList(A+"hud/HudCanvasView;",A+"instrument/InstrumentClusterView;")){
            MethodImplementationBuilder b=body();call(b,COL,"begin");call(b,COL,"finish");
            if(!is("natro_draw_missing"))call(b,COL,"add");classes.add(cls(owner,Collections.emptyList(),method(owner,"onDraw",b)));
        }
        return classes;
    }
    static List<ClassDef> navigator(){
        List<ClassDef> classes=new ArrayList<>();MethodImplementationBuilder hello=body();
        string(hello,1,"capabilities");wide(hello,2,is("nav_hello_old")?0xbfe7L:0x3bfe7L);
        hello.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_VIRTUAL,4,0,1,2,3,0,new ImmutableMethodReference(B,"putLong",Arrays.asList("Ljava/lang/String;","J"),"V")));
        MethodImplementationBuilder dispatch=body();
        dispatch.addInstruction(new BuilderInstruction31t(Opcode.PACKED_SWITCH,0,dispatch.getLabel("switch")));
        dispatch.addInstruction(new BuilderInstruction10x(Opcode.RETURN_VOID));
        dispatch.addLabel("case");call(dispatch,C,"applyProtectedAreas");
        dispatch.addInstruction(new BuilderInstruction10x(Opcode.RETURN_VOID));
        dispatch.addLabel("switch");dispatch.addInstruction(new BuilderPackedSwitchPayload(is("nav_dispatch_old")?22:23,Arrays.asList(dispatch.getLabel("case"))));
        MethodImplementationBuilder apply=body();bundle(apply,"getFloatArray","map_viewport");
        bundle(apply,"getFloatArray",is("nav_key_missing")?"old_rectangles":"map_protected_rects");bundle(apply,"getBoolean","map_cluster");
        if(!is("nav_renderer_missing"))call(apply,R,"updateProtectedAreas");
        classes.add(cls(C,fields(C,"nav"),method(C,"sendHello",hello),method(C,"onMessage",dispatch),method(C,"applyProtectedAreas",apply)));
        MethodImplementationBuilder update=body();
        if(!is("nav_coordinator_missing"))call(update,O,"setProtectedAreas");call(update,R,"requestOverlayLayout");
        classes.add(cls(R,Collections.emptyList(),method(R,"updateProtectedAreas",update)));
        MethodImplementationBuilder layout=body();
        layout.addInstruction(new BuilderInstruction22c(Opcode.IGET_OBJECT,0,4,new ImmutableFieldReference(O,"protectedAreas","Ljava/util/ArrayList;")));
        if(!is("nav_reservation_missing"))call(layout,"Ljava/util/ArrayList;","add");call(layout,O.substring(0,O.length()-1)+"$Reservation;","<init>");
        classes.add(cls(O,Collections.emptyList(),method(O,"beginLayout",layout),method(O,"setProtectedAreas",body())));
        return classes;
    }
    static void write(Path path,String lane,List<ClassDef> classes)throws Exception{
        MemoryDataStore data=new MemoryDataStore();DexPool.writeTo(data,new ImmutableDexFile(Opcodes.forApi(28),classes));
        try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(path))){out.putNextEntry(new ZipEntry(lane));out.write(data.getData());out.closeEntry();}
    }
    public static void main(String[] args)throws Exception{
        mutation=args[0];Path out=Paths.get(args[1]);Files.createDirectories(out);
        write(out.resolve("natro.apk"),"classes.dex",natro());write(out.resolve("navigator.apk"),"classes19.dex",navigator());
    }
}
