"""Execute the production one-shot policy with current network and clock boundaries."""
from pathlib import Path
import subprocess,tempfile,unittest
ROOT=Path(__file__).resolve().parents[2]
class MusicColdStartGrace(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.tmp=tempfile.TemporaryDirectory();cls.p=Path(cls.tmp.name)
  sources={
   'android/os/SystemClock.java':'package android.os; public class SystemClock {public static long now;public static long elapsedRealtime(){return now;}}',
   'android/content/Context.java':'''package android.content; public class Context {public static final String CONNECTIVITY_SERVICE="connectivity";public Object service;public boolean fail;public long advance;public Context getApplicationContext(){return this;} public Object getSystemService(String key){if(fail)throw new SecurityException();android.os.SystemClock.now+=advance;return service;}}''',
   'android/net/Network.java':'package android.net;public class Network {}',
   'android/net/NetworkCapabilities.java':'''package android.net; public class NetworkCapabilities {public static final int NET_CAPABILITY_INTERNET=1,NET_CAPABILITY_VALIDATED=2,NET_CAPABILITY_CAPTIVE_PORTAL=4; public int flags=3;public boolean hasCapability(int c){return (flags&c)!=0;}}''',
   'android/net/ConnectivityManager.java':'''package android.net;public class ConnectivityManager {public Network active=new Network();public NetworkCapabilities caps=new NetworkCapabilities();public Network getActiveNetwork(){return active;}public NetworkCapabilities getNetworkCapabilities(Network n){return caps;}}''',
   'ru/natro/music/NativeWaveDiagnostics.java':'''package ru.natro.music;class NativeWaveDiagnostics {static String reason;static void onCreationDelay(String r,long a,long b){reason=r;}}''',
   'ru/natro/music/Replay.java':'''package ru.natro.music;import android.content.Context;import android.net.*;import android.os.SystemClock;public class Replay {
    static void eq(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){String test=args[0];Context c=new Context();ConnectivityManager cm=new ConnectivityManager();c.service=cm;SystemClock.now=20000;
     if(test.equals("no_arm")){eq(ColdStartWaveGrace.delay(5000),5000);return;}
     if(test.equals("warm"))SystemClock.now=120001;
     ColdStartWaveGrace.arm(c,!test.equals("manual"),SystemClock.now+15000);
     if(test.equals("expired"))SystemClock.now+=15000;
     if(test.equals("backward"))SystemClock.now--;
     if(test.equals("late"))SystemClock.now+=8000;
     if(test.equals("too_late"))SystemClock.now+=14999;
     if(test.equals("unvalidated"))cm.caps.flags=1;
     if(test.equals("no_internet"))cm.caps.flags=2;
     if(test.equals("captive"))cm.caps.flags=7;
     if(test.equals("lost_network"))cm.active=null;
     if(test.equals("unknown_network"))cm.caps=null;
     if(test.equals("denied"))c.fail=true;
     if(test.equals("slow_network"))c.advance=14000;
     if(test.equals("disarm"))ColdStartWaveGrace.arm(c,false,SystemClock.now+15000);
     long nativeDelay=test.equals("different")?1000:test.equals("negative")?-1:5000;
     long expected=test.equals("normal")||test.equals("duplicate")?10000:test.equals("late")?7000:nativeDelay;
     if(test.equals("duplicate"))ColdStartWaveGrace.arm(c,true,SystemClock.now+50000);
     eq(ColdStartWaveGrace.delay(nativeDelay),expected);if(test.equals("manual"))return;
     cm.caps=new NetworkCapabilities();cm.active=new Network();c.fail=false;
     ColdStartWaveGrace.arm(c,true,SystemClock.now+20000);eq(ColdStartWaveGrace.delay(nativeDelay),nativeDelay);
    }}'''
  }
  sources['ru/natro/music/ColdStartWaveGrace.java']=(ROOT/'music-mod/src/main/java/ru/natro/music/ColdStartWaveGrace.java').read_text()
  for n,s in sources.items():p=cls.p/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(s)
  result=subprocess.run(['java','com.sun.tools.javac.Main','-d',str(cls.p),*[str(cls.p/n) for n in sources]],capture_output=True,text=True)
  if result.returncode:raise AssertionError(result.stderr)
 @classmethod
 def tearDownClass(cls):cls.tmp.cleanup()
 def test_policy_boundaries(self):
  for case in ['normal','duplicate','manual','warm','expired','backward','late','too_late','unvalidated','no_internet','captive','lost_network','unknown_network','denied','slow_network','disarm','different','negative','no_arm']:
   with self.subTest(case=case):subprocess.run(['java','-cp',str(self.p),'ru.natro.music.Replay',case],check=True,capture_output=True)
