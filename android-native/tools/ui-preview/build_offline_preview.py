"""Bundle current native UI captures into one completely offline HTML file."""
from pathlib import Path
import base64
import datetime
import hashlib
import json
import re
import shutil

ROOT = Path(__file__).resolve().parents[2]
CAPTURES = ROOT / "app/build/qa/full-ui"
OUTPUT_DIR = ROOT / "app/build/qa/offline-preview"
SCREENS = [
    ("首页", "home-guide", "跟天依跑"),
    ("首页", "home-follow", "天依跟你跑"),
    ("首页", "home-distance", "定距离跑"),
    ("首页", "home-timed", "定时跑"),
    ("首页", "target-distance", "距离目标设置"),
    ("首页", "target-time", "时间目标设置"),
    ("首页", "preparation", "热身与放松设置"),
    ("首页", "stage-ratios", "三阶段占比展开"),
    ("打卡与计划", "checkin", "运动打卡 · 上半部分"),
    ("打卡与计划", "checkin-bottom", "运动打卡 · 当日记录与计划"),
    ("打卡与计划", "plan-time", "每日计划 · 定时间"),
    ("打卡与计划", "plan-distance", "每日计划 · 定距离"),
    ("跑步", "run-preparing", "GPS 预热准备"),
    ("跑步", "run-calculating-tempo", "自动节拍计算 · 可取消的准备"),
    ("跑步", "run-warmup", "热身阶段"),
    ("跑步", "run-main", "主体阶段"),
    ("跑步", "run-cooldown", "放松阶段"),
    ("跑步", "run-paused", "暂停状态"),
    ("跑步", "run-more", "更多数据 · 指标"),
    ("跑步", "run-more-bottom", "更多数据 · 分段与 GPS"),
    ("跑步", "run-end", "结束目标训练确认"),
    ("跑步", "run-end-follow", "天依跟你跑 · 结束或先放松"),
    ("跑步", "run-finish", "训练完成 · 指标"),
    ("跑步", "run-finish-bottom", "训练完成 · 保存与恢复建议"),
    ("音乐", "music", "音乐与歌单列表"),
    ("音乐", "music-empty", "还没有歌单"),
    ("音乐", "playlist-create", "新建歌单"),
    ("音乐", "playlist", "歌单详情与导入"),
    ("音乐", "playlist-bottom", "歌单管理 · 名称与删除"),
    ("音乐", "playlist-empty", "空歌单与导入入口"),
    ("音乐", "playlist-delete", "删除歌单确认"),
    ("音乐", "player", "随身听播放器"),
    ("记录", "history", "跑步记录与本周分析"),
    ("记录", "history-total", "累计统计"),
    ("记录", "detail", "训练详情 · 指标"),
    ("记录", "detail-segments", "训练详情 · 分段与心率"),
    ("记录", "detail-bottom", "训练详情 · 恢复建议"),
    ("记录", "record-delete", "删除训练记录确认"),
    ("设置", "settings", "设置 · 分组入口"),
    ("设置", "settings-audio", "设置 · 音量与声音"),
    ("设置", "settings-bottom", "设置 · 更多与作者"),
    ("设置", "profile", "个人资料"),
    ("设置", "profile-bottom", "个人资料 · 保存"),
    ("设置", "background", "背景与毛玻璃"),
    ("设置", "background-bottom", "背景图库与图片导入"),
    ("设置", "bluetooth", "蓝牙心率设备"),
    ("设置", "training-tempo", "自定义最大节拍 BPM"),
    ("设置", "training-tempo-boost", "手动 BPM · 提高步频训练"),
    ("设置", "training-tempo-auto", "前五次跑步 · 自动 BPM"),
    ("设置", "training-tempo-auto-boost", "自动 BPM · 提高步频训练"),
    ("设置", "reminders", "心率与运动提醒"),
    ("设置", "reminders-custom", "自定义最大心率"),
    ("设置", "reminders-bottom", "补水与高温提醒"),
    ("设置", "encouragement", "随机鼓励与聊天频率"),
    ("设置", "tone", "节拍器音色"),
    ("设置", "health", "健康小知识"),
    ("设置", "about", "关于与作者信息"),
    ("设置", "backup", "备份与恢复"),
    ("其他", "intro", "首次使用说明"),
    ("其他", "streak-celebration", "连续五天祝贺弹窗"),
]

