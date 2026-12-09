package dezz.status.widget.diagnostics;
import android.app.Application;
import android.content.Context;
import org.junit.Test;
import org.junit.Before;
import java.lang.reflect.Field;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=28,application=Application.class)
public class MusicWaveExportTest {
 @Before public void isolateNativeObserverEvidence()throws Exception {
  // Do not rely on Robolectric sandbox reuse/order. Fence old readers but never
  // rewind their generation; production history intentionally survives opt-out.
  MusicWaveDiagnostics.disabled();
  synchronized(MusicWaveDiagnostics.class){
   Class<?> evidence=Class.forName(MusicWaveDiagnostics.class.getName()+"$Evidence");
   Field empty=evidence.getDeclaredField("EMPTY");empty.setAccessible(true);
   for(String name:new String[]{"creation","applied"}){
    Field field=MusicWaveDiagnostics.class.getDeclaredField(name);field.setAccessible(true);field.set(null,empty.get(null));
   }
   for(String name:new String[]{"lastNativeElapsed","rateWindow","ratePid"}){
    Field field=MusicWaveDiagnostics.class.getDeclaredField(name);field.setAccessible(true);field.setLong(null,-1);
   }
   Field count=MusicWaveDiagnostics.class.getDeclaredField("rateCount");count.setAccessible(true);count.setInt(null,0);
   Field seen=MusicWaveDiagnostics.class.getDeclaredField("seen");seen.setAccessible(true);
   ((java.util.Set<?>)seen.get(null)).clear();
   Field provenance=MusicWaveDiagnostics.class.getDeclaredField("provenance");provenance.setAccessible(true);
   Object observation=provenance.get(null);
   for(String name:new String[]{"latestPid","latestElapsed","latestReceived"}){
    Field field=MusicWaveProvenance.class.getDeclaredField(name);field.setAccessible(true);field.setLong(observation,-1);
   }
   Field conflict=MusicWaveProvenance.class.getDeclaredField("pidConflict");conflict.setAccessible(true);conflict.setBoolean(observation,false);
  }
 }
 @Test public void queueProvenanceSurvivesNewerPidAndOutOfOrderReplayInExport()throws Exception {
  Context context=RuntimeEnvironment.getApplication();DiagnosticJournal.initialize(context,true);
  try {
   org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(110000));
   long now=android.os.SystemClock.elapsedRealtime(), generation=MusicWaveDiagnostics.captureGeneration();
   assertTrue(MusicWaveDiagnostics.captureLine("NatroMusicWave: v=1 pid=8101 elapsed="+(now-3000)
       +" seq=1 event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=OFFLINE",generation));
   assertTrue(MusicWaveDiagnostics.captureLine("NatroMusicWave: v=1 pid=8102 elapsed="+(now-1000)
       +" seq=1 event=NATIVE_SERVICE_AVAILABILITY reason=FULL",generation));
   assertTrue(MusicWaveDiagnostics.captureLine("NatroMusicWave: v=1 pid=8101 elapsed="+(now-2000)
       +" seq=2 event=NATIVE_SERVICE_AVAILABILITY reason=FULL",generation));
   assertTrue(DiagnosticJournal.awaitPendingWrites());
   try(ZipFile zip=new ZipFile(DiagnosticBundle.create(context))){
    String manifest=new String(zip.getInputStream(zip.getEntry("manifest.json")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(manifest.contains("last_applied_queue_mode=OFFLINE"));
    assertTrue(manifest.contains("latest_observed_native_pid=8102"));
    assertTrue(manifest.contains("last_applied_process_relation=different_last_observed_pid"));
    assertTrue(manifest.contains("last_applied_newer_native_event_ms=2000"));
    assertTrue(manifest.contains("current_playback_queue_mode=UNKNOWN"));
   }
  }finally{DiagnosticJournal.setEnabled(context,false);}
 }
 @Test public void appliedModeAndTypedCreationSurviveLaterUnclassifiedLogInSummary()throws Exception {
  Context context=RuntimeEnvironment.getApplication();DiagnosticJournal.initialize(context,true);
  try {
   org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(110000));
   long generation=MusicWaveDiagnostics.captureGeneration();
   String[] events={"ONLINE_CREATION_RESULT reason=QUEUE_RESULT queue_mode=ONLINE",
      "QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode=ONLINE",
      "ONLINE_CREATION_RETURNED reason=NATIVE_RESULT_UNCLASSIFIED"};
   for(int i=0;i<events.length;i++)assertTrue(MusicWaveDiagnostics.captureLine(
       "NatroMusicWave: v=1 pid=9036 elapsed="+(100000+i*1000)+" seq="+(i+1)+" event="+events[i],generation));
   assertTrue(DiagnosticJournal.awaitPendingWrites());
   try(ZipFile zip=new ZipFile(DiagnosticBundle.create(context))){
    String manifest=new String(zip.getInputStream(zip.getEntry("manifest.json")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(manifest.contains("last_creation_result=QUEUE_RESULT"));
    assertTrue(manifest.contains("last_applied_queue_mode=ONLINE"));
    assertTrue(manifest.contains("last_applied_pid=9036"));
    assertTrue(manifest.contains("applied_queue_is_not_current_playback=true"));
    String observations=new String(zip.getInputStream(zip.getEntry("observations.txt")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(observations.contains("STATE music-wave-creation"));
    assertTrue(observations.contains("STATE music-wave-applied"));
    for(String event:events)assertTrue(observations.contains(event));
   }
  }finally{DiagnosticJournal.setEnabled(context,false);}
 }
 @Test public void creationFailureAndRaceEvidenceSurviveExportWithoutOnlineClaim()throws Exception {
  Context context=RuntimeEnvironment.getApplication();DiagnosticJournal.initialize(context,true);
  try {
   long generation=MusicWaveDiagnostics.captureGeneration();
   String[] events={"NATIVE_SERVICE_AVAILABILITY reason=FULL",
      "ONLINE_CREATION_RESULT reason=FAILURE_RESULT",
      "ONLINE_CREATION_RETURNED reason=NATIVE_RESULT_UNCLASSIFIED",
      "OFFLINE_CREATION_SELECTED reason=OFFLINE_WON_RACE"};
   for(int i=0;i<events.length;i++)assertTrue(MusicWaveDiagnostics.captureLine(
       "NatroMusicWave: v=1 pid=9032 elapsed="+(20000+i*1000)+" seq="+(i+1)
       +" event="+events[i]+" source_dropped=0",generation));
   assertTrue(DiagnosticJournal.awaitPendingWrites());
   try(ZipFile zip=new ZipFile(DiagnosticBundle.create(context))){
    String log=new String(zip.getInputStream(zip.getEntry("journal.log")).readAllBytes(),StandardCharsets.UTF_8);
    for(String event:events)assertTrue(log.contains(event));
    String manifest=new String(zip.getInputStream(zip.getEntry("manifest.json")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(manifest.contains("creation_result_is_not_playback=true"));
   }
  }finally{DiagnosticJournal.setEnabled(context,false);}
 }
 @Test public void bufferedBootHistoryUsesSourceTimeInsteadOfArrivalTime()throws Exception {
  Context context=RuntimeEnvironment.getApplication();DiagnosticJournal.initialize(context,true);
  try {
   long generation=MusicWaveDiagnostics.captureGeneration();
   for(int i=0;i<40;i++)assertTrue(MusicWaveDiagnostics.captureLine(
       "NatroMusicWave: v=1 pid=6003 elapsed="+(10000+i*1000)+" seq="+(100+i)
       +" event=OFFLINEWAVE_START reason=Prolongation",generation));
   assertTrue(MusicWaveDiagnostics.captureLine("NatroMusicWave: v=1 pid=6003 elapsed=51000 seq=140 event=ONLINE_RESULT_SELECTED reason=ONLINE_PROLONGATION_COMPLETED error_kind=UNKNOWN",generation));
   assertTrue(DiagnosticJournal.awaitPendingWrites());
   try(ZipFile zip=new ZipFile(DiagnosticBundle.create(context))){
    String log=new String(zip.getInputStream(zip.getEntry("journal.log")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(log.contains("seq=139"));assertTrue(log.contains("seq=140"));
   }
  }finally{DiagnosticJournal.setEnabled(context,false);}
 }
 @Test public void nativeEventReachesExportedJournalAndObserverManifest()throws Exception {
  Context context=RuntimeEnvironment.getApplication();
  DiagnosticJournal.initialize(context,true);
  try {
   String event="NatroMusicWave: v=1 pid=5003 elapsed=21940 seq=9 wall=1794494802416 event=OFFLINEWAVE_START reason=Prolongation";
   long generation=MusicWaveDiagnostics.captureGeneration();
   assertTrue(MusicWaveDiagnostics.captureLine(event,generation));
   assertFalse(MusicWaveDiagnostics.captureLine(event,generation));
   assertTrue(MusicWaveDiagnostics.captureLine("NatroMusicWave: v=1 pid=5003 elapsed=23940 seq=10 event=ONLINE_RESULT_SELECTED reason=ONLINE_PROLONGATION_COMPLETED error_kind=UNKNOWN",generation));
   assertTrue(DiagnosticJournal.awaitPendingWrites());
   File result=DiagnosticBundle.create(context);assertNotNull(result);
   try(ZipFile zip=new ZipFile(result)){
    String log=new String(zip.getInputStream(zip.getEntry("journal.log")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(log.contains("OFFLINEWAVE_START reason=Prolongation"));
    assertTrue(log.contains("wall=1794494802416"));
    assertTrue(log.contains("ONLINE_RESULT_SELECTED"));
    String manifest=new String(zip.getInputStream(zip.getEntry("manifest.json")).readAllBytes(),StandardCharsets.UTF_8);
    assertTrue(manifest.contains("music_wave_observer"));
   }
   MusicWaveDiagnostics.disabled();
   assertFalse(MusicWaveDiagnostics.captureLine(event.replace("seq=9","seq=11"),generation));
  }finally{DiagnosticJournal.setEnabled(context,false);}
 }
}
