# SPDX-License-Identifier: GPL-3.0-or-later
"""Render the exact 200 ms samples from the local simulation viewer.

Usage: python video.py viewer.html movie.mp4 [0:hud,1:cluster,...]
Requires Playwright, Chromium, ffmpeg and ffprobe. Use a trusted local viewer.
"""

import argparse
import json
import os
import subprocess
from pathlib import Path

from playwright.sync_api import sync_playwright

STYLE = """
html,body{margin:0;width:1080px;height:1920px;overflow:hidden;background:#071724;color:#f3fbff;
font:35px/1.28 Inter,'DejaVu Sans',sans-serif;font-variant-numeric:tabular-nums;letter-spacing:-1px}
#stage{height:100%;padding:43px 38px 37px;display:flex;flex-direction:column;justify-content:space-between}
.stack{display:flex;align-items:center;justify-content:space-between}
#label{color:#7cebd7;font-size:28px;letter-spacing:3px;font-weight:750}
#counter{font-size:29px;color:#bcd0dd}
#name{font-size:60px;line-height:1.12;font-weight:755;letter-spacing:-2px;margin:18px 0 11px}
#meta{color:#b8ccdb;font-size:34px}
#distance{font-size:46px;color:white;font-weight:710;line-height:1.23}
#stats{margin-top:22px}
#speed{color:#deecf2;font-size:35px;background:none;padding:0;min-width:0}
.surface{flex:none;background:#112b3d;border:2px solid #234458;border-radius:26px;overflow:hidden}
.legendline{padding:18px 24px 16px;line-height:1.15}
.algorithm{font-weight:740;color:var(--mark);font-size:39px;white-space:nowrap}
.observation{color:#d4e3ec;font-size:32px;letter-spacing:-.7px}
.observation.present{color:#fff}
.map{border-top:1px solid #385063;border-bottom:1px solid #203f53}
.trackline{position:relative;height:15px;background:#304d62;margin:27px 26px 24px}
.trackline span{position:absolute;height:100%;top:0;background:var(--mark)}
.trackline i{display:block;position:absolute;top:-9px;bottom:-9px;width:5px;margin-left:-2px;background:white;
box-shadow:0 0 4px #081722;border-radius:2px}
.caption{padding:0 23px 16px;font-size:29px;color:#c7dbe5;letter-spacing:-.5px}
.caption b{font-weight:650;color:white}
.info{font-size:31px;color:#d0e0eb}
.info strong{color:#fff;font-weight:690}
.note{color:#9eb7c7;font-size:28px;letter-spacing:-.55px}
#timeline{height:7px;display:flex;gap:11px;margin-bottom:24px}
#timeline b{flex:1;position:relative;display:block;background:#274457;border-radius:6px;overflow:hidden}
#timeline b:before{content:'';display:block;height:100%;background:#7cebd7;width:var(--frac)}
.end{padding:0 5px}
#stage.hud .legendline{padding:28px}
#stage.hud .trackline{margin:38px 27px 32px;height:22px}
#stage.hud .caption{padding-bottom:27px;font-size:33px}
#stage.hud .info{font-size:36px}
#stage.hud #stats{margin-top:36px}
#stage.hud #name{margin:34px 0 22px}
#stage.hud .note{font-size:30px}
#stage.hud #timeline{margin-bottom:36px}
"""

