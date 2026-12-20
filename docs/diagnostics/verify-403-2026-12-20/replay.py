"""Probe 4.0.3 label lifetime with the original public test fixture."""
import sys, os
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[3] / 'tools/tests'))
assert Path(os.environ['JSON_JAR']).is_file()
import test_route_primary_signs as p
test=p.RoutePrimarySignTest()
test.test_direct_labels_and_invalidation()
print('original SignReplay passed',flush=True)
start=p.REPLAY.index('    public static void main')
end=p.REPLAY.rfind('}')
p.REPLAY=p.REPLAY[:start]+r'''
    public static void main(String[] args) throws Exception {
        String[] cases={"fullRoute","ageOnly","missingBoth","nextTurn","refreshedFull","refreshedShort"};
        for(int scenario=0;scenario<cases.length;scenario++){
            for(boolean useMap:new boolean[]{false,true}){
                SignReplay seq=new SignReplay();
                JSONObject sign=command(useMap,true,10,9);
                String out="";
                for(int age:new int[]{10,20,500,1499,1500,1501,1700,2000}){
                    boolean start=age==10;
                    boolean partial=scenario!=0;
                    boolean available=start || scenario!=2 && scenario!=3;
                    String id=(!start && scenario==3)?NEXT:TURN;
                    if(age==1700) {
                       if(scenario==4) sign=command(useMap,true,11,11).put("sourceUpdatedAtElapsedMs",990L+age);
                       if(scenario==5) sign=command(useMap,true,11,11).put("sourceUpdatedAtElapsedMs",990L+age).put("signs",signs(false));
                    }
                    JSONObject cmd=available?sign:null;
                    String card=seq.capture(id,useMap?null:cmd,useMap?cmd:null,-1,990L+age,signs(!partial),"");
                    String value="";
                    for(String dest : new String[]{"hud","cluster"}) {
                        StockManeuverCardState state=StockManeuverCardState.parse(card,7,true,dest);
                        if(dest.equals("hud")) state=state.forHudCard();
                        String current=state.hasMain()?state.signs.size()==2&&ROAD.equals(state.signs.get(1).text)?"full":state.signs.size()==1&&NUMBER.equals(state.signs.get(0).text)?"M5":"unknown":"hidden";
                        if(!value.isEmpty()&&!value.equals(current))throw new AssertionError("HUD / cluster disagreement");
                        value=current;
                    }
                    out+=" "+age+"="+value;
                }
                System.out.println(cases[scenario]+" "+(useMap?"map":"fixed")+out);
            }
        }
    }
''' + p.REPLAY[end:]
test.test_direct_labels_and_invalidation()
