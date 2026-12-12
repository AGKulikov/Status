package dezz.status.widget.phone.transport.v2.android;

import android.app.Application;
import android.bluetooth.*;
import android.content.Context;
import dezz.status.widget.phone.Delivery;
import dezz.status.widget.phone.transport.v2.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBluetoothManager;
import static org.junit.Assert.*;
import static dezz.status.widget.phone.transport.v2.android.AddressRouteTest.*;

/** Matched virtual-time first openings. All policies see the same synthetic environment. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,manifest=Config.NONE,
        shadows={AddressRouteTest.Device.class,Comparison.Manager.class})
public class Comparison {
    static final GattResultV2 OK=GattResultV2.SUCCESS;
    static final int[] BOUNDARIES={25,100,250,499,500,501,750,1000,1500,3000};
    static final String[] STATES={"held","released","closing","connecting","absent"};
    static final String[] VIEWS={"current","positive","negative","unknown"};
    static final String[] ENV={"ok","slow","timeout","failure","incomplete"};
    static final String[] MODES={"current","probe","skip","wait500","delay500","reference",
                                "wait100","delay100","wait1000","delay1000"};

    @Implements(BluetoothManager.class)
    public static class Manager extends ShadowBluetoothManager {
        static int value, queries;
        static BluetoothDevice target, unrelated;
        @Implementation protected List<BluetoothDevice> getConnectedDevices(int profile) {
            assertEquals(BluetoothProfile.GATT,profile);
            ++queries;
            if(value<0) throw new SecurityException("synthetic unavailable result");
            return value==1 ? List.of(unrelated,target) : List.of(unrelated);
        }
    }

    // Only the Android-visible snapshot crosses this boundary. No access to hidden ATT state.
    static int probe(BluetoothManager manager, BluetoothDevice selected) {
        try {
            return manager.getConnectionState(selected,BluetoothProfile.GATT)
                    ==BluetoothProfile.STATE_CONNECTED ? 1 : 0;
        } catch(SecurityException unavailable) {
            return -1;
        }
    }

    // Negative return is the deliberately unsafe control, never production logic.
    static int decision(String mode, int profile, boolean ownReady) {
        if(ownReady) return -1;
        if(mode.equals("skip") && profile==1) return -1;
        if(mode.startsWith("wait") && profile==1) return Integer.parseInt(mode.substring(4));
        if(mode.startsWith("delay")) return Integer.parseInt(mode.substring(5));
        return 0;
    }

    static class Pie implements AutoCloseable {
        final Process process;
        final BufferedReader from;
        final PrintWriter to;
        Pie() throws IOException {
            process=new ProcessBuilder(System.getProperty("bench.native"))
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            from=process.inputReader(); to=new PrintWriter(process.outputWriter(),true);
        }
        int[] open(String state,String outcome) throws IOException {
            to.println(state+" "+outcome);
            String reply=from.readLine();
            assertNotNull(reply);
            int[] tuple=Arrays.stream(reply.split(" ")).mapToInt(Integer::parseInt).toArray();
            assertEquals(4,tuple.length);
            return tuple;
        }
        public void close() throws Exception {
            to.close();from.close();
            if(!process.waitFor(5,java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly(); fail("Pie did not stop");
            }
            assertEquals(0,process.exitValue());
        }
    }

    static AndroidCentralRoute.State subscribe(AndroidCentralRoute.State start, int fault) {
        AndroidCentralRoute.State s=AndroidCentralRoute.connected(start,start.expected,true).state;
        assertEquals(AndroidCentralRoute.Phase.DISCOVERING,s.phase);
        IphoneGattInventoryV2 inv=new IphoneGattInventoryV2(fault!=1,true,true,true,true,
                true,true,true,true,false);
        s=AndroidCentralRoute.servicesDiscovered(s,s.expected,inv).state;
        if(fault==1) {
            assertEquals(AndroidCentralRoute.Phase.WAIT_HELPER_REDISCOVERY,s.phase);
            s=AndroidCentralRoute.deadline(s,s.expected).state;
            s=AndroidCentralRoute.servicesDiscovered(s,s.expected,inv).state;
            assertEquals(AndroidCentralRoute.Phase.RETRY_DRAINING,s.phase);
            return s;
        }
        s=AndroidCentralRoute.peerProof(s,s.expected,new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
                IphoneBleMode.ANDROID_CENTRAL,BlePeerRole.IPHONE_HELPER_PERIPHERAL,
                H.toString(),true,true,true),OK).state;
        s=AndroidCentralRoute.routeControlSubscribed(s,s.expected,OK).state;
        s=AndroidCentralRoute.telemetrySubscribed(s,s.expected,OK).state;
        s=AndroidCentralRoute.notificationSourceSubscribed(s,s.expected,OK).state;
        assertFalse(s.isReady());
        assertEquals(AndroidCentralRoute.Phase.SUBSCRIBING_DATA_SOURCE,s.phase);
        s=AndroidCentralRoute.dataSourceSubscribed(s,s.expected,
                fault==2?GattResultV2.AUTHORIZATION_DENIED:OK).state;
        assertEquals(fault==0,s.isReady());
        return s;
    }

    private static void setRequest(AddressRouteTest f, long processId) throws Exception {
        IphoneTransportStartRequest req=new IphoneTransportStartRequest(new BleRouteEpoch(processId,1),
                A,H.toString(),true,0,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY);
        f.put("startRequest",req);
        f.s=AndroidCentralRoute.start(req).state;
        assertEquals(AndroidCentralRoute.Phase.STARTUP_QUIET,f.s.phase);
    }

    // These are same-process controls. Do not mix them with package replacements.
    static void warmChecks(int id) throws Exception {
        Object old=new Object();
        AddressRouteTest f=new AddressRouteTest();
        f.setup();
        try {
            setRequest(f,id+10);
            assertTrue(ProcessGattRegistrationGateV2.tryAcquire(old));
            f.direct();
            assertTrue(calls.isEmpty());
            assertTrue(ProcessGattRegistrationGateV2.owns(old));
            ProcessGattRegistrationGateV2.release(old);
            assertEquals(List.of(B),calls);
            AndroidCentralRoute.State s=subscribe(f.s,0);
            Delivery existing=new Delivery();
            assertTrue(existing.accept(s));
            assertEquals(-1,decision("probe",id%3-1,existing.ready()));
            assertTrue(AndroidCentralRoute.selectedPhonePresent(s).effects.isEmpty());
            assertEquals(1,calls.size());
        } finally {f.cleanup();}
    }

    static void run(Pie pie,PrintWriter out,int id,int k,String state,String view,
                    String env,String mode) throws Exception {
        // A new epoch, adapter fixture, registration gate, route and delivery gate for each trial.
        AddressRouteTest f=new AddressRouteTest();
        f.setup();
        try {
            setRequest(f,10000L+id);
            Delivery gate=new Delivery();
            assertFalse(gate.ready());
            assertFalse(ProcessGattRegistrationGateV2.acquisitionBlocked());
            int boundary=BOUNDARIES[k];
            Manager.queries=0;Manager.target=f.enrolled;Manager.unrelated=f.selected;
            Manager.value=switch(view){
                case "current" -> state.equals("held")||state.equals("released") ? 1 : 0;
                case "positive" -> 1;
                case "negative" -> 0;
                default -> -1;
            };
            boolean query=mode.equals("probe")||mode.equals("skip")||mode.startsWith("wait");
            BluetoothManager manager=(BluetoothManager) RuntimeEnvironment.getApplication()
                    .getSystemService(Context.BLUETOOTH_SERVICE);
            int observed=query ? probe(manager,f.enrolled) : -2;
            assertEquals(query ? 1 : 0, Manager.queries);
            if(query) assertEquals(Manager.value,observed);
            // Reference is an upper-bound experiment with a signal missing from the public API.
            int delay=mode.equals("reference") && state.equals("closing") ?
                    Math.min(boundary,500) : decision(mode,observed,gate.ready());
            String path=state;
            if(delay>=boundary && (state.equals("closing")||state.equals("released"))) path="absent";
            int status=-1, lower=0, immediate=0;
            long response=-1,ready=-1;
            String result="skipped";
            if(delay>=0){
                f.direct();
                assertEquals(List.of(B),calls);
                assertTrue(ProcessGattRegistrationGateV2.owns(f.get("owner")));
                assertTrue(AndroidCentralRoute.selectedPhonePresent(f.s,false).effects.isEmpty());
                String outcome=env.equals("timeout")||env.equals("failure") ? env:"success";
                int[] nativeResult=pie.open(path,outcome);
                lower=nativeResult[1]; immediate=nativeResult[2];status=nativeResult[3];
                if(status==0) {
                    int fault=env.equals("incomplete")?1+k%2:0;
                    AndroidCentralRoute.State s=subscribe(f.s,fault);
                    boolean delivery=gate.accept(s);
                    assertEquals(fault==0,delivery);
                    result=delivery?"ready":fault==1?"helper_missing":"data_denied";
                    response=immediate==1 ? 20+k : (env.equals("slow")?900:150)+20*k;
                    if(delivery) ready=Delivery.firstRouteStart()+delay+response+
                            (env.equals("slow")?3000:1700)+30*k;
                } else {
                    assertEquals(133,status);
                    boolean timeout=env.equals("timeout") && nativeResult[0]==1;
                    result=timeout?"timeout133":nativeResult[0]==0?"closing133":"link133";
                    response=timeout?30012+k:20+k;
                    // At the slow boundary only the initial platform reply is scored. Natro's
                    // intervening watchdogs/reassertions are not simulated as extra clients.
                    if(!timeout) {
                        BleRouteTransition<AndroidCentralRoute.State> err=
                                AndroidCentralRoute.registeredConnectionError133(f.s,f.s.expected,0);
                        assertTrue(err.accepted);
                        assertFalse(err.state.isReady());
                    }
                }
            } else assertTrue(calls.isEmpty());
            assertEquals(result.equals("ready"),gate.ready());
            out.println(id+","+state+","+view+","+env+","+boundary+","+mode+","+observed+","+
                    delay+","+calls.size()+","+lower+","+immediate+","+status+","+response+","+
                    ready+","+result);
        } finally {f.cleanup();}
    }

    @Test public void pairedUpdates() throws Exception {
        assertEquals(11000L,Delivery.firstRouteStart());
        int id=0;
        try (Pie pie=new Pie();PrintWriter out=new PrintWriter(System.getProperty("bench.csv"))){
            out.println("case,state,view,env,edge_ms,mode,probe,wait_ms,requests,lower,immediate,status,reply_ms,ready_ms,result");
            for(String state:STATES)for(String view:VIEWS)for(String env:ENV)
                for(int k=0;k<BOUNDARIES.length;k++){
                    warmChecks(++id);
                    for(String mode:MODES)run(pie,out,id,k,state,view,env,mode);
                    if(id%100==0)System.out.println("matched="+id);
                }
            assertEquals(1000,id);
            assertFalse(out.checkError());
        }
    }
}
