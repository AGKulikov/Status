"""Run in repository root. Reuse the frozen stub canvas and compare measure with draw at wrap boundaries."""
from pathlib import Path
src=Path("docs/diagnostics/drive-402-2026-12-20/sign-draw.py").read_text()
src=src[:src.index("        JSONObject options=new JSONObject()")]+"""
        int errors=0,count=0;
        for (int i=65;i<=200;i++) for(float x:new float[]{0,4.25f,106.8f,338.65f,405.67f,514.282f})
          for(int padding:new int[]{0,3,6,8,10,14}) for(boolean auto:new boolean[]{true,false}) {
            float scale=i/100f;
            JSONObject options=new JSONObject().put("cardPaddingPx",padding).put("textRowGapPx",2)
                  .put("autoHeight",true).put("autoWidth",auto).put("roadBadgeFontSizeSp",16);
            float inset=padding*scale;
            float t1=(float)Math.ceil(NUMBER.length()*8*scale)+6*scale;
            float t2=(float)Math.ceil(ROAD.length()*8*scale)+6*scale;
            for (float w:new float[]{t1+t2,t1+t2+3*scale, t1+t2-1,t1+t2+1,t1+t2-2,640}) {
              RectF max=new RectF(x,19,x+w+2*inset,92),out=new RectF();
              var content=new ManeuverCardAutoSizer.Content(hud.distance,hud.nextRoad,List.of(),"",!hud.distanceOnly,false,hud,600);
              ManeuverCardAutoSizer.resolve(max,450,options,scale,scale,new TextPaint(1),new Typeface(),32,content,out,true);
              float inside=(out.right-inset)-(out.left+inset);
              float h=(out.bottom-inset)-(out.top+inset);
              var p=new StockManeuverCardRenderer.CardPlan(hud,options,inside,h,scale,scale,32,600,true);
              count++;
              if (Math.abs(p.rows.height-h)>.01f) {
                 errors++;if(errors<5)System.out.printf("scale=%.2f left=%.3f padding=%d auto=%b desired=%.6f inner=%.6f measured=%.2f drawn=%.2f rows=%d%n",scale,x,padding,auto,w,inside,h,p.rows.height,p.signs.rows.length);
              }
            }
          }
        System.out.println(count+" plans checked, extra empty pixels in "+errors);
        if(errors>0)throw new AssertionError();
    }
    public static void main(String[] a)throws Exception{check("twoSigns",false,false,true,true);}
"""+src[src.index('}"""\nwith tempfile.TemporaryDirectory() as directory:'):]
src=src.replace("public static void drawn(Object... a){}","public static void drawn(Object... a){} public static void layout(Object... a){}")
exec(src)
