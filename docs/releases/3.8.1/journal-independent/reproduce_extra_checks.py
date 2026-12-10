"""Independent review-only checks; executes current journal with existing Android seam stubs."""
from pathlib import Path
import argparse
import json
import subprocess
import sys
import tempfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', type=Path, default=Path(__file__).resolve().parents[4])
parser.add_argument('--output', type=Path, help='Create a new result JSON; existing receipts are never overwritten.')
args = parser.parse_args()
ROOT = args.repo.resolve()
sys.path.insert(0, str(ROOT))
from tools.tests import test_journal_retention as author

EXTRA = r'''
 static void independentQueuePressure()throws Exception{
  start();check(DiagnosticJournal.awaitPendingWrites(),"initial queue drain");
  synchronized(field("DISK_LOCK")){
   info(0,1000);info(0,1001);
   for(int i=0;i<600;i++)DiagnosticJournal.info("review-noise","ordinary="+i);
   DiagnosticJournal.warn("lifecycle",receipt(0));
   check(counter("ordinary_dropped")>0,"ordinary saturation exercised");
   check(counter("critical_dropped")==0,"critical reserve unaffected");
  }
  check(DiagnosticJournal.awaitPendingWrites(),"pressure queue drained");
  String out=journal();
  check(repeats(out)==1,"one suppressed receipt accounted once");
  check(out.contains("diagnostic_queue_dropped_total="),"writer loss remains visible");
  check(out.contains("\tWARN\tlifecycle\t"+"session="),"warning retained at original severity");
  check(out.indexOf("family=traffic_light")<out.lastIndexOf("\tWARN\tlifecycle\t"),"summary before severity boundary");
  check(counter("receipt_pending")==0&&counter("receipt_aggregated")==1,"aggregate state consistent");
 }
 static void independentAncsOperationRetention()throws Exception{
  start();
  for(int i=0;i<3;i++)DiagnosticJournal.info("ancs-lifecycle","event=route_ready phase=READY review_marker="+i);
  check(DiagnosticJournal.awaitPendingWrites(),"ANCS records drained");
  for(int batch=0;batch<30;batch++){
   for(int i=0;i<20;i++)DiagnosticJournal.info("review-noise","routine "+"short ".repeat(650));
   check(DiagnosticJournal.awaitPendingWrites(),"noise drained");
  }
  Path path=context.getFilesDir().toPath().resolve("diagnostics/operations.log");
  String operations=Files.readString(path);
  check(!journal().contains("review_marker="),"main log really rotated");
  check(count(operations,"event=route_ready")==3,"all repeated ANCS transitions remain in protected operations");
  check(counter("receipt_observed")==0,"ANCS not aggregated as routine receipt");
  check(counter("ordinary_dropped")==0&&counter("critical_dropped")==0,"test no queue loss");
  DiagnosticJournal.clear();check(DiagnosticJournal.awaitPendingWrites(),"clear drained");
  check(!Files.readString(path).contains("review_marker="),"ANCS protected log obeys clear");
 }
'''

assert author.HARNESS.count(' public static void main(String[] args)throws Exception{') == 1
author.ROOT = ROOT
# This reproduction uses the requested checkout, not an inherited baseline override.
import os
os.environ['NATRO_JOURNAL_SOURCE_ROOT'] = str(ROOT)
author.HARNESS = author.HARNESS.replace(' public static void main(String[] args)throws Exception{',
                                      EXTRA + '\n public static void main(String[] args)throws Exception{')
cases = []
author.JournalRetentionTest.setUpClass()
try:
    for name in ('independentQueuePressure', 'independentAncsOperationRetention'):
        with tempfile.TemporaryDirectory(prefix='natro-independent-retention-') as directory:
            result = subprocess.run(['java', '-cp', str(author.JournalRetentionTest.root),
                                     'dezz.status.widget.diagnostics.RetentionReplay', name, directory],
                                    capture_output=True, text=True, timeout=25)
            cases.append(dict(case=name, exitCode=result.returncode, stdout=result.stdout, stderr=result.stderr))
finally:
    author.JournalRetentionTest.tearDownClass()
report = {'pass': all(item['exitCode']==0 for item in cases), 'cases': cases,
          'limits': 'Independent JVM execution of actual journal/queue/files; existing Android platform seams, not Robolectric or vehicle proof.'}
if args.output:
    with args.output.open('x') as stream:
        stream.write(json.dumps(report, indent=2)+'\n')
print(json.dumps(report))
raise SystemExit(0 if report['pass'] else 1)
