// SPDX-License-Identifier: GPL-3.0-or-later
// Synthetic delayed replies only. An accepted connection is not an ANCS delivery.
package dezz.status.widget.phone.transport.v2;
import static dezz.status.widget.phone.transport.v2.AndroidCentralRoute.*;
public class Paired {
 static State start() {
  var s=AndroidCentralRoute.start(new IphoneTransportStartRequest(new BleRouteEpoch(7L,1L),"02:00:00:00:00:01","helper-installation-7",true,0L,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)).state;
  return startupQuietElapsed(s,s.expected,true).state;
 }
 static class Replay {
  State s=start();
  BleRouteToken orig=s.expected;
  AncsConnectionAttemptV2 a=new AncsConnectionAttemptV2();
  Replay(int reasserts) {
   a.started(orig,0,false);a.returned(true,5);
   for(int i=0;i<reasserts;i++){
    s=registeredSilentConnection(s,s.expected,i).state;
    assert s.phase==Phase.WAIT_SYSTEM_CONNECTION;
    s=systemConnectionRecoveryElapsed(s,s.expected).state;
    assert s.phase==Phase.CONNECTING;
    a.started(s.expected,i==0?3058:20338,true);a.returned(true);
   }
   s=registeredSilentConnection(s,s.expected,reasserts).state;
   assert s.phase==Phase.WAIT_SYSTEM_CONNECTION;
  }
 }
 public static void main(String[] args){
  for (int n=0;n<=2;n++){
   var q=new Replay(n);q.a.noteConnectionReceipt();
   boolean queued=q.a.firstResponseQueued();
   System.out.println("received, not handled, prior reasserts="+n+" queued="+queued);
   if(n==1 && !queued){
    var issue=systemConnectionRecoveryElapsed(q.s,q.s.expected);
    assert issue.accepted;
    q.a.started(issue.state.expected,20338,true);q.a.returned(true);
    q.a.callback(133,20337,20339);
    assert q.a.callbackPredatesAttempt(20337);
    System.out.println("first callback received at 20337, third call at 20338, 133 ignored as predating latest call");
   }
  }
  int b=0,modified=0,noReply=0,noHold=0,stale=0;
  for(int t:new int[]{30005,30011,30011,15000,28999,32000}){
   var q=new Replay(2);
   q.a.callback(133,t,t+4);
   var normal=registeredConnectionError133(q.s,q.orig,q.a.reassertCallsFor(q.s.expected));
   assert normal.accepted && normal.state.phase==Phase.RETRY_DRAINING;
   var wrong=new BleRouteToken(q.orig.mode, new BleRouteEpoch(12L,2L), q.orig.ownerId, q.orig.operationId);
   boolean hold=q.a.firstResponseIsSlow133() && q.a.reassertCallsFor(q.s.expected)>=2;
   if (!hold){noHold++;continue;}
   for(int delta:new int[]{1,250,500,1200,2000,10000,0}) {
    if(connected(normal.state,q.orig,true).accepted)b++;
    if(!connected(q.s,wrong,true).accepted)stale++;
    var branch=(delta>0 && t+delta<32000)?connected(q.s,q.orig,true):normal;
    if(branch.state.phase==Phase.DISCOVERING){modified++;assert branch.state.activeOwnerId==q.orig.ownerId;}
    else {assert branch.state.phase==Phase.RETRY_DRAINING;noReply++;}
   }
  }
  System.out.println("conditional branch only, synthetic fixed callback times baseline="+b+" proposed_discovery="+modified+" drain="+noReply+" no_hold="+noHold+" stale_rejected="+stale);
  assert b==0&&modified==12&&noReply==9&&noHold==3&&stale==21;
 }
}