TEMPLATE = r'''<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'none'; font-src 'none'; base-uri 'none'">
<title>洛天依陪跑 · 当前 UI 完整预览</title>
<style>
:root{color-scheme:light;--ink:#253d50;--muted:#587387;--blue:#66ccff;--line:#d7e5ec}
*{box-sizing:border-box}body{margin:0;color:var(--ink);background:#edf4f8;font:14px/1.6 system-ui,"Microsoft YaHei",sans-serif}button,input{font:inherit}button{cursor:pointer}button:focus-visible,input:focus-visible,a:focus-visible{outline:3px solid #298ab5;outline-offset:3px}button{border:1px solid var(--line);background:#ffffffb8;color:var(--ink);border-radius:14px;padding:8px 14px}button:hover{background:white}button[aria-pressed=true]{background:#d3f0ff;border-color:#66ccff}header{padding:24px 30px 18px;border-bottom:1px solid white;background:#ffffff80}h1{margin:0;font-size:25px}header p{margin:8px 0 0;color:var(--muted);font-size:13px}.version{display:inline-block;padding:3px 10px;background:#d9f1ff;border-radius:20px;font-size:12px;vertical-align:middle;margin-left:10px}main{display:grid;grid-template-columns:250px minmax(0,1fr);min-height:calc(100vh - 128px)}aside{padding:18px 16px;border-right:1px solid var(--line);position:sticky;top:0;height:100vh;overflow:auto}input{width:100%;padding:10px 12px;border:1px solid var(--line);border-radius:14px;background:#fff;color:var(--ink)}nav{display:flex;gap:6px;flex-wrap:wrap;margin:14px 0}nav button{font-size:12px;padding:6px 10px}.item{display:block;width:100%;text-align:left;border-color:transparent;background:transparent;margin:3px 0;padding:8px 10px;font-size:13px}.item small{display:block;color:var(--muted);font-size:10px}.content{padding:22px 30px;min-width:0}.toolbar{display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin-bottom:18px}.toolbar h2{margin:0 auto 0 0;font-size:20px}.count{font-size:12px;color:var(--muted)}.stage{display:flex;gap:28px;align-items:flex-start;justify-content:center}.device{max-width:390px;width:100%;margin:0 auto;position:relative;border-radius:25px;overflow:hidden;border:1px solid #d7e5ec;box-shadow:0 14px 44px #25465c14;background:#dfeaf0}.device.dialog-image{background:linear-gradient(135deg,#a8bdc8,#d9d0be 60%,#adbfca);padding:20px}.device img{width:100%;height:auto;display:block;cursor:zoom-in}.hint{font-size:12px;color:var(--muted);margin:15px auto;text-align:center}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:22px;align-items:start}.card{padding:12px;border:1px solid white;border-radius:22px;background:#ffffff9e}.card h3{font-size:13px;margin:0 0 8px}.card img{width:100%;display:block;border-radius:17px;cursor:zoom-in}.card small{display:block;color:var(--muted);margin:5px 0}.empty{padding:40px;text-align:center;color:var(--muted)}footer{margin-top:24px;border-top:1px solid var(--line);padding-top:12px;color:var(--muted);font-size:12px}dialog{border:1px solid #fff;border-radius:22px;padding:14px;background:#eaf2f7;color:var(--ink);max-width:94vw;max-height:96vh}dialog::backdrop{background:#17354bc9}.zoomhead{display:flex;align-items:center;gap:12px;position:sticky;top:0;background:#eaf2f7;padding-bottom:10px}.zoomhead span{margin-right:auto}.zoomimage{display:block;max-width:86vw;height:auto;margin:auto}dialog button{white-space:nowrap}[hidden]{display:none!important}
@media(min-width:1100px){.content{max-width:1140px;margin:0 auto;width:100%}.device{max-width:390px}}@media(max-width:740px){header{padding:18px}h1{font-size:20px}.version{margin-left:0;display:table;margin-top:5px}main{display:block}aside{height:auto;position:static;border-right:0;border-bottom:1px solid var(--line);padding:12px 16px}#screenlist{display:flex;overflow-x:auto;gap:6px;max-height:112px}.item{width:auto;min-width:155px;margin:0}.content{padding:16px}.toolbar h2{font-size:17px;width:100%}.toolbar button{padding:6px 10px}.grid{grid-template-columns:repeat(auto-fill,minmax(155px,1fr));gap:12px}.device{max-width:390px}.zoomhead{flex-wrap:wrap}}
@media print{aside,.toolbar button,.hint{display:none}main{display:block}.content{padding:0}.grid{grid-template-columns:repeat(3,1fr)}.card{break-inside:avoid}.device{box-shadow:none}header{padding:8px}}
</style></head><body>
<header><h1>洛天依陪跑 · 当前 UI 完整预览 <span class="version">__VERSION__ · __COUNT__ 个画面</span></h1>
<p>首页、跑步、打卡、计划、音乐、记录与设置。所有图片已嵌入，可离线打开，也可直接转发这个 HTML 文件。</p></header>
<main><aside><label for="search">查找页面</label><input id="search" type="search" placeholder="例如：背景、暂停、歌单" autocomplete="off"><nav id="groups" aria-label="页面分类"></nav><div id="screenlist" aria-label="画面列表"></div></aside>
<section class="content"><div class="toolbar"><h2 id="title"></h2><span class="count" id="position"></span><button id="prev" aria-label="上一张">← 上一张</button><button id="next" aria-label="下一张">下一张 →</button><button id="mode" aria-pressed="false">全部展开</button><button id="zoom">放大查看</button></div><div id="single"><div class="device" id="device"><img id="screen" alt=""></div><p class="hint">从左侧切换画面，或按键盘 ← → 浏览；点击图片可放大。</p></div><div id="grid" class="grid" hidden></div>
<footer>基于 __VERSION__，包含自定义最大节拍、精简打卡与弹窗等未打包修改。画面由原生页面自动渲染，非手机实拍；运动记录、歌曲名称及个人资料为示例数据。较长页面分为上下画面，系统文件选择器和系统蓝牙设置不在应用页面预览范围内。整理日期：__DATE__。</footer></section></main>
<dialog id="lightbox"><div class="zoomhead"><span id="zoomtitle"></span><button id="zoomprev">←</button><button id="zoomnext">→</button><button id="close">关闭</button></div><img class="zoomimage" id="large" alt=""></dialog>
<script id="screens-data" type="application/json">__DATA__</script><script>
const screens=JSON.parse(document.getElementById('screens-data').textContent),$=id=>document.getElementById(id);
let current=0,group='全部',query='',expanded=false,visible=screens.map((_,i)=>i);
const categories=['全部',...new Set(screens.map(s=>s.group))];
function groups(){ $('groups').replaceChildren(...categories.map(name=>{let b=document.createElement('button');b.textContent=name;b.setAttribute('aria-pressed',name===group);b.onclick=()=>{group=name;groups();filter()};return b})); }
function filter(){visible=screens.map((s,i)=>({s,i})).filter(({s})=>(group==='全部'||s.group===group)&&(!query||(s.group+s.title).includes(query))).map(x=>x.i);if(!visible.includes(current))current=visible[0]??0;renderList();render();}
function renderList(){ $('screenlist').replaceChildren(...visible.map(i=>{let b=document.createElement('button');b.className='item';b.dataset.index=i;let a=document.createElement('small');a.textContent=screens[i].group;let t=document.createElement('span');t.textContent=screens[i].title;b.append(a,t);b.onclick=()=>select(i);return b})); }
function select(i){current=i;render();if($('lightbox').open)updateZoom();}
function render(){const s=screens[current],empty=!visible.length;$('title').textContent=empty?'没有匹配的页面':s.title;$('position').textContent=empty?'':`${visible.indexOf(current)+1} / ${visible.length}`;$('single').hidden=expanded||empty;$('grid').hidden=!expanded;$('zoom').hidden=expanded||empty;$('prev').disabled=$('next').disabled=visible.length<2;document.querySelectorAll('.item').forEach(b=>b.setAttribute('aria-pressed',+b.dataset.index===current));if(!empty){$('screen').src=s.image;$('screen').alt=s.title;$('device').classList.toggle('dialog-image',s.dialog);}if(expanded)renderGrid();}
function renderGrid(){ $('grid').replaceChildren(...visible.map(i=>{const s=screens[i],card=document.createElement('article'),title=document.createElement('h3'),cat=document.createElement('small'),img=document.createElement('img');card.className='card';title.textContent=s.title;cat.textContent=s.group;img.src=s.image;img.alt=s.title;img.loading='lazy';img.tabIndex=0;img.onclick=()=>{select(i);openZoom()};img.onkeydown=e=>{if(e.key==='Enter'){select(i);openZoom()}};card.append(cat,title,img);return card})); }
function step(d){if(!visible.length)return;select(visible[(visible.indexOf(current)+d+visible.length)%visible.length]);}
function updateZoom(){const s=screens[current];$('zoomtitle').textContent=s.title;$('large').src=s.image;$('large').alt=s.title;}
function openZoom(){if(!visible.length)return;updateZoom();$('lightbox').showModal();}
$('search').oninput=e=>{query=e.target.value.trim();filter()};$('prev').onclick=()=>step(-1);$('next').onclick=()=>step(1);$('zoomprev').onclick=()=>step(-1);$('zoomnext').onclick=()=>step(1);$('screen').onclick=$('zoom').onclick=openZoom;$('close').onclick=()=>$('lightbox').close();$('mode').onclick=()=>{expanded=!expanded;$('mode').textContent=expanded?'单张查看':'全部展开';$('mode').setAttribute('aria-pressed',expanded);render()};document.addEventListener('keydown',e=>{if(e.target.tagName==='INPUT')return;if(e.key==='ArrowLeft'){e.preventDefault();step(-1)}if(e.key==='ArrowRight'){e.preventDefault();step(1)}});groups();filter();
</script></body></html>'''


