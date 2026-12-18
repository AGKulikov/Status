// SPDX-License-Identifier: GPL-3.0-or-later
// node exhibit.cjs <study output> <destination.html>. All artwork here is schematic.
const fs=require('fs'), root=process.argv[2]
const read=n=>fs.readFileSync(root+'/'+n,'utf8')
const result=JSON.parse(read('results.json'))
const modes=['fixed','scale','relief','tilt','inset']
const titles=['Без уменьшения','Только размер','Объём, ровные цифры','Наклон с цифрами','В прежних границах']
function project(){
  const fmt=n=>+n.toFixed(2)
  const blue='#1162df', white='#fafcff', ink='#061426', aqua='#57e3d6'
  const qAt=d=>{const x=Math.max(0,Math.min(1,(d-35)/190));return Math.round(16*x*x*(3-2*x))/16}
  const gain=(q,mode)=>mode===3?Math.cos(q*38*Math.PI/180):1
  const z=(q,mode)=>mode===3?q*.17:0
  const timer=(d,mode)=>{let q=mode?qAt(d):0;return Math.round(100*(1-.16*q)*gain(q,mode)/(1+z(q,mode)/2)**2)}
  const number=[
    'M1 3C1 0 7 0 7 3L7 8C7 11 1 11 1 8Z',
    'M1 3L4.5 1L4.5 10',
    'M1 3C1 -0.3 7 -0.3 7 3C7 5 5 6 1 10L7 10',
    'M1 2C3 0 7 0.5 6.5 3C6.2 4.7 5 5 3.6 5.2C8.5 5.3 8.1 12.5 1 9',
    'M5.8 10L5.8 1L1 7.3L7.3 7.3',
    'M6.6 1L1.8 1L1.4 5.2C8.4 2.6 8.8 12.6 1 9.3',
    'M6.5 1.4C2 -0.7 0 4.5 1.4 8.6C3.1 12.1 8.6 9.5 6.7 6C5.4 4 2 4.8 1.4 6.2',
    'M1 1L7 1L2.3 10',
    'M4 5.25C-0.1 5.2 0.5 1 4 1C7.5 1 8.1 5.2 4 5.25C-0.1 5.25 0 10 4 10C8 10 8.1 5.25 4 5.25Z',
    'M1 9.7C6.6 11.6 7.7 5.5 6.4 2.7C5 -0.5 -0.5 1 1.5 5.2C2.5 6.8 5.7 6.6 6.6 4.9'
  ]
  // The lower edge retains its width. Project every path, including the digits, into the face.
  function badge(type,cx,base,w,h,q,mode,value=27,direction=1){
    const flat=mode===0||mode===1||mode===4, depth=flat?0:Math.round(3*q), rise=flat?0:Math.round(2*q)
    let W=100,H=54
    if(type==='light'){W=82;H=44}
    if(type==='lane'){W=100;H=46}
    if(type==='camera'||type==='event'){W=H=60}
    const c=gain(q,mode),k=z(q,mode)
    const b=(h-rise)*(1+k)/c, l=w-depth
    const P=(x,y)=>{let t=1-y/H,v=1+k*t;return [fmt(cx-depth/2+(x/W-.5)*l/v),fmt(base-b*t*c/v)]}
    const pt=(x,y)=>P(x,y).join(' ')
    const line=(d,fill,stroke='none',sw=0,ox=0,oy=0,s=1)=>{
      let path=d.replace(/(-?[.\d]+) +(-?[.\d]+)/g,(_,x,y)=>pt(+x*s+ox,+y*s+oy))
      return '<path d="'+path+'" fill="'+fill+'" stroke="'+stroke+'" stroke-width="'+fmt(sw*Math.min(l/W,b/H))+'" stroke-linecap="round" stroke-linejoin="round"/>'
    }
    const circle=(x,y,r,color)=>line('M'+(x-r)+' '+y+[...Array(4)].map((_,i)=>{
      let a=Math.PI+i*Math.PI/2, e=a+Math.PI/2, t=.55228475
      let xy=(z,n)=>[x+r*(Math.cos(z)-n*Math.sin(z)),y+r*(Math.sin(z)+n*Math.cos(z))].join(' ')
      return 'C'+xy(a,t)+' '+xy(e,-t)+' '+xy(e,0)
    }).join('')+'Z',color)
    const nums=(n,x,y,s,color)=>Array.from(String(n)).map((v,i)=>line(number[+v],'none',color,1.82*s,x+9.7*i*s,y,s)).join('')
    function rect(w,h,r){return 'M'+r+' 0L'+(w-r)+' 0Q'+w+' 0 '+w+' '+r+'L'+w+' '+(h-r)+'Q'+w+' '+h+' '+(w-r)+' '+h+'L'+r+' '+h+'Q0 '+h+' 0 '+(h-r)+'L0 '+r+'Q0 0 '+r+' 0Z'}
    const shell=type==='camera'||type==='event'?circle(30,30,29.5,'#ff5255'):line(rect(W,H,type==='light'?21:7),type==='light'?'#112233':blue,'#82adff',1.15)
    let a=''
    if(depth||rise)for(let j=4;j>0;j--)a+='<g transform="translate('+depth*j/4+' '+(-rise*j/4)+')">'+shell.replace(/#[a-f0-9]{6}/g,type==='camera'?'#a02a34':type==='light'?'#617183':'#6e9cfc')+'</g>'
    a+=shell
    if(type==='turn'){
      const arrow=direction===0?'M22 41L22 12M11 23L22 12L33 23':direction<0?'M31 41L31 26Q31 19 23 19L10 19M20 9L10 19L20 29':'M12 41L12 26Q12 19 20 19L33 19M23 9L33 19L23 29'
      a+=line(arrow,'none',white,5.9)
      let s=String(value).length<3?2.1:1.76
      a+=nums(value,68-(String(value).length*9.7-1.7)*s/2,10,s,white)+line('M63 43L63 36L67.5 42.7L72 36L72 43','none',white,2.4)
    }else if(type==='lane'){
      for(let i=0;i<3;i++)a+=line('M0 36L0 11M-8 19L0 10L8 19','none',i===2?white:'#87b6ff',4.3,13+i*22,0)
      a+=line('M78 36L78 23Q78 17 84 17L92 17M85 10L92 17L85 24','none',white,4.3)
    }else if(type==='light'){
      a+=circle(20,22,13,'#471929')+circle(20,22,10,'#ff525c')+circle(17.5,19,3,'#ff9297')
      a+=nums(value,String(value).length===2?39:48,10,2.12,white)
    }else if(type==='event'){
      a+=circle(30,30,24,white)+line('M30 14L30 33M30 43L30 44','none',ink,6)
    }else{
      a+=circle(30,30,23.5,white)+nums(60,11.5,18,2.1,ink)
    }
    return a
  }
  const svg=(w,h,body)=>'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 '+w+' '+h+'" aria-hidden="true">'+body+'</svg>'
  function detail(d,mode){
    let q=mode?qAt(d):0,extra=mode===2||mode===3
    let a='<path d="M8 77H432" stroke="#314256" stroke-dasharray="2 4"/>'
    for(const [kind,x,w,h,drop] of [['turn',75,125,66,.24],['lane',201,100,48,.20],['light',309,86,48,.16],['camera',400,61,61,.22]]){
      let h2=Math.round(h*(1-q*drop)*gain(q,mode)/(1+z(q,mode)))+(extra?Math.round(q*2):0)
      let w2=Math.round(w*(1-q*drop))+(extra?Math.round(q*3):0)
      a+=badge(kind,x,74,w2,h2,q,mode,kind==='light'?27:d)
    }
    return svg(440,84,a)
  }
  function scene(data,mode){
    const [route,tick,d,dir,lanes,full,road,walls,pins,lights]=data
    const path=(p,color,thick,other='')=>'<path d="'+p+'" fill="none" stroke="'+color+'" stroke-width="'+thick+'" stroke-linejoin="round" '+other+'/>'
    const tx=(x,y,str,size,color=white)=>'<text x="'+x+'" y="'+y+'" text-anchor="middle" font-size="'+size+'" fill="'+color+'" font-weight="700">'+str+'</text>'
    const rect=([k,l,t,r,b],color,stroke='none',sw=1)=>'<rect x="'+l+'" y="'+t+'" width="'+(r-l)+'" height="'+(b-t)+'" fill="'+color+'" stroke="'+stroke+'" stroke-width="'+sw+'"/>'
    let a='<rect width="728" height="190" fill="#09182a"/>'
    for(let i=-8;i<=8;i++)a+=path('M'+(364+21*i)+' 0L'+(364+92*i)+' 190','#10243a',1.4)
    for(let y of [16,37,64,98,140,189])a+=path('M0 '+y+'H728','#10243a',1.5)
    let r='M'+road.map(p=>p.map(fmt).join(' ')).join('L')
    a+=path(r,'#253f58',25)+path(r,'#162c41',21)+path(r,'#038998',9)+path(r,'#49f5dc',4.7)
    const [xc,yc]=road[0]
    for(let b of walls){
      let [kind,l,t,r,bt]=b,x=(l+r)/2,w=r-l,h=bt-t
      if(kind==='app'){
        a+=rect(b,'#1b3147','#2b4258')
        if(l===91)a+=badge('turn',x,bt-3,w-14,h-6,0,0,d,dir)
      }else if(kind==='cursor'){
        a+='<path d="M'+xc+' '+(yc-12)+'l12 24 -12 -5 -12 5Z" fill="#ffdd7a"/>'
      }else if(kind==='finish'){
        a+=path('M'+x+' '+bt+'V'+t,white,3)+rect(['flag',x,t,r,t+17],white)+rect(['flag',x,t,x+10,t+8],ink)+rect(['flag',x+10,t+8,r,t+17],ink)
      }else if(kind==='route_traffic_lights'){
        a+=rect(b,'#5e758d')
      }else a+=badge(kind,x,bt,w,h,0,0)
    }
    a+=tx(40,26,'HUD',20,'#afc8e1')+tx(35,88,'54',30)+tx(156,155,'ПАНЕЛЬ',16,'#95b3d0')
    const overlaps=[]
    for(const [box,p,id,bad] of pins){
      const [kind,l,t,r,b]=box
      const px=Math.min(Math.max(p[0],l),r),py=Math.min(Math.max(p[1],t),b)
      a+=path('M'+p.join(' ')+'L'+px+' '+py,kind==='turn'?'#8badff':white,2.4)
      a+='<circle cx="'+p[0]+'" cy="'+p[1]+'" r="3" fill="white"/>'
      if(bad)overlaps.push(box)
    }
    for(const [box,p,id,bad] of pins){
      const [kind,l,t,r,b]=box
      const light=lights.find(s=>s[0]===id)
      const meters=kind==='turn'?d:kind==='lane'?d-22:light[2]
      const q=mode?qAt(meters):0
      a+=badge(kind,(l+r)/2,b,r-l,b-t,q,mode,kind==='light'?light[1]:d,dir)
    }
    for(const box of overlaps)a+=rect(box,'none','#ffb05c',3.5)
    return svg(728,190,a)
  }
  return {detail,scene,timer}
}
const examples=[
 [601,22,'Два таймера','Светофоры в 79 и 133 м. В исходном размере рамка ближнего таймера заходит на курсор меньше чем на пиксель.'],
 [701,72,'Полосы','Только полный наклон позволил разместить полосы справа от курсора. Изменилось и место знака поворота.'],
 [201,4,'Трасса','Указатель поворота появился раньше в трёх режимах с пересчётом места. Если сохранить прежнее место, его ещё нет.'],
 [101,190,'Перекрёсток','Здесь уменьшение ухудшило раскладку. При пересчёте места таймер сдвинулся на курсор. В режиме с прежними границами он остался выше курсора.']
]
const rows=modes.map(m=>read(m+'.jsonl').trim().split('\n').map(s=>JSON.parse(s)))
const frames=examples.map(([r,t])=>rows.map(set=>set.find(row=>row[0]===r&&row[1]===t)))
if(frames.flat().includes(undefined))throw Error('Missing sample')
const get=(m,c='55-76')=>result[c+'-'+m+'-pending-16-0']
const percent=(a,b)=>(100*a/b).toFixed(2).replace('.',',')
const ratio=(z,a='allFit',b='steps')=>percent(z[a],z[b])
const grouped=n=>n.toLocaleString('ru-RU')
const labels=['Исходный','Размер','Объём','Наклон','В границах']
function drawDistances(d,titles,pr){
  return titles.slice(0,4).map((v,i)=>'<div class="close"><div class="row"><b><i>0'+(i+1)+'</i>'+v+'</b><span>'+pr.timer(d,i)+' %</span></div>'+pr.detail(d,i)+'</div>').join('')
}
function drawFrames(group,titles,pr){
  return group.map((f,i)=>'<div class="view"><div class="row"><b>'+titles[i]+'</b><span class="'+(f[5]?'ok':'warn')+'">'+(f[5]?'Всё на месте':f[8].some(p=>p[3])?'Пересечение':'Нет знака')+'</span></div>'+pr.scene(f,i)+'</div>').join('')
}
const pr=project()
const modeRows=modes.map((m,i)=>{
 const z=get(m),a=z.bands['20-150']
 return '<tr><td>'+labels[i]+'</td><td>'+ratio(a)+'</td><td>'+ratio(a,'litFit','litSteps')+'</td><td>'+grouped(z.counts.gaps)+'</td></tr>'
}).join('')
const cRows=['60-72','55-76','60-76','68-76'].map((c,i)=>{
 const a=get('scale',c).bands['20-150']
 return '<tr><td>'+['60°  /  72 %','55°  /  76 %','60°  /  76 %','68°  /  76 %'][i]+'</td><td>'+ratio(a)+'</td><td>'+ratio(a,'litFit','litSteps')+'</td><td>'+ratio(a,'turnClear','steps')+'</td></tr>'
}).join('')
const sampleAngles=['scale','60-scale','68-scale'].map(m=>read(m+'.jsonl').trim().split('\n').map(s=>JSON.parse(s)).find(r=>r[0]===801&&r[1]===110))
const caption=(f)=>'Маршрут '+f[0]+'  ·  Шаг '+f[1]+'  ·  До поворота '+f[2]+' м'
const mast=(n,s)=>'<div class="mast"><strong>NATRO <em>/</em> HUD</strong><span>'+s+' &nbsp; 0'+n+'</span></div>'
const html=`<!DOCTYPE html>
<html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="dark"><title>Natro • Перспектива на HUD</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#050d18;color:#f1f6ff;font-family:-apple-system,BlinkMacSystemFont,Arial,sans-serif;line-height:1.35;font-size:16px;font-variant-numeric:tabular-nums}
main{max-width:1080px;margin:auto;padding:12px;display:grid;gap:16px}
section{min-width:0;background:#0a1627;padding:clamp(12px,4vw,24px);border:1px solid #21344b;border-radius:24px;display:flex;flex-direction:column}
.mast,.row,.slide{display:flex;justify-content:space-between;align-items:baseline}
.mast{color:#99aec7;letter-spacing:1.7px;font-weight:600;font-size:11px;text-transform:uppercase;border-bottom:1px solid #284057;padding-bottom:12px}
.mast strong{font-size:13px;color:#f3f9ff;letter-spacing:1.3px}em,i,.row span,output,footer b,.accent{color:#56e1cb;font-style:normal}
h1,h2{font-size:clamp(25px,6vw,34px);letter-spacing:-.9px;margin:14px 0 6px;line-height:1.08}h3{font-size:20px;letter-spacing:-.4px;margin:21px 0 6px}
p{margin:5px 0 10px;color:#bccee2}p strong{color:#fff}i{font-size:.78em;letter-spacing:1px;margin-right:9px}
.row{font-size:clamp(13px,3.7vw,17px);padding:10px 12px 0;gap:4px}
.row span{font-weight:700;white-space:nowrap}.view .row{font-size:clamp(12px,3.5vw,15px);padding:8px 10px}.view span{font-size:.91em}.row .warn{color:#ffbc73}
.slide{margin-top:10px;align-items:center;font-size:17px}.slide output{font-size:25px;font-weight:750}
button{background:#172a40;color:white;border:1px solid #344960;border-radius:12px;font:inherit;cursor:pointer;min-height:46px;font-weight:600}
button[aria-pressed=true]{background:#64e9d0;border-color:#64e9d0;color:#092434}
input{width:100%;accent-color:#5de4cb;cursor:pointer;height:35px;margin:0}
nav{display:grid;gap:6px;grid-template-columns:repeat(3,1fr);margin:2px 0 12px}#pick{grid-template-columns:repeat(2,1fr)}
.close,.view{background:#101f33;border-radius:13px;margin-bottom:8px;overflow:hidden;border:1px solid #223449}
svg{display:block;width:100%;height:auto}.close svg{padding:0 5px 5px}.close:first-child{margin-top:4px}
aside{font-size:15px;color:#d3e7f8;line-height:1.45;padding:14px;background:#103038;border-radius:14px;margin:8px 0}aside b{color:#73efda}
footer,.note{color:#a0b4ca;font-size:14px}footer{margin-top:auto;padding-top:12px}
#key{font-weight:700;color:#65e1cf;margin:2px 0 4px;font-size:15px}#story{font-size:15px}
table{width:100%;border-collapse:collapse;font-size:clamp(13px,3.5vw,17px);text-align:right;margin-bottom:8px}
th{font-size:.82em;line-height:1.17;color:#aec6e0;font-weight:550}td,th{border-bottom:1px solid #28394e;padding:10px 2px}tr td:first-child,tr th:first-child{text-align:left}
tbody tr:nth-child(2){color:#83f8de;font-weight:bold;background:#0e2d38}tbody tr:nth-child(4) td:last-child{color:#ffbf83}
.summary b{color:white}#deck{margin-top:6px}
@media screen and (max-width:420px){body{font-size:15px}main{padding:5px;gap:10px}section{padding:12px;border-radius:18px}.mast{font-size:10px}.row{padding:8px 8px 0}.view .row{padding:7px}.note,footer{font-size:13px}#key{font-size:13px}i{margin-right:6px}td,th{padding:10px 1px}.slide{margin-top:0}aside{padding:12px}}
@media screen and (min-width:840px){main{grid-template-columns:repeat(2,minmax(0,1fr));align-items:start}.summary{grid-column:auto}.columns{display:grid;grid-template-columns:1fr 1fr;gap:24px}}
@page{size:480px 1030px;margin:0}
@media print{
html,body{print-color-adjust:exact;-webkit-print-color-adjust:exact;background:#0a1627}
main{display:block;padding:0}section{border:0;border-radius:0;width:480px;height:1029px;padding:22px;break-after:page}
section:last-child{break-after:auto}nav,input,.interactive{display:none!important}
h1,h2{font-size:32px}p{font-size:17px}.close{margin:10px 0}.close .row{font-size:18px;padding:12px 13px 2px}
.close svg{padding-bottom:8px}.slide{border-bottom:1px solid #263d55;padding-bottom:6px}.view .row{padding:5px 10px;font-size:15px}.view{margin-bottom:6px}
#story{margin-bottom:7px}.view svg{height:108px}.note,footer{font-size:15px}aside{font-size:17px}h3{margin:13px 0 4px}section:nth-child(n+3) aside{padding:12px;font-size:16px}section:nth-child(n+3) td{padding:9px 2px}
}
</style></head>
<body><main>
<section>
${mast(1,'Геометрия')}
<h1>Что видно вдали</h1>
<p>Четыре варианта на одной дистанции. Справа указана высота цифр таймера относительно исходной.</p>
<div class="slide"><label for="range">До каждого объекта</label><output id="dist" for="range">225 м</output></div>
<input type="range" id="range" min="20" max="250" value="225" step="1" aria-label="Расстояние в метрах">
<nav id="near" aria-label="Дистанция">${[35,130,225].map(d=>'<button aria-pressed="'+(d===225)+'" data-d="'+d+'">'+d+' м</button>').join('')}</nav>
<div id="details">${drawDistances(225,titles,pr)}</div>
<aside><b>Я бы выбрал второй вариант.</b> С расстоянием меняется размер, а цифры и стрелки остаются прямыми. В пределах 35 м все четыре варианта совпадают.</aside>
<footer>Высота рассчитана в центре таймера. Значки увеличены. Читаемость на стекле ещё не проверяли.</footer>
</section>
<section>
${mast(2,'Кадры модели')}
<h2>Как меняется раскладка</h2>
<nav id="pick" aria-label="Эпизод">${examples.map((e,i)=>'<button aria-pressed="'+(i===0)+'" data-frame="'+i+'">'+e[2]+'</button>').join('')}</nav>
<div id="key">${caption(frames[0][0])}</div>
<p id="story">${examples[0][3]}</p>
<div id="deck">${drawFrames(frames[0],titles,pr)}</div>
<footer>Рамки взяты со стенда 728 × 190. Оранжевый контур отмечает пересечение. Значки условные.</footer>
</section>
<section class="summary">
${mast(3,'Результаты')}
<h2>Где выигрыш заметнее</h2>
<p>1 000 маршрутов, 6 936 манёвров. На дистанции 20–150 м проверили 275 665 моментов, из них 95 618 со светофором.</p>
<div class="series">
<div>
<h3>Карта под 55°, машина на 76 %</h3>
<table><thead><tr><th>Режим</th><th>Вместе<br>всего, %</th><th>Есть<br>таймер, %</th><th>Возвраты<br>знака</th></tr></thead><tbody>${modeRows}</tbody></table>
<p class="note">«Вместе» означает, что знак у поворота, нужные таймеры и полосы поместились без пересечений. В третьем столбце та же доля для моментов с таймером.</p>
<p class="note">Возврат — знак у поворота исчез и появился снова в пределах одного манёвра. Сумма по всем дистанциям 20–800 м. В пятом режиме размер меняется внутри прежнего места.</p>
</div>
</div>
<h3>Ближние и дальние повороты</h3>
<p>На 20–60 м уменьшение дало <strong>+0,93 п. п.</strong> На 151–245 м прибавка составила <strong>12,87 п. п.</strong> Вдали таймеры встречались реже.</p>
<aside><b>Важно удерживать знак на месте.</b> Уменьшение помогло на 649 маршрутах и ухудшило результат на 110. Наклон дал ещё 1 п. п. и сильнее сжал цифры.</aside>
<footer>Шаг 200 мс. Знаки 95 %, светофоры 60 %.</footer>
</section>
<section>
${mast(4,'Камера карты')}
<h2>Как влияет наклон карты</h2>
<p id="keyAngle">${caption(sampleAngles[0])}</p>
<div>${sampleAngles.map((f,i)=>'<div class="view"><div class="row"><b>'+[55,60,68][i]+'°</b><span class="'+(f[5]?'ok':'warn')+'">'+(f[5]?'Всё на месте':'Пересечение')+'</span></div>'+pr.scene(f,1)+'</div>').join('')}</div>
<div>
<h3>При уменьшении по расстоянию</h3>
<table><thead><tr><th>Карта / авто</th><th>Вместе<br>всего, %</th><th>Есть<br>таймер, %</th><th>Знак без<br>помех, %</th></tr></thead><tbody>${cRows}</tbody></table>
</div>
<aside><b>Начал бы с 55°.</b> На 68° сам знак виден чаще. Когда есть таймер, весь набор помещается реже.</aside>
<footer>Авто на 76 % от верха карты. Проекция условная.</footer>
</section>
</main>
<script>
const project=${project.toString()}, drawDistances=${drawDistances.toString()}, drawFrames=${drawFrames.toString()}, caption=${caption.toString()}
const titles=${JSON.stringify(titles)}, examples=${JSON.stringify(examples)}, frames=${JSON.stringify(frames)}, pr=project()
const el=id=>document.getElementById(id)
function distance(d){
 el('dist').textContent=d+' м'
 el('range').value=d
 el('details').innerHTML=drawDistances(d,titles,pr)
 for(const b of document.querySelectorAll('[data-d]'))b.setAttribute('aria-pressed',Number(b.dataset.d)===d)
}
el('range').oninput=()=>distance(Number(el('range').value))
for(const b of document.querySelectorAll('[data-d]'))b.onclick=()=>distance(Number(b.dataset.d))
for(const b of document.querySelectorAll('[data-frame]'))b.onclick=()=>{
 const i=Number(b.dataset.frame)
 el('key').textContent=caption(frames[i][0])
 el('story').textContent=examples[i][3]
 el('deck').innerHTML=drawFrames(frames[i],titles,pr)
 for(const e of document.querySelectorAll('[data-frame]'))e.setAttribute('aria-pressed',e===b)
}
</script></body></html>`
fs.writeFileSync(process.argv[3],html)
