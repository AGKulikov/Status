/* SPDX-License-Identifier: GPL-3.0-or-later */
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.iface.value.*;
import java.io.File;
import java.util.*;

/** Reads encoded constants and actual instruction edges, never executes APK code. */
public final class VerifyMapProtectedPair {
    static final long CAP = 1L << 17;
    static final int MSG = 23;
    static final String APP = "Ldezz/status/widget/", NAV = "Lru/natro/navigation/";
    static final String CONTRACT = APP + "navigation/NavigationBridgeContract;";
    static final String ENDPOINT = APP + "navigation/NavigationHudEndpointService;";
    static final String PUBLISHER = APP + "navigation/MapProtectedAreasPublisher;";
    static final String COLLECTOR = APP + "navigation/MapProtectedAreasCollector;";
    static final String CLIENT = NAV + "NavigationBridgeClient;";
    static final String RENDERER = NAV + "HudMapRenderer;";
    static final String COORDINATOR = NAV + "MapOverlayPlacementCoordinator;";
    static final String BUNDLE = "Landroid/os/Bundle;";
    static final List<String> CHECKS = Arrays.asList("natroContractFields", "natroCapabilityGate",
            "natroMessageSend", "natroGeometryKeys", "natroPublicationPath", "natroDrawCollectors",
            "navigatorContractFields", "navigatorCapabilityAdvertisement", "navigatorMessageDispatch",
            "navigatorGeometryApply", "navigatorCoordinatorReserve");
    static final List<String> PATHS = Arrays.asList(
            "HudCanvasView.onDraw -> MapProtectedAreasCollector.begin/finish",
            "InstrumentClusterView.onDraw -> MapProtectedAreasCollector.begin/finish",
            "HudCompositeView -> MapProtectedAreasPublisher.publish",
            "InstrumentPanelView -> MapProtectedAreasPublisher.publish",
            "MapProtectedAreasPublisher.publish -> NavigationHudEndpointService.publishMapProtectedAreas",
            "NavigationHudEndpointService.sendProtectedAreas -> send(message=23)",
            "NavigationBridgeClient.sendHello -> Bundle.putLong(capabilities & 131072)",
            "NavigationBridgeClient.onMessage(case=23) -> applyProtectedAreas",
            "NavigationBridgeClient.applyProtectedAreas -> HudMapRenderer.updateProtectedAreas",
            "HudMapRenderer.updateProtectedAreas -> MapOverlayPlacementCoordinator.setProtectedAreas",
            "MapOverlayPlacementCoordinator.beginLayout -> app_overlay reservations");

