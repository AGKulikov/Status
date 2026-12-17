"""Simulated fallback using directional history instead of a blanket two-step rule.
python3 -B reversal.py /path/to/checkout [--stress]
"""
import sys

stress = "--stress" in sys.argv
if stress:
    sys.argv.remove("--stress")
import trial_turn_motion as trial

base = trial.modify
def reverse(source):
    source = base(source)
    source = source.replace("private float prevDx, prevDy;", """
    private float prevDx, prevDy, priorDx, priorDy;
    private final java.util.HashMap<String, RectF> priorMotion=new java.util.HashMap<>();
""")
    source=source.replace('float agree(float current, float prev)', 'float agree(float current, float prev, float prior)')
    source=source.replace('return current*prev>0 ? current : 0;',"""
        float recent=prev==0 ? prior : prev;
        if (recent*current<0) return 0;
        return current;
""")
    source=source.replace("prevMotion.clear();prevDx=prevDy=0;", "prevMotion.clear();priorMotion.clear();prevDx=prevDy=priorDx=priorDy=0;")
    source=source.replace("agree(curX,prevDx)","agree(curX,prevDx,priorDx)").replace("agree(curY,prevDy)","agree(curY,prevDy,priorDy)")
    source=source.replace("RectF prev=prevMotion.get(k);","RectF prev=prevMotion.get(k), prior=priorMotion.get(k);")
    for edge in ("left","right","top","bottom"):
        src='prev==null ? 0 : prev.'+edge
        source=source.replace(src+')',src+',prior==null ? 0 : prior.'+edge+')')
    source=source.replace('prevDx=curX; prevDy=curY;',"""
                priorMotion.clear();
                if (horizon>0) priorMotion.putAll(prevMotion);
                priorDx=horizon>0 ? prevDx : 0;
                priorDy=horizon>0 ? prevDy : 0;
                prevDx=curX; prevDy=curY;
""")
    return source

if __name__ == "__main__":
    trial.modify=reverse
    trial.fixed.update({
        "cold": (39,1,0,40), "cold_fixed": (39,1,0,1),
        "warm": (40,0,1,40), "warm_fixed": (40,0,1,1),
        "jump": (40,0,1,40), "jump_fixed": (40,0,1,1),
        "walls": (40,0,1,40), "walls_jump": (40,0,1,40)
    })
    if stress:
        key = "ru.natro.navigation.HudFactoryPlacement"
        trial.replay.parts[key] = trial.replay.parts[key].replace("5,5,-5,-5", "5,5,5,-5,-5,-5")
        trial.fixed.update({"jump": (40,0,13,40), "jump_fixed": (40,0,13,14),
                            "walls_jump": (40,0,13,40)})
    result=trial.check(True, "stress: two stationary passes" if stress else "reversal-only (up to one stationary step)")
    if result!=(0,[]):
        raise AssertionError(result)