def main():
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    version = re.search(r'versionName = "([^"]+)"', gradle).group(1)
    date = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).strftime("%Y-%m-%d")
    data = []
    manifest = []
    for group, key, title in SCREENS:
        file = CAPTURES / f"{key}.png"
        raw = file.read_bytes()
        # Transparent dialog captures are shown on a neutral backing in the viewer.
        from PIL import Image
        with Image.open(file) as image:
            dialog = image.height < 800 or image.width < 380
        data.append(dict(group=group, key=key, title=title, dialog=dialog,
                         image="data:image/png;base64," + base64.b64encode(raw).decode("ascii")))
        manifest.append(dict(group=group, key=key, title=title, sha256=hashlib.sha256(raw).hexdigest()))
    page = TEMPLATE.replace("__VERSION__", version + " · 源码预览").replace("__COUNT__", str(len(data))).replace("__DATE__", date)
    page = page.replace("__DATA__", json.dumps(data, ensure_ascii=False).replace("<", "\\u003c"))
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    latest = OUTPUT_DIR / "界面预览.html"
    output = OUTPUT_DIR / f"当前UI完整预览-{version}-{date.replace('-', '')}.html"
    output.write_text(page, encoding="utf-8")
    shutil.copy2(output, latest)
    (output.with_suffix(".json")).write_text(json.dumps(dict(version=version, date=date,
        method="Native Compose views drawn by Robolectric", offline=True, embeddedImages=True,
        physicalDeviceCapture=False, screens=manifest), ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(dict(file=str(output), latest=str(latest),
        screens=len(data), bytes=output.stat().st_size), ensure_ascii=False))


if __name__ == "__main__":
    main()