    static void require(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("Protected-map pair contract: " + what);
    }
    static Map<String,ClassDef> load(File input, boolean navigator) throws Exception {
        MultiDexContainer<? extends DexFile> container = DexFileFactory.loadDexContainer(input, Opcodes.forApi(28));
        Map<String,ClassDef> result = new LinkedHashMap<>();
        boolean bridge = false;
        for (String name : container.getDexEntryNames()) {
            if (navigator && !name.equals("classes19.dex")) continue;
            if (navigator) bridge = true;
            if (!name.matches("classes(?:[2-9]|[1-9][0-9]+)?\\.dex")) continue;
            for (ClassDef c : container.getEntry(name).getDexFile().getClasses()) {
                if (c.getType().startsWith(navigator ? NAV : APP))
                    require(result.put(c.getType(),c) == null,"duplicate project class " + c.getType());
            }
        }
        require(!navigator || bridge,"Navigator classes19.dex missing");
        return result;
    }
    static ClassDef cls(Map<String,ClassDef> classes,String owner) {
        ClassDef c=classes.get(owner); require(c!=null,"missing class " + owner); return c;
    }
    static Method method(Map<String,ClassDef> classes,String owner,String name) {
        Method result=null;
        for(Method m:cls(classes,owner).getMethods()) if(m.getName().equals(name)) {
            require(result==null,"ambiguous method " + owner + name); result=m;
        }
        require(result!=null && result.getImplementation()!=null,"missing body " + owner + name);
        return result;
    }
    static long field(Map<String,ClassDef> classes,String owner,String name,String type) {
        for(Field f:cls(classes,owner).getStaticFields()) if(f.getName().equals(name)) {
            require(f.getType().equals(type),"wrong field type " + name);
            EncodedValue value=f.getInitialValue();
            if(value instanceof LongEncodedValue)return ((LongEncodedValue)value).getValue();
            if(value instanceof IntEncodedValue)return ((IntEncodedValue)value).getValue();
            throw new IllegalStateException("Missing numeric encoded value " + name);
        }
        throw new IllegalStateException("Missing encoded field " + owner + name);
    }
    static void fields(Map<String,ClassDef> classes,String owner) {
        require(field(classes,owner,"CAP_MAP_PROTECTED_AREAS","J")==CAP,"wrong capability field " + owner);
        require(field(classes,owner,"MSG_MAP_PROTECTED_AREAS","I")==MSG,"wrong message field " + owner);
    }
    static MethodReference reference(Instruction i) {
        if(!i.getOpcode().name.startsWith("invoke-") || !(i instanceof ReferenceInstruction))return null;
        Reference r=((ReferenceInstruction)i).getReference();
        return r instanceof MethodReference ? (MethodReference)r : null;
    }
    static boolean target(MethodReference r,String owner,String name) {
        return r!=null && r.getDefiningClass().equals(owner) && r.getName().equals(name);
    }
    static boolean calls(Method m,String owner,String name) {
        if(m.getImplementation()==null)return false;
        for(Instruction i:m.getImplementation().getInstructions())if(target(reference(i),owner,name))return true;
        return false;
    }
    static boolean classCalls(Map<String,ClassDef> classes,String from,String to,String name) {
        for(Method m:cls(classes,from).getMethods())if(calls(m,to,name))return true;
        return false;
    }
    static boolean readsField(Method m,String name) {
        for(Instruction i:m.getImplementation().getInstructions()) if(i instanceof ReferenceInstruction) {
            Reference r=((ReferenceInstruction)i).getReference();
            if(r instanceof FieldReference && ((FieldReference)r).getName().equals(name)
                    && i.getOpcode().name.startsWith("iget"))return true;
        }
        return false;
    }
    static int[] registers(Instruction i) {
        if(i instanceof RegisterRangeInstruction) {
            RegisterRangeInstruction r=(RegisterRangeInstruction)i;
            int[] result=new int[r.getRegisterCount()];
            for(int n=0;n<result.length;n++)result[n]=r.getStartRegister()+n;
            return result;
        }
        FiveRegisterInstruction r=(FiveRegisterInstruction)i;
        return Arrays.copyOf(new int[]{r.getRegisterC(),r.getRegisterD(),r.getRegisterE(),r.getRegisterF(),r.getRegisterG()},r.getRegisterCount());
    }
    static final class Call {
        final MethodReference method; final List<Object> values;
        Call(MethodReference method,List<Object> values){this.method=method;this.values=values;}
    }
    static final class Scan {
        final List<Call> calls=new ArrayList<>(); boolean capabilityGate;
    }
    /** Constant propagation is limited to straight-line instruction arguments; no string scanning. */
    static Scan scan(Method method) {
        Scan result=new Scan(); Map<Integer,Object> values=new HashMap<>();
        for(Instruction i:method.getImplementation().getInstructions()) {
            String op=i.getOpcode().name; MethodReference called=reference(i);
            if(called!=null) {
                List<Object> args=new ArrayList<>();for(int r:registers(i))args.add(values.get(r));
                result.calls.add(new Call(called,args));
            }
            if(op.equals("and-long") || op.equals("and-long/2addr")) {
                int left,right;
                if(i instanceof ThreeRegisterInstruction){left=((ThreeRegisterInstruction)i).getRegisterB();right=((ThreeRegisterInstruction)i).getRegisterC();}
                else{left=((TwoRegisterInstruction)i).getRegisterA();right=((TwoRegisterInstruction)i).getRegisterB();}
                Object a=values.get(left),b=values.get(right);
                if((Long.valueOf(CAP).equals(a)&&"capabilities-field".equals(b))
                        || (Long.valueOf(CAP).equals(b)&&"capabilities-field".equals(a)))result.capabilityGate=true;
            }
            if(!(i instanceof OneRegisterInstruction) || !i.getOpcode().setsRegister())continue;
            int dest=((OneRegisterInstruction)i).getRegisterA();Object value=null;
            if(op.startsWith("const") && i instanceof WideLiteralInstruction)value=((WideLiteralInstruction)i).getWideLiteral();
            else if(op.startsWith("const-string"))value=((StringReference)((ReferenceInstruction)i).getReference()).getString();
            else if(op.startsWith("move") && !op.startsWith("move-result") && i instanceof TwoRegisterInstruction)value=values.get(((TwoRegisterInstruction)i).getRegisterB());
            else if(op.equals("iget-wide") && i instanceof ReferenceInstruction) {
                Reference f=((ReferenceInstruction)i).getReference();
                if(f instanceof FieldReference && ((FieldReference)f).getName().equals("capabilities")
                        && ((FieldReference)f).getType().equals("J"))value="capabilities-field";
            }
            values.remove(dest);if(i.getOpcode().setsWideRegister())values.remove(dest+1);
            if(value!=null)values.put(dest,value);
        }
        return result;
    }
    static boolean argument(Scan scan,String owner,String name,int at,Object value) {
        for(Call c:scan.calls)if(target(c.method,owner,name)&&c.values.size()>at&&value.equals(c.values.get(at)))return true;
        return false;
    }
    static boolean advertises(Scan scan) {
        for(Call c:scan.calls)if(target(c.method,BUNDLE,"putLong")&&c.values.size()==4
                &&"capabilities".equals(c.values.get(1))&&c.values.get(2) instanceof Long
                &&(((Long)c.values.get(2))&CAP)!=0)return true;
        return false;
    }
    static void keys(Scan scan,String method) {
        for(String key:Arrays.asList("map_viewport","map_protected_rects"))
            require(argument(scan,BUNDLE,method,1,key),"missing geometry argument " + method + "/" + key);
    }
    static boolean switchReaches(Method method,int key,String owner,String name) {
        Map<Integer,Instruction> code=new LinkedHashMap<>();int address=0;
        for(Instruction i:method.getImplementation().getInstructions()){code.put(address,i);address+=i.getCodeUnits();}
        List<Integer> entries=new ArrayList<>();
        for(Map.Entry<Integer,Instruction> e:code.entrySet()) {
            String op=e.getValue().getOpcode().name;
            if(!op.equals("packed-switch")&&!op.equals("sparse-switch"))continue;
            Instruction payload=code.get(e.getKey()+((OffsetInstruction)e.getValue()).getCodeOffset());
            if(payload instanceof SwitchPayload) for(SwitchElement item:((SwitchPayload)payload).getSwitchElements())
                if(item.getKey()==key)entries.add(e.getKey()+item.getOffset());
        }
        require(entries.size()==1,"message23 must have one actual switch dispatch");
        Set<Integer> seen=new HashSet<>();ArrayDeque<Integer> pending=new ArrayDeque<>(entries);
        while(!pending.isEmpty()) {
            int pc=pending.removeFirst();if(!seen.add(pc))continue;Instruction i=code.get(pc);if(i==null)continue;
            if(target(reference(i),owner,name))return true;
            String op=i.getOpcode().name;
            if(op.startsWith("goto")){pending.add(pc+((OffsetInstruction)i).getCodeOffset());continue;}
            if(op.startsWith("if-"))pending.add(pc+((OffsetInstruction)i).getCodeOffset());
            if(i.getOpcode().canContinue() && !(i instanceof PayloadInstruction))pending.add(pc+i.getCodeUnits());
        }
        return false;
    }
    static void verifyNatro(Map<String,ClassDef> classes) {
        fields(classes,CONTRACT);
        Method send=method(classes,ENDPOINT,"sendProtectedAreas");Scan s=scan(send);
        require(s.capabilityGate,"Natro does not gate actual send on peer capability bit17");
        require(argument(s,ENDPOINT,"send",1,Long.valueOf(MSG)),"Natro does not send message23");keys(s,"putFloatArray");
        require(argument(s,BUNDLE,"putBoolean",1,"map_cluster"),"Natro destination geometry selector missing");
        Method publish=method(classes,PUBLISHER,"publish");
        require(calls(publish,ENDPOINT,"publishMapProtectedAreas"),"publisher to endpoint geometry edge missing");
        require(calls(method(classes,ENDPOINT,"publishMapProtectedAreas"),"Landroid/os/Handler;","postDelayed"),"endpoint geometry scheduling missing");
        for(String owner:Arrays.asList(APP+"hud/HudCompositeView;",APP+"instrument/InstrumentPanelView;"))
            require(classCalls(classes,owner,PUBLISHER,"publish"),"drawing owner to publisher edge missing " + owner);
        for(String owner:Arrays.asList(APP+"hud/HudCanvasView;",APP+"instrument/InstrumentClusterView;")) {
            Method draw=method(classes,owner,"onDraw");
            require(calls(draw,COLLECTOR,"begin")&&calls(draw,COLLECTOR,"finish")&&classCalls(classes,owner,COLLECTOR,"add"),"draw collector integration missing " + owner);
        }
    }
    static void verifyNavigator(Map<String,ClassDef> classes) {
        fields(classes,CLIENT);
        require(advertises(scan(method(classes,CLIENT,"sendHello"))),"Navigator hello does not advertise bit17");
        require(switchReaches(method(classes,CLIENT,"onMessage"),MSG,CLIENT,"applyProtectedAreas"),"message23 does not reach geometry handler");
        Method apply=method(classes,CLIENT,"applyProtectedAreas");keys(scan(apply),"getFloatArray");
        require(argument(scan(apply),BUNDLE,"getBoolean",1,"map_cluster"),"Navigator destination geometry selector missing");
        require(calls(apply,RENDERER,"updateProtectedAreas"),"client to renderer geometry edge missing");
        Method update=method(classes,RENDERER,"updateProtectedAreas");
        require(calls(update,COORDINATOR,"setProtectedAreas")&&calls(update,RENDERER,"requestOverlayLayout"),"renderer to coordinator/invalidation edge missing");
        Method layout=method(classes,COORDINATOR,"beginLayout");
        require(readsField(layout,"protectedAreas")&&calls(layout,"Ljava/util/ArrayList;","add")
                &&calls(layout,COORDINATOR.substring(0,COORDINATOR.length()-1)+"$Reservation;","<init>"),"protected footprints are not reserved by layout");
        method(classes,COORDINATOR,"setProtectedAreas");
    }
    static String json() {
        StringBuilder b=new StringBuilder("{\"checks\":{");boolean first=true;
        for(String check:CHECKS){if(!first)b.append(',');first=false;b.append('"').append(check).append("\":true");}
        b.append("},\"verifiedPaths\":[");first=true;
        for(String path:PATHS){if(!first)b.append(',');first=false;b.append('"').append(path).append('"');}
        return b.append("]}").toString();
    }
    public static void main(String[] args)throws Exception {
        require(args.length==2,"expected Natro APK and Navigator APK");
        verifyNatro(load(new File(args[0]),false));verifyNavigator(load(new File(args[1]),true));System.out.println(json());
    }
}
