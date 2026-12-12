// Embedded by run.py in the project's AncsAttemptReplay. Durations in virtual ms.
 static final long ORIGIN=100000, START=11000, NEVER=10000000;
 static final String HELPER="11111111-1111-1111-1111-111111111111";
 static final String[] ARMS=("natro preflight skip shuangqiao android_sync iphone_bridge wear_bridge ble_keeper "+
        "nordic_stop nordic_scan scan5cap direct pause3 scan3 scan5 scan8 scan15 scan30 "+
        "background bg_after hybrid3 single32 cutoff15 adaptive guard5 guard_step guard8 entry_scan entry_pause scan_first hybrid5 hybrid8 hybrid12 hybrid20 hybrid30 steps8 scan_guard8 scan_steps8 mixed scan_mixed").split(" ");
 static final String[] GROUPS=("normal late fast frozen returns brief silent busy absent descriptor").split(" ");
 static final Set<String> PORTS=Set.of("shuangqiao","android_sync","iphone_bridge","wear_bridge","ble_keeper");
 static final class Case {
    int id,latency,advLag,setup,lock,until,opens,fast;
    String group,suite;
    boolean visible,systemUp,background,absent,noCallback,cccd;
    long seed;
    int drain=2000,postLock=0;
    Case(int i,String run){
       id=i;suite=run;group=GROUPS[i%10];
       seed=(run.equals("verification")?15037991L:run.equals("variable")?27341155L:run.equals("holdout")?56833127L:run.equals("repeat")?794631L:121226L)+i*6700417L;
       Random r=new Random(seed);
       latency=120+r.nextInt(1281);advLag=100+r.nextInt(1601);setup=900+r.nextInt(1701);
       visible=r.nextBoolean();background=r.nextBoolean();systemUp=r.nextBoolean();
       until=600000;
       switch(group){
        case "normal" -> {}
        case "late" -> opens=(i==1?14327:i==11?15520:9000+r.nextInt(16001))-latency;
        case "fast" -> fast=400+r.nextInt(5501);
        case "frozen" -> lock=2000+r.nextInt(26001);
        case "returns" -> opens=35000+r.nextInt(80001);
        case "brief" -> {opens=5000+r.nextInt(125001);until=opens+4200+r.nextInt(10001);}
        case "silent" -> noCallback=true;
        case "busy" -> lock=38000+r.nextInt(55001);
        case "absent" -> {absent=true;opens=(int)NEVER;}
        case "descriptor" -> cccd=true;
       }
       if(opens>0)systemUp=false;
       if(run.equals("no_adv"))visible=false;
       if(run.equals("all_adv"))visible=true;
       if(run.equals("gap"))postLock=4200;
       if(run.equals("active_bg"))background=true;
       if(run.equals("no_bg"))background=false;
       if(run.equals("long_tail")&&group.equals("late"))opens=20000+r.nextInt(9401)-latency;
       if(run.equals("gap7"))postLock=7000;
       if(run.equals("gap10"))postLock=10000;
       if(run.equals("once"))postLock=6500;
       if(run.equals("holdout")||run.equals("variable")||run.equals("verification")){
           postLock=r.nextInt(7001);if(run.equals("variable")||run.equals("verification"))postLock=-1;
           if(group.equals("brief"))until=opens+3000+r.nextInt(14501);
           if(group.equals("busy"))lock=35000+r.nextInt(80001);
           if(group.equals("fast"))fast=400+r.nextInt(8801);
           if(group.equals("frozen"))lock=3000+r.nextInt(35001);
           if(group.equals("returns"))opens=30000+r.nextInt(100001);
       }
       if(run.equals("early")){opens=0;until=600000;lock=0;fast=0;noCallback=false;absent=false;cccd=false;}
    }
    boolean here(long t){return !absent && t>=opens && t<=until;}
    String input(){return String.join(",",suite,""+id,group,""+seed,""+opens,""+until,""+fast,""+lock,
        ""+latency,""+advLag,""+setup,""+visible,""+background,""+systemUp,""+noCallback,""+cccd,""+postLock);}
 }
 static final class Rig extends Transport {
    Case c;String arm;Random random;
    boolean stock,port,passive,halt,bypass,connected,sawReply,badDescriptor,stuck,skipped;
    long opened,ready=-1,firstError=-1,firstOpen=-1,firstClose=-1,lastClose=-NEVER,drain,wait,watch,find,
         pendingHit=NEVER,directEnd=NEVER,nextAllowed=-NEVER,firstLink=-1;
    int clients,bg,errors,fastErrors,scans,deadlines,cancelledGood,cancelled133,late,closes,descriptors,
        backgroundClients,queued,overlap,watchBlocked,failedAttempts,fastCount,slowCount,adHits;
    String last="start";
    long now(){return SystemClock.now-ORIGIN-START;}
    @Override boolean alternate(){return !stock;}
    void start(Case input,String policy){
       Handler.reset();SystemClock.now=ORIGIN+START-AndroidCentralRoute.STARTUP_QUIET_MS;
       ProcessGattRegistrationGateV2.radioReset();
       enrolledRecovery.activate(new BleRouteEpoch(1,777),IphoneAcquisitionModeV2.EXPLICIT_BOOTSTRAP_SCAN);
       c=input;arm=policy;random=new Random(c.seed+87);enrollmentRandom.setSeed(c.seed);
       stock=Set.of("natro","preflight","skip").contains(arm);port=PORTS.contains(arm);
       // Change only the test copy's retry-budget comparison for external ports.
       AndroidCentralRoute.labBudget=port?64:AndroidCentralRoute.MAX_ATTEMPTS_PER_EPOCH;
       if(arm.equals("skip")||arm.equals("preflight")){
          boolean profileUp=c.systemUp;
          if(profileUp && (arm.equals("skip") || (owner!=null && state.isReady()))){skipped=true;return;}
       }
       startRequest=enrolledRequest(1);
       enrollmentRecord=enrolledRecord("12:34:56:78:9A:BC");
       enrolledRecovery.activate(startRequest.epoch,startRequest.acquisitionMode,()->true);
       if(arm.equals("entry_pause"))SystemClock.now+=5000;
       apply(AndroidCentralRoute.start(startRequest));
    }
    // Presence decisions use a resolved, connectable advertisement only.
    @Override long presencePlan(long original){
       if(clients==0&&Set.of("entry_scan","scan_first","scan_guard8","scan_steps8","scan_mixed").contains(arm))return 5000;
       if(stock||clients==0)return original;
       bypass=find==0;
       return bypass?1:find;
    }
    void scan(){
       scans++;
       if(!c.visible||c.absent)return;
       ScanAttempt s=activeScan;
       long t=Math.max(now(),c.opens)+c.advLag;
       if(!c.here(t))return;
       main.postDelayed(()->{
          if(!isCurrentScanAttempt(s)||ready>=0||halt)return;
          BluetoothDevice d=new BluetoothDevice();d.address=enrollmentRecord.leIdentityAddress;adHits++;
          handleScanResult(s,new ScanResult(d,SystemClock.elapsedRealtimeNanos(),true,null));
       },t-now());
    }
    void begin(BleRouteToken token){
       if(owner!=null||now()<lastClose+drain)overlap++;
       check(overlap==0 && !halt && ready<0,"new registration before teardown");
       passive=arm.equals("background")||(arm.equals("ble_keeper")&&(clients>=3||now()>=120000||firstLink>=0))
          ||(arm.equals("bg_after")&&clients>0)||(arm.startsWith("hybrid")&&clients%2==1);
       owner=new GattOwner(token);owner.gatt=null;
       owner.device.address=enrollmentRecord.leIdentityAddress;
       clients++;opened=now();connected=false;sawReply=false;last="pending";
       if(firstOpen<0)firstOpen=opened;
       acquireProcessGateAndConnect(owner,passive);
       check(owner.device.nativeCalls==1 && ProcessGattRegistrationGateV2.owns(owner),"sole owner");
       if(passive)backgroundClients++;
       directEnd=pendingHit=NEVER;
       if(c.noCallback && clients==1)return; // positive registration, dropped link callback
       if(passive){background(owner,opened);return;}
       if(opened<c.fast){directEnd=opened+(clients%2==1?295:681);reply(owner,directEnd,133);return;}
       long t=Math.max(opened,c.opens)+c.latency;
       boolean blocked=opened<c.lock || opened<nextAllowed;
       if(!blocked&&c.here(t)&&t<=opened+30000){
           pendingHit=directEnd=t;reply(owner,t,0);
       }else{
           directEnd=opened+30012+(c.id%16);reply(owner,directEnd,133);
       }
    }
    void background(GattOwner who,long earliest){
       if(!c.background||earliest>=NEVER||c.absent)return;
       long t=Math.max(Math.max(earliest,c.opens),Math.max(c.fast,Math.max(c.lock,nextAllowed)))+c.latency;
       if(!c.here(t))return;
       pendingHit=Math.min(pendingHit,t);reply(who,t,0);
    }
    void reply(GattOwner who,long t,int status){
       main.postDelayed(()->{
          if(who!=owner||who.closing||connected||halt){late++;return;}
          if(status==0&&now()<nextAllowed)return;
          sawReply=true;
          if(status==133){
             if(firstError<0)firstError=now();
             errors++; if(now()-opened<=20000)fastErrors++;
             int gap=c.postLock;
             if(c.suite.equals("once")&&errors>1)gap=0;
             if(c.postLock<0)gap=new Random(c.seed+811L*errors).nextInt(12001);
             nextAllowed=now()+gap;
             last=now()-opened>20000?"slow":"fast";
          } else {
             last="link";connected=true;
             if(firstLink<0)firstLink=now();
          }
          handleConnectionState(who.gatt,status,status==0?2:0,SystemClock.now);
          if(status==0){
             check(state.phase==AndroidCentralRoute.Phase.DISCOVERING,"connected stage");
             setup(who,c.setup);
          }
       },t-now());
    }
    boolean usable(GattOwner who){
       return who==owner&&!who.closing&&connected&&!halt&&ready<0;
    }
    void setup(GattOwner who,long duration){
       main.postDelayed(()->{
          if(!usable(who))return;
          if(!c.here(now())){
             last="dropped";apply(AndroidCentralRoute.linkLost(state,who.ownerToken,"left before subscriptions"));return;
          }
          GattResultV2 ok=GattResultV2.SUCCESS;
          apply(AndroidCentralRoute.servicesDiscovered(state,state.expected,
               new IphoneGattInventoryV2(true,true,true,true,true,true,true,true,true,false)));
          apply(AndroidCentralRoute.peerProof(state,state.expected,new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION,
               IphoneBleMode.ANDROID_CENTRAL,BlePeerRole.IPHONE_HELPER_PERIPHERAL,HELPER,true,true,true),ok));
          apply(AndroidCentralRoute.routeControlSubscribed(state,state.expected,ok));
          apply(AndroidCentralRoute.telemetrySubscribed(state,state.expected,ok));
          apply(AndroidCentralRoute.notificationSourceSubscribed(state,state.expected,ok));
          check(!state.isReady(),"one source is not enough");
          if(c.cccd&&!badDescriptor){
             badDescriptor=true;
             if(arm.equals("android_sync")||arm.equals("iphone_bridge")){
                halt=true;last="subscription_stalled";return;
             }
             if(arm.equals("shuangqiao")||arm.equals("ble_keeper")){
                last="setup_error";apply(AndroidCentralRoute.linkLost(state,who.ownerToken,"rebuild after descriptor"));return;
             }
             if(arm.equals("wear_bridge")){
                // Represent retry of discovery plus both writes on the same live client by its delay.
                main.postDelayed(()->finish(who),1000+c.setup);return;
             }
             apply(AndroidCentralRoute.dataSourceSubscribed(state,state.expected,GattResultV2.TRANSIENT_FAILURE));
             check(!state.isReady(),"must not report ready on rejection");
             return;
          }
          finish(who);
       },duration);
    }
    void finish(GattOwner who){
       check(usable(who)&&c.here(now()),"stale source");
       apply(AndroidCentralRoute.dataSourceSubscribed(state,state.expected,GattResultV2.SUCCESS));
       check(state.isReady(),"missing setup");
       var gate=new dezz.status.widget.phone.AncsReadinessGateV2();
       check(!gate.onRouteLifecycle(state.epoch,IphoneTransportLifecycle.READY),"route only");
       check(gate.onCoordinatorActive(true,state.epoch),"coordinator");
       ready=now()+START;last="ready";
       main.postDelayed(()->{
          if(c.here(now()) && who==owner && !who.closing && state.isReady()){
             packet(c.id);delivered=now()+START;
          }
       },1000);
    }
    long watchdog(){
       if(passive)return arm.startsWith("hybrid")?1000L*Integer.parseInt(arm.substring(6)):0;
       return switch(arm){
          case "shuangqiao","wear_bridge","cutoff15" -> 15000;
          case "android_sync","iphone_bridge","ble_keeper","nordic_stop","nordic_scan" -> 0;
          default -> 32000;
       };
    }
    void expire(GattOwner who){
       if(owner!=who||who.closing||connected||halt)return;
       // The positive API-28 fixture client id is checked only at expiry. Never fabricate
       // permission to close a caller whose registration is unknown.
       if(who.gatt.mClientIf<=0){watchBlocked++;return;}
       who.registrationProven=true;
       deadlines++;
       if(directEnd<NEVER && (c.suite.equals("cancel_busy")
          || (c.postLock<0 && (c.id/10)%2==0)))nextAllowed=directEnd;
       if(pendingHit<NEVER)cancelledGood++;
       else if(directEnd<NEVER)cancelled133++;
       last=passive?"passive_end":"silent";
       apply(AndroidCentralRoute.linkLost(state,who.ownerToken,"registered deadline"));
    }
    void plan(){
       failedAttempts++;wait=find=0;
       boolean fast=last.equals("fast"), slow=last.equals("slow")||last.equals("silent");
       if(fast)fastCount++;else fastCount=0;
       if(slow)slowCount++;else slowCount=0;
       if(port){
          switch(arm){
            case "android_sync" -> wait=4000;
            case "iphone_bridge" -> wait=180000;
            case "shuangqiao" -> {
               int n=failedAttempts;
               wait=n<=10?2000:n<=16?(long)((1000L<<(n-11))*(1+0.2*random.nextDouble())):n<24?60000:15000;
            }
            case "wear_bridge" -> {
               if(failedAttempts>8)halt=true;
               wait=Math.min(60000,1000L<<Math.min(6,failedAttempts-1));
            }
            case "ble_keeper" -> wait=(long)(Math.min(60000,1000L<<Math.min(6,failedAttempts-1))*(0.8+0.4*random.nextDouble()));
          }
          // Port interval runs from disconnect. The registration fence always wins.
          wait=Math.max(0,wait-drain);return;
       }
       if(arm.startsWith("hybrid")||arm.equals("bg_after")||arm.equals("background"))return;
       if(slow||fast){
          if(arm.equals("mixed")||arm.equals("scan_mixed")){
             wait=Math.max(0,(failedAttempts==1?5000:12000)-drain);return;
          }
          if(Set.of("steps8","scan_guard8","scan_steps8").contains(arm)){
             long gap=8000L;
             if(!arm.equals("scan_guard8"))gap+=4000L*Math.min(2,failedAttempts-1);
             wait=Math.max(0,gap-drain);return;
          }
          if(Set.of("guard5","guard8","guard_step","entry_scan","entry_pause").contains(arm)){
             long gap=arm.equals("guard8")?8000:5000;
             if(arm.equals("guard_step")&&slowCount>1)gap=slowCount==2?8000:12000;
             wait=Math.max(0,gap-drain);return;
          }
          if(arm.equals("scan_first")){if(slow)find=3000;else wait=300;return;}
       }
       if(fast){
          wait=300;
          if(fastCount>=4&&!arm.equals("adaptive"))halt=true;
          if(arm.equals("adaptive")&&fastCount>=2)wait=1000L<<Math.min(3,fastCount-2);
          return;
       }
       if(!slow)return;
       switch(arm){
          case "nordic_stop" -> halt=true;
          case "nordic_scan" -> find=60000;
          case "pause3" -> wait=3000;
          case "scan3" -> find=3000;
          case "scan5" -> find=5000;
          case "scan8" -> find=8000;
          case "scan15" -> find=15000;
          case "scan30" -> find=30000;
          case "scan5cap" -> find=clients<4?5000:60000;
          case "adaptive" -> find=3000L<<Math.min(3,slowCount-1);
          case "single32" -> wait=jitterRetryDelay(AndroidCentralRoute.retryDelayMillis(failedAttempts));
          case "direct","cutoff15" -> {}
          default -> throw new AssertionError(arm);
       }
    }
    @Override void execute(BleRouteEffect e){
       if(halt)return;
       if(!stock){
          if(e.type==BleRouteEffect.Type.ARM_RETRY&&state.phase!=AndroidCentralRoute.Phase.STARTUP_QUIET){
             check(owner==null,"retained owner");plan();
             if(!halt)armRouteTimer(e.token,wait);
             return;
          }
          if(state.phase==AndroidCentralRoute.Phase.WAIT_ENROLLED_PRESENCE){
             if(bypass&&e.type==BleRouteEffect.Type.START_SCAN)return;
             if(e.type==BleRouteEffect.Type.ARM_DEADLINE){
                if(bypass){
                   bypass=false;apply(AndroidCentralRoute.deadline(state,e.token));return;
                }
                if(arm.equals("nordic_scan"))return; // idealized wait for usable ad, no blind fallback
             }
          }
          if(e.type==BleRouteEffect.Type.ARM_DEADLINE&&state.phase==AndroidCentralRoute.Phase.CONNECTING){
             GattOwner who=owner;
             long delay=watchdog();if(delay>0)main.postDelayed(()->expire(who),delay);
             return;
          }
       } else if(e.type==BleRouteEffect.Type.ARM_RETRY&&state.phase!=AndroidCentralRoute.Phase.STARTUP_QUIET){
           armRouteTimer(e.token,jitterRetryDelay(e.delayMillis));return;
       }
       super.execute(e);
       switch(e.type){
         case CONNECT_SELECTED_BOND,CONNECT_GATT -> begin(e.token);
         case REASSERT_SAME_GATT -> {
            check(stock&&owner!=null&&!owner.closing,"unexpected reassert");
            bg++;if(!sawReply)queued++;
            // Model a controller that queues behind an outstanding direct connect.
            if(c.suite.equals("active_bg"))background(owner,now());
            else background(owner,Math.max(now(),directEnd));
         }
         case SUBSCRIBE_ANCS_DATA_SOURCE -> {
            if(++descriptors>1&&badDescriptor&&!port){
               GattOwner who=owner;
               main.postDelayed(()->{if(usable(who))finish(who);},180);
            }
         }
         case START_SCAN -> scan();
         case CLOSE_GATT -> {
            if(owner==null)break;
            GattOwner who=owner;
            check(!who.closing&&ProcessGattRegistrationGateV2.owns(who),"close foreign");
            closes++;lastClose=now();if(firstClose<0)firstClose=now();
            drain=who.connected?200:c.drain;
            who.closing=true;
            main.postDelayed(()->{
               check(owner==who&&ProcessGattRegistrationGateV2.owns(who),"invalid release");
               who.gatt.close();owner=null;ProcessGattRegistrationGateV2.release(who);maybeCompleteTeardown();
            },drain);
         }
         default -> {}
       }
    }
    long delivered=-1;
    // Inject after READY. Model packets, not UIApplication, radio or Android UI.
    void packet(int id){
       byte[] src={0,0,4,1,(byte)(id&255),(byte)(id>>8),0,0};
       var e=dezz.status.widget.phone.AncsProtocol.parseEvent(src);
       check(e!=null && e.uid==id,"bad event");
       byte[] cp=dezz.status.widget.phone.AncsProtocol.notificationAttributeRequest(e.uid,true);
       check(cp.length>5&&cp[0]==0&&cp[1]==src[4]&&cp[2]==src[5],"control point");
       var out=new java.io.ByteArrayOutputStream();out.write(cp,0,5);
       for(int a:new int[]{0,1,2,3,5}){
          String value=switch(a){case 0->"io.natro.test";case 1->"Lab";case 3->"Тест";case 5->"20261212T150000";default->"";};
          byte[] bytes=value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
          out.write(a);out.write(bytes.length);out.write(0);out.write(bytes,0,bytes.length);
       }
       byte[] data=out.toByteArray();int cut=1+id%(data.length-1);
       var parser=new dezz.status.widget.phone.AncsProtocol.AttributeAccumulator(e.uid,true);
       check(parser.append(Arrays.copyOfRange(data,0,cut))&&parser.complete()==null,"early fragment");
       check(parser.append(Arrays.copyOfRange(data,cut,data.length)),"append");
       var reply=parser.complete();
       check(reply!=null&&reply.uid==id&&reply.message.equals("Тест")&&reply.appIdentifier.equals("io.natro.test"),"payload");
    }
    String result(){
       Handler.advance(ORIGIN+150000);
       String prefix=String.join(",",c.suite,arm,""+c.id,c.group,""+ready,""+errors,""+fastErrors,
             ""+clients,""+bg,""+backgroundClients,""+scans,""+deadlines,""+cancelledGood,""+cancelled133,
             ""+firstOpen,""+firstLink,""+firstError,""+firstClose,""+queued,""+adHits,""+closes,""+late);
       boolean before=ready>=0;
       if(!skipped&&!halt)check(before==state.isReady(),"route/gate consistency");
       Handler.advance(ORIGIN+300000);
       if(ready>=0)check(state.isReady()&&!c.absent&&descriptors>0&&!skipped,"bad ready");
       if(!skipped)check(firstOpen==0||Set.of("entry_scan","entry_pause","scan_first","scan_guard8","scan_steps8","scan_mixed").contains(arm),"start not shared");
       if(arm.equals("adaptive")||arm.startsWith("guard")||arm.endsWith("8")&&!Set.of("scan8","hybrid8").contains(arm))check(bg==0&&clients<=6&&cancelledGood==0&&cancelled133==0,"candidate");
       return prefix+","+ready+","+errors+","+clients+","+last+","+overlap+","+delivered;
    }
 }
 static void run(String suite,int n,java.io.PrintWriter inputs){
    for(int i=0;i<n;i++){
       Case c=new Case(i,suite);inputs.println(c.input());
       for(String a:ARMS){
          Rig r=new Rig();
          try { r.start(c,a);System.out.println(r.result()); }
          catch(Throwable error){System.err.println(a+" "+c.input()+" last="+r.last+" state="+
             (r.state==null?"null":r.state.phase)+" t="+r.now()+" attempts="+r.clients);throw error;}
       }
    }
 }
 public static void main(String[] args)throws Exception{
    for(String a:List.of("adaptive","guard8","steps8","scan_steps8","mixed","scan_mixed")){
        Rig r=new Rig();r.start(new Case(6,"main"),a);Handler.advance(ORIGIN+20000);
        r.owner.gatt.mClientIf=0;
        Handler.advance(ORIGIN+180000);
        check(r.clients==1 && r.watchBlocked==1 && r.closes==0 && r.ready<0,"unproven registration");
    }
    try(var inputs=new java.io.PrintWriter(args[0]+"/cases.csv")){
       inputs.println("suite,id,group,seed,opens,until,fast_until,frozen_until,latency,adv_latency,setup,visible,background,system_up,silent,descriptor,post_lock");
       System.out.println("suite,policy,id,group,ready150,e133,fast,clients,reassert,passive,scans,expired,cut_success,cut_error,first_open,first_link,first_error,first_close,queued,adv,closes,stale,ready300,errors300,clients300,terminal,overlap,packet300");
       int n=args.length>1?Integer.parseInt(args[1]):1000;
       for(String suite:List.of("main","repeat","no_adv","all_adv","gap","active_bg","no_bg","long_tail","holdout","gap7","cancel_busy","early","gap10","once","variable","verification"))
          run(suite,n,inputs);
    }
 }
