package ru.natro.navigation;
import java.lang.management.*;
/** Confirms this JVM exposes real nonnegative counters for the actual worker. */
public final class CounterCapabilityProbe {
 public static void main(String[]args)throws Exception{
  ObserverBench r=new ObserverBench("group8");r.one();
  ThreadMXBean bean=ManagementFactory.getThreadMXBean();
  com.sun.management.ThreadMXBean alloc=(com.sun.management.ThreadMXBean)bean;
  long id=ObserverBench.workerId();
  PrimaryTurnReplay.check(bean.isThreadCpuTimeSupported()&&bean.isThreadCpuTimeEnabled(),"CPU counters available");
  PrimaryTurnReplay.check(alloc.isThreadAllocatedMemorySupported()&&alloc.isThreadAllocatedMemoryEnabled(),"allocation counters available");
  long c=bean.getThreadCpuTime(id),a=alloc.getThreadAllocatedBytes(id);
  PrimaryTurnReplay.check(id>0&&c>=0&&a>=0,"worker counters nonnegative");
  r.one();long dc=bean.getThreadCpuTime(id)-c,da=alloc.getThreadAllocatedBytes(id)-a;
  PrimaryTurnReplay.check(dc>0&&da>0,"actual worker advances both counters");
  System.out.println("{\"cpuSupported\":true,\"cpuEnabled\":true,\"allocationSupported\":true,\"allocationEnabled\":true,\"workerPresent\":true,\"countersNonnegative\":true,\"cpuDeltaPositive\":true,\"allocationDeltaPositive\":true}");
 }
}
