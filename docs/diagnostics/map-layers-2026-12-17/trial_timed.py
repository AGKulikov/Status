"""Isolated time-limited forecast experiment. Run with python -B trial_timed.py CHECKOUT.
No edits in the application. Only the Java fixture and one source copy in a temporary
directory are instrumented. Uses a 0.8 s history for the last nonzero edge movement.
"""
import trial_turn_motion as trial

def modify(source):
    start = source.index('    private float turnX')
    source = source[:start] + """
    private static final class Observation {
        final float velocity;
        final long time;
        Observation(float v,long now){ velocity=v; time=now; }
    }
    private final java.util.HashMap<String,Observation> memory = new java.util.HashMap<>();
    private float predict(String key,float v,long now,float horizon) {
        if(v==0) return 0;
        Observation previous=memory.get(key);
        if(memory.size()<768 || previous!=null) memory.put(key,new Observation(v,now));
        if(previous!=null && previous.velocity*v<0 && now-previous.time<=800 && horizon>1)
            return v/horizon;
        return v;
    }
""" + source[start:]
    start=source.index('{',source.index('void resetTurnPlan()'))+1
    source=source[:start]+"memory.clear();"+source[start:]
    start=source.index('            dx = bounded')
    end=source.index('            //',start)
    raw=source[start:end].replace('dx =','float curX =').replace('dy =','float curY =')
    source=source[:start]+raw+"""
            if(horizon==0 && (dt<0 || dt>=45)) memory.clear();
            memory.entrySet().removeIf(e->now-e.getValue().time>800);
            dx=predict("screenX",curX,now,horizon);
            dy=predict("screenY",curY,now,horizon);
""" + source[end:]
    start=source.index('\n',source.index('item.relativeBottom = bounded'))
    return source[:start]+"""
                String k=item.owner+":"+item.key;
                item.relativeX=predict(k+":left",item.relativeX,now,horizon);
                item.relativeY=predict(k+":top",item.relativeY,now,horizon);
                item.relativeRight=predict(k+":right",item.relativeRight,now,horizon);
                item.relativeBottom=predict(k+":bottom",item.relativeBottom,now,horizon);
""" + source[start:]


if __name__=='__main__':
    trial.modify=modify
    key='ru.natro.navigation.HudFactoryPlacement'
    fixture=trial.replay.parts[key]
    trial.fixed.update({
        "cold":(39,1,0,40),"cold_fixed":(39,1,0,1),
        "warm":(40,0,1,40),"warm_fixed":(40,0,1,1),"walls":(40,0,1,40)
    })
    for steps in (2,3,4,5):
        # Run the unmodified planner at this period as a paired control.
        baseline=40//steps
        original=fixture
        import re
        for name,count in [('jump',40),('jump_fixed',(40+steps-1)//steps),('walls_jump',40)]:
            original,n=re.subn(r'(\.run\("'+name+r'",\s*\w+,\s*\w+,\s*\w+,)(?:\s*\d+,){4}',
                               lambda m:m[1]+f'40,0,{baseline},{count},',original)
            assert n==1
        offsets=','.join(['5']*steps+['-5']*steps)
        trial.replay.parts[key]=original.replace('5,5,-5,-5',offsets)
        code,old=trial.check(False, "control, oscillation every %d ms"%(steps*200))
        if code or old:raise AssertionError((steps,code,old))
        trial.replay.parts[key]=fixture.replace('5,5,-5,-5',offsets)
        flips=1 if steps<=4 else 8
        trial.fixed.update({"jump":(40,0,flips,40),"jump_fixed":(40,0,flips,flips),"walls_jump":(40,0,flips,40)})
        code,old=trial.check(True, "timed, oscillation every %d ms"%(steps*200))
        if code or old:raise AssertionError((steps,code,old))
