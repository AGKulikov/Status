"""Generate a self-contained Russian-language browser view of the TSV reports."""
import csv, json
from pathlib import Path
home=Path(__file__).resolve().parent
def read(name):
    with (home/'results'/name).open() as f:
        return list(csv.DictReader(f,delimiter='\t'))
cols='ready60 ready150 packet150 cases133 total133 slow133 expired cut_success cut_error calls median_ms won lost ready300 clients reassert scans p95_ms slow_cases'.split()
data={}
for r in read('summary.tsv'):
    data.setdefault(r['suite'],{})[r['policy']]=[int(r[c] or -1) for c in cols]
names=dict(zip(data['main'],[
    'Текущая ветка Natro','Опрос GATT без паузы','Пропуск по CONNECTED','Shuangqiao','Android Sync','iPhone Bridge','Wear Bridge','ble_keeper',
    'Nordic · остановка','Nordic · ждать маяк','Поиск 5 с, затем 60 с','Прямой повтор','Пауза 3 с','Поиск 3 с','Поиск 5 с','Поиск 8 с','Поиск 15 с','Поиск 30 с',
    'Фоновое подключение','После отказа в фон','Фон до 3 с','Тишина до 32 с','Отсечка 15 с','Поиск 3 / 6 / 12 / 24 с','Интервал 5 с','Интервалы 5 / 8 / 12 с','Интервал 8 с',
    'Поиск в начале, затем 5 с','Пауза в начале, затем 5 с','Поиск в начале и после 133','Фон до 5 с','Фон до 8 с','Фон до 12 с','Фон до 20 с','Фон до 30 с',
    'Интервалы 8 / 12 / 16 с','Поиск и интервал 8 с','Поиск и 8 / 12 / 16 с','Интервалы 5 / 12 с','Поиск и 5 / 12 с'
],strict=True))
suites=dict(zip(data,[
    'Основная серия','Другой набор входов','Без объявлений iPhone','Все объявления доступны','Стек занят 4,2 с после 133','Фон доступен сразу','Фон не работает','Поздний ответ через 20–29,4 с',
    'Занятость от 0 до 7 с','Стек занят 7 с','Отмена удерживает стек','Сразу доступен','Стек занят 10 с','Первая задержка 6,5 с','Переменная задержка до 12 с','Контрольная серия'
],strict=True))
html="""<!doctype html><html lang="ru"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Natro · Сравнение ANCS на Android 9</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f2f5f7;color:#152e43;font:16px/1.48 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif}main{max-width:1220px;margin:auto;padding:28px 4vw 50px}
header{background:#102e43;color:white}header main{padding-block:29px}h1{font-size:clamp(26px,4vw,46px);margin:7px 0;letter-spacing:-.04em;line-height:1.13}
h2{font-size:21px;letter-spacing:-.025em;margin:19px 0 7px}b.tag{color:#76e3ca;font-size:12px;letter-spacing:.11em}
p{margin:6px 0 14px;max-width:85ch}header p{color:#ccdae5;margin-bottom:0}label{font-size:13px;font-weight:650}select,input{font:inherit;font-size:16px;background:white;border:1px solid #b1c2cf;color:#132c3b;padding:11px;width:100%;margin-top:5px;border-radius:8px;display:block}
.flex,.cards{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:13px}
.cards{grid-template-columns:repeat(4,minmax(0,1fr));margin:19px 0 10px}.cards div,section{background:white;border:1px solid #d5e0e5;border-radius:13px;padding:15px}
.cards small,.cards span{display:block;color:#567084;font-size:13px}.cards strong{font-size:28px;display:block;margin:4px 0;letter-spacing:-.02em}
section{margin-top:18px}section h2{margin-top:0}.scroll{overflow:auto;max-height:70vh;border-radius:9px;border:1px solid #d6e0e5;margin-top:12px}
table{width:100%;border-spacing:0;font:14px/1.3 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums;}
td,th{padding:10px 12px;text-align:right;background:white;border-bottom:1px solid #e6ecef;white-space:nowrap;cursor:pointer}
th{position:sticky;top:0;z-index:2;background:#e4edf1;color:#294c60;font-size:12px}th button{border:0;background:transparent;color:inherit;font:inherit;font-weight:bold;cursor:pointer;padding:0}
td:first-child,th:first-child{text-align:left;position:sticky;left:0;z-index:1;box-shadow:1px 0 #d9e3eb}
th:first-child{z-index:3}.sel td{background:#d7f4ec;font-weight:650}.base td{background:#e2eefc}.bar{position:relative;display:inline-block;width:96px;text-align:right;isolation:isolate}
.bar:before{content:'';position:absolute;inset:0 auto 0 0;width:var(--p);background:#8ad9c377;border-radius:3px;z-index:-1}
.note{font-size:14px;color:#516779}summary{font-weight:bold;cursor:pointer}details{margin-top:20px}a{color:#125d70}
@media(max-width:680px){main{padding:15px 13px 35px}.flex{grid-template-columns:1fr}.cards{grid-template-columns:repeat(2,minmax(0,1fr));gap:8px}.cards div,section{padding:11px}.cards strong{font-size:24px}td,th{padding:9px 7px;font-size:12px}th:first-child,td:first-child{white-space:normal;min-width:118px;max-width:130px}.bar{width:54px}.cards small,.cards span{font-size:12px}}
</style>
<header><main><b class="tag">NATRO &nbsp; / &nbsp; ANDROID 9 &nbsp; / &nbsp; KX11</b><h1>ANCS после обновления APK</h1><p>40 алгоритмов × 1 000 одинаковых для каждого входов × 16 серий. Виртуальное время, код Natro и модель Bluetooth. Измерений на автомобиле в этом опыте нет.</p></main></header>
<main><div class="flex"><label>Серия<select id="series"></select></label><label>Сравнить с текущей веткой Natro<select id="pick"></select></label></div>
<div class="cards" id="cards"></div>
<p id="line" class="note"></p>
<section><h2>Что означают результаты</h2><p id="descr"></p>
<p>Готовность требует подтверждения телефона, двух подписок и активации одного сеанса. Спустя секунду при наличии связи код Natro получает синтетическое событие и собирает ответ из двух частей. В таблице показан результат к 150-й секунде с момента замены APK.</p>
<p class="note">100 телефонов из 1 000 отсутствуют всё время, кроме серии «Сразу доступен». В основной серии 900 — максимум. Ошибок может быть больше 1 000 при повторах. Раннее закрытие до ожидаемого ответа может скрыть 133.</p></section>
<h2>Все варианты</h2>
<p class="note">Нажмите на заголовок, чтобы отсортировать, или выберите строку для сравнения. Справа есть дополнительные столбцы. Синим выделена база, зелёным — выбор.</p>
<div class="scroll"><table><thead id="head"></thead><tbody id="body"></tbody></table></div>
<details><summary>Как читать показатели</summary>
<p>Столбец «Событие» показывает число декодированных тестовых уведомлений. В графе «Есть 133» каждый сценарий учитывается один раз. «Всего 133» включает повторы. Долгий 133 пришёл более чем через 20 с от вызова прямого подключения. «Отмена успеха» учитывает закрытия до запланированного моделью успешного ответа. Этот клиент мог подключиться в следующей попытке. «Вызовы» суммируют открытия клиента и повторы на нём. Медиана считается только среди готовых сеансов.</p>
<p>Основная и контрольная серии специально содержат одинаковое число примеров десяти разных состояний. Реальные частоты в Geely неизвестны. Для сравнения зафиксировано общее окно старта 11 с. Учитывается работа запущенной службы. Получение системного события и физические передатчики не моделировались.</p>
</details><p class="note">12 декабря 2026 года · База 60bf7fc · <a href="https://github.com/AGKulikov/Status/tree/fix/ancs-package-update-133/docs/diagnostics/ble-2026-12-12/variants1000">Методика, исходники и сырые данные</a></p></main>
<script>
const [data,names,suites]=PARAMETERS;
const $=id=>document.getElementById(id);
function fill(el,d){Object.entries(d).forEach(([v,s])=>el.add(new Option(s,v)))}
fill($('series'),suites);fill($('pick'),names);$('pick').value='scan_mixed';
let sort=2,dir=-1;
const cols=[[-1,'Вариант'],[1,'Готово'],[2,'Событие'],[3,'Есть 133'],[4,'Всего 133'],[5,'Долгие 133'],[7,'Отмена успеха'],[9,'Вызовы'],[0,'Готово за 60 с'],[13,'За 300 с'],[10,'Медиана, с']];
const fmt=n=>n.toLocaleString('ru-RU'), diff=n=>n===0?'без изменений':(n>0?'+':'−')+fmt(Math.abs(n))+' к базе';
function draw(){
 const s=$('series').value,k=$('pick').value,t=data[s],r=t[k],base=t.natro;
 $('cards').innerHTML=[[1,'Готово к 150 с'],[2,'Событие принято'],[4,'Ответов 133'],[9,'Вызовов GATT']].map(([i,label])=>'<div><small>'+label+'</small><strong>'+fmt(r[i])+'</strong><span>'+diff(r[i]-base[i])+'</span></div>').join('');
 $('line').textContent='Относительно базы готовность появилась в '+r[11]+' случаях и потеряна в '+r[12]+'. Из '+r[9]+' вызовов открытий клиента было '+r[14]+', повторов на том же клиенте — '+r[15]+'.';
 $('descr').textContent=({main:'По 100 случаев штатного запуска, позднего ответа, быстрого 133, зависшего первого открытия, возвращения телефона, короткой доступности, пропавшего ответа, длительной занятости стека, отсутствия iPhone и сбоя подписки.',verification:'Новый набор входов. После каждого 133 время занятости меняется в пределах 0–12 с. В половине случаев отмена не сразу освобождает стек.',variable:'Случайный интервал 0–12 с после каждого 133. Отмена иногда оставляет стек занятым.',cancel_busy:'После ранней отмены слот занят до изначально ожидавшегося ответа. Это предположение проверяет цену преждевременного закрытия.',early:'Во всех случаях телефон доступен сразу. Сравнение цены задержки на исправной связи.'})[s]||'Условия серии «'+suites[s]+'». Модель проверяет чувствительность к этому условию. Параметры каждого опыта есть в исходных данных.';
 $('head').innerHTML='<tr>'+cols.map(([i,l])=>'<th><button data-sort="'+i+'">'+l+(i===sort?(dir<0?' ↓':' ↑'):'')+'</button></th>').join('')+'</tr>';
 let keys=Object.keys(t).sort((a,b)=>dir*(sort<0?names[a].localeCompare(names[b]):t[a][sort]-t[b][sort]));
 $('body').innerHTML=keys.map(a=>'<tr data-pick="'+a+'" class="'+(a===k?'sel':a==='natro'?'base':'')+'">'+cols.map(([i])=>'<td>'+(i<0?names[a]:i===2?'<span class="bar" style="--p:'+t[a][i]/10+'%">'+t[a][i]+'</span>':i===10?(t[a][i]<0?'—':(t[a][i]/1000).toFixed(1).replace('.',',')):fmt(t[a][i]))+'</td>').join('')+'</tr>').join('');
}
$('head').onclick=e=>{let b=e.target.closest('button');if(b){let v=+b.dataset.sort;dir=v===sort?-dir:v<0?1:-1;sort=v;draw()}};
$('body').onclick=e=>{let tr=e.target.closest('tr');if(tr){$('pick').value=tr.dataset.pick;draw()}};
$('series').onchange=$('pick').onchange=draw;draw();
</script></html>"""
(home/'Natro-ANCS-1000.html').write_text(html.replace('PARAMETERS',json.dumps([data,names,suites],ensure_ascii=False,separators=(',',':'))))