PREPARE = r"""() => {
 pause();
 document.body.innerHTML='<div id="stage">'+
  '<div class="end"><div id="timeline"></div><div class="stack"><div id="label"></div><div id="counter"></div></div>'+
  '<div id="name"></div><div id="meta"></div><div class="stack" id="stats"><div id="distance"></div><div id="speed"></div></div></div>'+
  ['old','trial'].map(k=>'<div class="surface '+k+'"><div class="stack legendline"><div class="algorithm">'+
     (k==='old'?'Версия 3.9.6':'С удержанием позиции')+'</div><div id="'+k+'State"></div></div>'+
     '<svg class="map" id="'+k+'Map"></svg><div class="trackline" id="'+k+'Track"></div>'+
     '<div class="stack caption" id="'+k+'Caption"></div></div>').join('')+
  '<div class="stack end info"><strong>Цветная полоса — знак виден</strong><span id="time"></span></div>'+
  '<div class="end note" id="notes"></div></div>';
 window.videoStart=({idx,screen,number,count})=>{
    profile=screen; index=idx; zoom=false;
    const items=frames(),e=current();
    const n=Math.min(items.length,40);
    if(n<30)throw new Error('The excerpt must be at least six seconds long.');
    const offset=Math.max(0,Math.min(items.length-n,Math.floor((e.focus??n/2)-n*.5)));
    const selected=items.slice(offset,offset+n);
    if(selected.some((f,i)=>i&&f.tick!==selected[i-1].tick+1))throw Error('Discontinuous timestamps');
    byId('stage').className=screen;
    byId('label').textContent='NATRO  /  СИМУЛЯЦИЯ';
    byId('counter').textContent='Фрагмент '+(number+1)+' из '+count;
    byId('name').textContent=screen==='hud'?'Проекция на стекло':'Приборная панель';
    byId('meta').textContent='Маршрут № '+e.id+'   ·   '+e.family;
    byId('notes').textContent=screen==='hud'?
        'Сравниваем синий знак у поворота. Серая карточка в углу остаётся на месте. Показана схема HUD 728 × 190.':
        'Синяя табличка привязана к повороту. Показана схема области карты 1306 × 605. Цифры и значки условны.';
    byId('timeline').innerHTML=Array.from({length:count},(_,i)=>'<b style="--frac:'+(i<number?100:0)+'%"></b>').join('');
    for(const k of ['old','trial']){
       let strip='',ticks=0,moves=0,last=null,lastTurn=null;
       for(let i=0;i<n;){
          if(!turn(selected[i][k])){i++;continue;}
          const start=i++;
          while(i<n&&turn(selected[i][k]))i++;
          strip+='<span style="left:'+(100*start/n)+'%;width:'+(100*(i-start)/n)+'%"></span>';
       }
       selected.forEach((f,i)=>{
          const body=turn(f[k]);
          if(!body)return;
          const leg=body[2],side=leg.includes('LEFT')?1:leg.includes('RIGHT')?-1:0;
          if(lastTurn===f.turn&&last!==side)moves++;
          lastTurn=f.turn;last=side;ticks++;
       });
       byId(k+'Track').innerHTML=strip+'<i></i>';
       const word=moves%10===1&&moves!==11?'смена':moves%10>=2&&moves%10<=4&&(moves<11||moves>14)?'смены':'смен';
       byId(k+'Caption').innerHTML='<span>Знак виден <b>'+fmt(ticks/5,1)+' из '+fmt(n/5,1)+' с</b></span><span><b>'+moves+'</b> '+word+' стороны</span>';
    }
    window.videoFrame=i=>{
       const f=selected[i];
       byId('distance').textContent=direction(f.direction)+' · '+f.meters+' м';
       byId('speed').textContent=f.speed+' км/ч';
       byId('time').textContent=fmt(i/5,1)+' / '+fmt(n/5,1)+' с';
       byId('timeline').children[number].style.setProperty('--frac',(100*(i+1)/n)+'%');
       for(const k of ['old','trial']){
          draw(k,f);
          const state=byId(k+'State');
          const on=!!turn(f[k]);
          state.className='observation'+(on?' present':'');
          if(!on)state.textContent='Знака нет';
          byId(k+'Track').querySelector('i').style.left=(100*(i+.5)/n)+'%';
       }
       if(byId('stage').scrollHeight>1920||byId('stage').scrollWidth>1080||[...document.querySelectorAll('.surface')].some(e=>e.scrollHeight>e.clientHeight+1))throw Error('Layout overflow');
    };
    return {n,route:e.id,offset,begin:selected[0].tick,last:selected[n-1].tick};
 };
 return data.examples.length;
}"""


def render(source, target, selection=None):
    width, height = 1080, 1920
    executable = Path(os.environ.get("CHROMIUM", "/tmp/chromium"))
    with sync_playwright() as tools:
        browser = tools.chromium.launch(
            executable_path=str(executable) if executable.is_file() else None,
            args=["--disable-dev-shm-usage"],
        )
        try:
            page = browser.new_page(
                viewport={"width": width, "height": height}, offline=True
            )
            page.goto(source.resolve().as_uri())
            page.add_style_tag(content=STYLE)
            length = page.evaluate(PREPARE)
            if not selection:
                selection = [
                    (i, "cluster" if i % 2 else "hud") for i in range(min(6, length))
                ]
            args = [
                "ffmpeg",
                "-nostdin",
                "-y",
                "-v",
                "error",
                "-f",
                "image2pipe",
                "-vcodec",
                "png",
                "-framerate",
                "5",
                "-i",
                "pipe:0",
                "-an",
                "-c:v",
                "libx264",
                "-threads",
                "3",
                "-vf",
                "fps=30,scale=out_color_matrix=bt709,format=yuv420p",
                "-profile:v",
                "high",
                "-level",
                "4.1",
                "-colorspace",
                "bt709",
                "-color_primaries",
                "bt709",
                "-color_trc",
                "bt709",
                "-crf",
                "16",
                "-g",
                "60",
                "-preset",
                "veryfast",
                "-movflags",
                "+faststart",
                str(target),
            ]
            total = 0
            with subprocess.Popen(args, stdin=subprocess.PIPE) as encoder:
                for number, (idx, screen) in enumerate(selection):
                    if screen not in ("hud", "cluster") or not 0 <= idx < length:
                        raise ValueError((idx, screen))
                    span = page.evaluate(
                        "(a)=>videoStart(a)",
                        dict(
                            idx=idx, screen=screen, number=number, count=len(selection)
                        ),
                    )
                    print(f"{screen}: {span}", flush=True)
                    for i in range(span["n"]):
                        page.evaluate("(i)=>videoFrame(i)", i)
                        encoder.stdin.write(page.screenshot(type="png"))
                        total += 1
                encoder.stdin.close()
                if encoder.wait() != 0:
                    raise RuntimeError("Video export failed")
        finally:
            browser.close()
    stream = json.loads(
        subprocess.check_output(
            ["ffprobe", "-v", "error", "-of", "json", "-show_streams", str(target)]
        )
    )["streams"][0]
    if (
        stream["codec_name"] != "h264"
        or stream["pix_fmt"] != "yuv420p"
        or int(stream["nb_frames"]) != total * 6
        or abs(float(stream["duration"]) - total / 5) > 0.001
    ):
        raise RuntimeError(stream)
    print(
        f"Verified {total / 5} s, {total} original positions, each repeated six times."
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("selection", nargs="?")
    a = parser.parse_args()
    pairs = (
        [(int(i), p) for i, p in (v.split(":") for v in a.selection.split(","))]
        if a.selection
        else None
    )
    render(a.source, a.target, pairs)
