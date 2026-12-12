 // Isolate the pre-open intervention. All wait times are measured from PACKAGE_REPLACED.
 static void runOwner(String[] p,String world){
    int i=Integer.parseInt(p[0]);String profile=p[1],key=p[2];
    boolean scan=key.startsWith("scan");
    String policy=key;
    if(key.startsWith("scan_"))key=key.substring(5);
    boolean match=p[3].equals("101")&&p[4].equals("101");
    boolean own=p[7].equals("1"),wrong=p[8].equals("1")||p[9].equals("1");
    Case c=new Case(i,"main");
    int lock=c.lock;
    long gone=Integer.parseInt(p[10]); // 300000 means still visible at the action boundary
    if(gone==300000)gone=START+(lock>0?Math.max(1,lock-1000):500+(i*617)%8000);
    long elapsed=0;
    boolean responsible=profile.equals("old_visible") && lock>0;
    int completion=world.equals("lag")?6000:2000;
    // Keep an identical launch-time control, even on a failed second check.
    if(key.equals("wait")||key.equals("scan_wait")){
       if(match && gone>START){
          long clear=((gone+249)/250)*250;
          elapsed=Math.min(5000,clear+1000-START);
       }
    }else if(key.equals("delay")&&match || key.equals("twice")&&match ||
             key.equals("atomic")&&match || key.equals("slot")||key.equals("package")&&p[6].equals("1")){
        elapsed=1500; // 10.5s + 2s settle minus shared 11s gate, including misses
    }
    boolean coupled=own && responsible && !world.equals("independent");
    if(coupled)c.lock=Math.min(lock,(int)(10500+completion-START));
    Rig r=new Rig();r.offset=elapsed;r.start(c,scan?"scan_mixed":"natro");
    String result=r.result();
    check(!wrong||!Set.of("stock","delay","wait","scan","scan_wait","atomic").contains(key),"ownership");
    check(r.clients<=6 && r.overlap==0,"multiple new owners");
    System.out.println(world+","+policy+","+profile+","+(own?1:0)+","+(wrong?1:0)+","+elapsed+","+lock+","+c.lock+","+result);
 }
 public static void main(String[] args)throws Exception{
    List<String> rows=java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[0],"registry.csv"));
    check(rows.size()==12001,"expected one thousand paired cases");
    System.out.println("world,method,profile,removed_old,wrong,extra_ms,original_lock,lock,"+
         "suite,policy,id,group,ready150,e133,fast,clients,reassert,passive,scans,expired,cut_success,cut_error,first_open,first_link,first_error,first_close,queued,adv,closes,stale,ready300,errors300,clients300,terminal,overlap,packet300");
    for(String w:List.of("independent","coupled","lag","all_old")){
       if(w.equals("all_old"))rows=java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[0],"ceiling.csv"));
       for(String line:rows.subList(1,rows.size()))runOwner(line.split(","),w);
    }
 }
