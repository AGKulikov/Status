"""150 m on HUD. Use the 4.0.2 recording canvas to check row budgets, not optical pixels."""
from pathlib import Path

fixture = Path("docs/diagnostics/drive-402-2026-12-20/sign-draw.py").read_text()
before, after = fixture.split("    static void check(String mode,", 1)
run = after[after.index('}"""\nwith tempfile.TemporaryDirectory() as directory:'):]
test = r"""
    static void check(boolean lane, String empty, int mode, boolean autoWidth,
                      float px, int padding, int rowGap, boolean full) throws Exception {
        JSONArray lanes=new JSONArray();
        if(lane) lanes.put(new JSONObject().put("secondary",new JSONArray()).put("highlighted","test")
            .put("left",0).put("right",0).put("width",16).put("height",16));
        JSONObject main=new JSONObject().put("imageVisible",!lane).put("image","right")
            .put("distance","150 м").put("nextRoad",full || mode==1 ? ROAD : empty).put("lanes",lanes);
        JSONObject aux=new JSONObject().put("kind", "NEXT_UPCOMING_LANES").put("text", "полосы");
        JSONArray badges=new JSONArray().put(sign("Road", mode==2 ? NUMBER : empty, mode==2 ? 0 : -1));
        JSONObject command=new JSONObject().put("generation",1L).put("revision",1L)
            .put("source","route_factory").put("main",main).put("auxiliary",aux)
            .put("signs",badges).put("followingSigns",badges);
        var ctor=StockManeuverCardState.class.getDeclaredConstructor(JSONObject.class);
        ctor.setAccessible(true);
        var source=ctor.newInstance(command);
        var hud=source.forHudCard();
        boolean roadVisible = full || mode!=1;
        if (!hud.lanes.isEmpty() || hud.hasAuxiliary() || hud.distanceOnly) throw new AssertionError();
        JSONObject opts=new JSONObject().put("autoHeight",true).put("autoWidth",autoWidth)
            .put("cardPaddingPx",padding).put("textRowGapPx",rowGap);
        RectF max=new RectF(338.65f,15,640,95),out=new RectF();
        var content=new ManeuverCardAutoSizer.Content(hud.distance,roadVisible?hud.nextRoad:"",
            List.of(),"",true,false,hud,600);
        ManeuverCardAutoSizer.resolve(max,300,opts,px,px,new TextPaint(1),new Typeface(),32,content,out,true);
        float inset=padding*px;
        RectF inner=new RectF(out.left+inset,out.top+inset,out.right-inset,out.bottom-inset);
        Canvas canvas=new Canvas();
        renderer.draw(canvas,source,inner,opts,px,32,600,-1,roadVisible?-1:0);
        if(canvas.texts.size()!=(full?2:1) || !canvas.texts.get(0).s().equals("150 м")
           || out.left!=max.left || out.top!=max.top || out.bottom>300 || out.right>max.right+.001f)
            throw new AssertionError(canvas.texts.toString());
        var first=canvas.texts.get(0);
        float center=first.y()+first.size()/2f;
        if(full ? center>=out.centerY() : Math.abs(center-out.centerY())>.001f)
            throw new AssertionError("Unexpected distance center "+center+" for "+out.centerY());
    }
    public static void main(String[] args) throws Exception {
        int count=0;
        for(boolean lane:new boolean[]{true,false})
          for(String empty:List.of("", " ", "\u00a0", "\u200b", "\u202f", "\u2060"))
            for(int mode=0;mode<=2;mode++)
              for(boolean autoWidth:new boolean[]{true,false})
                for(float px:new float[]{.65f,.93f,1,1.17f,1.33f})
                  for(int pad:new int[]{0,6,12})
                    for(int gap:new int[]{0,2,10})
                      for(boolean full:new boolean[]{false,true,false}){
                        check(lane,empty,mode,autoWidth,px,pad,gap,full);
                        count++;
                      }
        System.out.println("150 m HUD: " + count + " measure and draw passes");
    }
"""
# Java escapes must survive the Python string in the fixture.
exec(before + test.replace(chr(92), chr(92)*2) + run)
