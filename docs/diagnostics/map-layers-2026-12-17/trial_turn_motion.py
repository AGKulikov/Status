"""Isolated projection experiment, never modifies the original checkout.
python3 -B trial_turn_motion.py /path/to/checkout
"""
import re
import subprocess
import sys
import tempfile
from pathlib import Path

sys.dont_write_bytecode = True
import replay_turn_slots as replay
import test_turn_relocation as relocation


def modify(source):
    # The production code still computes and bounds velocity. Apply a direction
    # gate only after velocity estimation and before the planner scores candidates.
    start = source.index('    private float turnX')
    source = source[:start] + """
    private float prevDx, prevDy;
    private final java.util.HashMap<String, RectF> prevMotion=new java.util.HashMap<>();
    private float agree(float current, float prev) {
        return current*prev>0 ? current : 0;
    }
""" + source[start:]
    start = source.index('{', source.index('void resetTurnPlan()')) + 1
    source = source[:start]+'prevMotion.clear();prevDx=prevDy=0;'+source[start:]
    start = source.index('            dx = bounded')
    end = source.index('            //',start)
    raw = source[start:end].replace('dx =','float curX =').replace('dy =','float curY =')
    source = source[:start] + raw + """
            dx=agree(curX,prevDx); dy=agree(curY,prevDy);
            java.util.HashMap<String, RectF> motion=new java.util.HashMap<>();
""" + source[end:]
    start = source.index('\n',source.index('item.relativeBottom = bounded'))
    source = source[:start] + """
                String k=item.owner+":"+item.key;
                RectF prev=prevMotion.get(k);
                motion.put(k,new RectF(item.relativeX,item.relativeY,item.relativeRight,item.relativeBottom));
                item.relativeX=agree(item.relativeX,prev==null ? 0 : prev.left);
                item.relativeY=agree(item.relativeY,prev==null ? 0 : prev.top);
                item.relativeRight=agree(item.relativeRight,prev==null ? 0 : prev.right);
                item.relativeBottom=agree(item.relativeBottom,prev==null ? 0 : prev.bottom);
""" + source[start:]
    start = source.index('                observedAt = now;',start)
    return source[:start] + """
                prevDx=curX; prevDy=curY;
                prevMotion.clear(); prevMotion.putAll(motion);
""" + source[start:]


fixed = {
    'cold': (40,0,0,40), 'cold_fixed': (40,0,0,0), 'warm': (40,0,0,40),
    'warm_fixed': (40,0,0,0), 'jump': (40,0,0,40), 'jump_fixed': (40,0,0,0),
    'walls': (40,0,0,40), 'walls_jump': (40,0,0,40)
}

def trial_probe():
    java = replay.parts['ru.natro.navigation.HudFactoryPlacement']
    for name, expect in fixed.items():
        java,n = re.subn(r'(\.run\("'+name+r'",\s*\w+,\s*\w+,\s*\w+,)(?:\s*\d+,){4}',
                         lambda m:m[1]+','.join(map(str,expect))+',',java)
        assert n==1
    return java.replace('HudFactoryPlacement','ProjectionTrial').replace(
        'reproduced the recorded baseline.', 'trial results as expected.')


def check(trial,label=None):
    label = label or ('two-step' if trial else 'baseline')
    parts = dict(replay.parts)
    parts['ru.natro.navigation.HudFactoryPlacement'] = replay.hud.REPLAY
    parts['ru.natro.navigation.TurnRelocation'] = relocation.REPLAY
    parts['ru.natro.navigation.ProjectionTrial'] = trial_probe() if trial else (
        replay.parts['ru.natro.navigation.HudFactoryPlacement'].replace('HudFactoryPlacement','ProjectionTrial'))
    print(label,flush=True)
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent) as directory:
        sources=[]
        for name in replay.units.split():
            path = replay.rec.SOURCE / (name+'.java')
            if trial and name=='MapOverlayPlacementCoordinator':
                temp = Path(directory) / path.name
                temp.write_text(modify(path.read_text(encoding='utf-8')),encoding='utf-8')
                path=temp
            sources.append(str(path))
        for full,body in parts.items():
            package,simple=full.rsplit('.',1)
            path=Path(directory)/(simple+'.java')
            path.write_text('package '+package+';\n'+body,encoding='utf-8')
            sources.append(str(path))
        subprocess.run(['java','com.sun.tools.javac.Main','-d','.',*sources],cwd=directory,check=True)
        def run(name,*args):
            return subprocess.run(['java','-cp','.','ru.natro.navigation.'+name,*args],
                            cwd=directory,capture_output=True,text=True)
        new=run('ProjectionTrial')
        print(new.stdout,end='')
        if new.returncode:
            print(new.stderr)
        failures=[]
        hud=['','morning','adjacent','evening','moving','destination','between','edge','hud-light','hud-panel']
        regression=[('HudFactoryPlacement',arg) for arg in hud]+[('RecordingMap',''),('TurnRelocation','')]
        for cls,arg in regression:
            result=run(cls,*([arg] if arg else []))
            if result.returncode:
                failures.append(arg or cls)
                print('FAIL',arg or cls,result.stderr.strip())
        print('CI Java replays passed',len(regression)-len(failures),'of',len(regression))
        return new.returncode, failures

if __name__ == "__main__":
    baseline=check(False)
    two_step=check(True)
    if baseline!=(0,[]) or two_step!=(0,["moving","destination","edge","hud-panel"]):
        raise AssertionError((baseline,two_step))
    print("Verified baseline and four expected regressions of the two-step rule.")
