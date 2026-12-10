"""Actual DiagnosticJournal writer/TXT export smoke with synthetic production CARD output."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import subprocess
import sys
import tempfile

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo',type=Path,default=Path(__file__).resolve().parents[4])
parser.add_argument('--input',type=Path,help='Optional synthetic proof-line text; default is the recorded candidate-green stdout.')
parser.add_argument('--output',type=Path,help='Create a new result JSON; existing receipts are never overwritten.')
args=parser.parse_args()
ROOT=args.repo.resolve()
required=('callback_geometry_trials=2','callback_geometry_reason=none','pattern_ready_trials=6',
          'pattern_rejected_trials=0','pattern_reject_mask=0','pixel_mismatch_trials=5',
          'window_pixel_mismatch_trials=5','candidate_pairs=4','clipped_sides=0','physical_display=unknown')
if args.input:
    proof=args.input.read_text().rstrip('\n')
else:
    candidate=json.loads((ROOT/'docs/releases/3.8.1/card-callback/candidate-green.json').read_text())
    matches=[line for line in candidate['stdout'].splitlines() if all(field in line for field in required)]
    if len(matches)!=1:
        raise ValueError('Expected exactly one complete synthetic candidate proof line')
    proof=matches[0]
    if hashlib.sha256(proof.encode()).hexdigest()!='284ddf9a28853654c40b3e5e13d4dffbbd42439c444375a4bb02a2ab3d78f4db':
        raise ValueError('Recorded proof input has changed; do not attribute this run to the archived receipt')
if '\n' in proof or not all(field in proof for field in required):
    raise ValueError('Expected one complete synthetic proof line with all required fields')
sys.path.insert(0,str(ROOT))
from tools.tests import test_journal_retention as author

EXTRA=r'''
 static void independentCardProofPreserved()throws Exception{
  String expected=Files.readString(Path.of(System.getProperty("natro.review.card.line"))).stripTrailing();
  check(expected.length()>1400,"full synthetic production line supplied");
  start();DiagnosticJournal.info("navigation-runtime",expected);
  check(DiagnosticJournal.awaitPendingWrites(),"actual writer drain");
  java.util.List<DiagnosticJournal.Entry> entries=DiagnosticJournal.read();
  int matches=0;
  for(DiagnosticJournal.Entry item:entries)if(item.component.equals("navigation-runtime")){
   check(item.message.endsWith(expected),"actual journal preserved exact complete original message");matches++;
  }
  check(matches==1,"exactly one diagnostic record");
  String exported=text();check(exported.contains(expected),"actual TXT export preserved full exact string");
  String[] fields={"callback_geometry_trials=2","callback_geometry_reason=none","pattern_ready_trials=6",
   "pattern_rejected_trials=0","pattern_reject_mask=0","pixel_mismatch_trials=5",
   "window_pixel_mismatch_trials=5","candidate_pairs=4","clipped_sides=0","physical_display=unknown"};
  for(String value:fields)check(exported.contains(value),"field retained: "+value);
  check(counter("receipt_observed")==0,"CARD diagnostic not receipt-aggregated");
  check(counter("ordinary_dropped")==0&&counter("critical_dropped")==0,"no queue loss");
 }
'''
assert author.HARNESS.count(' public static void main(String[] args)throws Exception{') == 1
author.ROOT=ROOT
os.environ['NATRO_JOURNAL_SOURCE_ROOT']=str(ROOT)
author.HARNESS=author.HARNESS.replace(' public static void main(String[] args)throws Exception{',
                                    EXTRA+'\n public static void main(String[] args)throws Exception{')
author.JournalRetentionTest.setUpClass()
try:
    with tempfile.TemporaryDirectory(prefix='journal381-card-writer-') as directory:
        LINE=Path(directory)/'synthetic-proof.txt'
        LINE.write_text(proof+'\n')
        result=subprocess.run(['java','-Dnatro.review.card.line='+str(LINE),'-cp',str(author.JournalRetentionTest.root),
                              'dezz.status.widget.diagnostics.RetentionReplay','independentCardProofPreserved',directory],
                              capture_output=True,text=True,timeout=25)
finally:
    author.JournalRetentionTest.tearDownClass()
text=proof
receipt={'pass':result.returncode==0,'exitCode':result.returncode,'stdout':result.stdout,'stderr':result.stderr,
         'inputCharacters':len(text),'inputFileSha256':hashlib.sha256((proof+'\n').encode()).hexdigest(),
         'messageSha256':hashlib.sha256(text.encode()).hexdigest(),'component':'navigation-runtime',
         'journalExactMessagePreserved':result.returncode==0,'txtExactMessagePreserved':result.returncode==0,
         'requiredFieldCount':10,'scope':'Synthetic production-generated Observer line; actual Java journal/queue/sanitizer/files/TXT export, Android platform seams stubbed. Sender/wire path source-reviewed, no physical device proof.'}
if args.output:
    with args.output.open('x') as stream:
        stream.write(json.dumps(receipt,indent=2)+'\n')
print(json.dumps(receipt))
raise SystemExit(result.returncode)
