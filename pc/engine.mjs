// The computer version's player. It answers the same calls as Engine.kt in the phone app
// (state, library, levels, cmd), so both use one page. Songs are played by the browser straight
// from the files in the folder the person connected: a file is read piece by piece while it plays.
// Without a folder, or when it cannot be used, the page's built-in music (gen.js) plays.
import{clean,basic,cleanArtist}from'./titles.mjs';
import{PlayQueue,SessionTimer,mp3Head,groupFor}from'./core.mjs';
/*CUES*/
const MODES={
 deep:{n:'Deep Work',g:'focus',rate:16,s:1,tm:'interval',work:40,brk:5,count:60},
 learn:{n:'Learning',g:'focus',rate:15,s:1,tm:'interval',work:25,brk:5,count:50},
 light:{n:'Light Work',g:'focus',rate:14,s:.9,tm:'interval',work:45,brk:10,count:60},
 relax:{n:'Relax',g:'relax',rate:10,s:.8,tm:'none',work:30,brk:5,count:30},
 med:{n:'Meditate',g:'med',rate:6,s:.7,tm:'count',work:30,brk:5,count:15},
 sleep:{n:'Deep Sleep',g:'sleep',rate:1,s:.6,tm:'count',work:30,brk:5,count:45}};
const DEPTH=[.12,.22,.36],TYPES=new Set(['mp3','m4a','aac','ogg','oga','opus','flac','wav','webm','mp4']);
const store={get(k,d){try{return JSON.parse(localStorage.getItem('dt-pc-'+k))??d}catch(e){return d}},set(k,v){try{localStorage.setItem('dt-pc-'+k,JSON.stringify(v))}catch(e){}}};
const clamp=(x,a,b)=>Math.max(a,Math.min(b,x)),num=(x,d)=>Number.isFinite(+x)?+x:d;

// ---------- settings
const set=Object.assign({mode:'deep',mod:{gen:true,folder:false},nel:{gen:1,folder:0},band:'mid',vol:.8,noise:.25,tex:'auto',one:false,shuffle:false,byMode:{},preferred:'gen',folder:'',last:'',lastPos:0},store.get('set',{}));
if(!MODES[set.mode])set.mode='deep';
const fav=new Set(store.get('fav',[])),names=store.get('names',{});
const keep=()=>store.set('set',set);
// Timer and song group the person chose, for each mode; until then the mode's suggestion.
const own=()=>set.byMode[set.mode]||(set.byMode[set.mode]={}),plan=()=>({tm:MODES[set.mode].tm,work:MODES[set.mode].work,brk:MODES[set.mode].brk,count:MODES[set.mode].count,...own()});

// ---------- songs
const queue=new PlayQueue(),timer=new SessionTimer(),handles=new Map();
let tracks=store.get('lib',[]),songs=new Map(),sorted=[],scanning=false,lost=false,ask=false,scanTurn=0,scannedAt=0,notice='',shown=null,root=null;
const order=new Intl.Collator('vi',{numeric:true,sensitivity:'base'});
const song=()=>{const s=songs.get(queue.current);if(s)shown=s;return shown&&shown.id===queue.current?shown:null};
function arrange(){
 const short=tracks.map(t=>clean(t.t||t.f,t.a)),times={};for(const n of short)times[n.toLowerCase()]=(times[n.toLowerCase()]||0)+1;
 const made=tracks.map((t,i)=>{const auto=times[short[i].toLowerCase()]===1?short[i]:basic(t.t||t.f)||short[i];
  return{id:t.i,dir:t.d,ms:t.l||0,name:names[t.i]||auto,original:auto,artist:cleanArtist(t.a||'')}});
 sorted=made.sort((a,b)=>order.compare(a.name,b.name));songs=new Map(sorted.map(s=>[s.id,s]))}
let filter='all',dirs=[];
const listed=f=>(f==='fav'?sorted.filter(s=>fav.has(s.id)):f.startsWith('dir:')?sorted.filter(s=>s.dir===f.slice(4)):sorted).map(s=>s.id);
function applyFilter(){filter=own().filter||groupFor(set.mode,dirs);let ids=listed(filter);if(!ids.length&&filter!=='all'){filter='all';ids=listed(filter)}queue.setList(ids);lineUp()}

// ---------- which music plays
let source='gen',genOn=false,genTurn=0,genInfo={name:'Deep Tune',kind:''};
const problem=()=>!set.folder?'':ask?'ask':lost?'lost':!scanning&&!tracks.length?'empty':'';
function chooseSource(){
 const now=set.preferred==='folder'&&set.folder&&!problem()?'folder':'gen';if(now===source)return;
 const going=wanted();if(source==='gen')genOn=false;else if(want){savePlace();want=false;cur.a.pause();rest()}
 source=now;applySound();if(going)play()}
function show(){arrange();dirs=[...new Set(sorted.map(s=>s.dir))];applyFilter();tellLibrary();chooseSource();publish()}

const DB=()=>new Promise((ok,no)=>{const r=indexedDB.open('deep-tune-pc',1);r.onupgradeneeded=()=>r.result.createObjectStore('kv');r.onsuccess=()=>ok(r.result);r.onerror=()=>no(r.error)});
const db=async(mode,f)=>{const d=await DB();try{return await new Promise((ok,no)=>{const r=f(d.transaction('kv',mode).objectStore('kv'));r.onsuccess=()=>ok(r.result);r.onerror=()=>no(r.error)})}finally{d.close()}};

function connect(r,name){root=r;set.folder=name;set.preferred='folder';for(const m of Object.values(set.byMode))delete m.filter;lost=ask=false;notice='';scanning=true;keep();chooseSource()}
async function pick(){
 if(!window.showDirectoryPicker)return pickPlain();
 let h;try{h=await window.showDirectoryPicker({id:'deep-tune',mode:'read',startIn:'music'})}
 catch(e){if(e.name==='AbortError')return;return pickPlain()}
 return attach(h)}
// A folder dropped onto the page works like one that was picked.
addEventListener('dragover',e=>e.preventDefault());
addEventListener('drop',async e=>{e.preventDefault();const i=[...e.dataTransfer.items].find(x=>x.kind==='file');if(!i||!i.getAsFileSystemHandle)return;
 const h=await i.getAsFileSystemHandle();if(h&&h.kind==='directory')attach(h)});
async function attach(h){
 connect(h,h.name);
 try{await db('readwrite',s=>s.put(h,'folder'))}catch(e){notice='Trình duyệt không nhớ được thư mục, lần sau bạn chọn lại nhé.'}
 scan()}
// For a browser without the folder permission: works the same, but is not remembered.
function pickPlain(){
 const i=document.createElement('input');i.type='file';i.multiple=true;i.webkitdirectory=true;
 i.onchange=()=>{if(!i.files.length)return;const f=[...i.files];connect(f,f[0].webkitRelativePath.split('/')[0]||'Thư mục nhạc');
  notice='Trình duyệt này không nhớ được thư mục, lần sau bạn chọn lại nhé.';scan()};
 i.click()}
let asked=false;
async function reopen(thenPlay){
 if(!root)return pick();asked=true;
 let p='denied';try{p=await root.requestPermission({mode:'read'})}catch(e){}
 if(p==='granted'){ask=false;scanning=!tracks.length;chooseSource();scan(thenPlay)}else{if(thenPlay)play();publish()}}
async function*walk(dir,path='',depth=0){
 for await(const[name,h]of dir.entries()){
  if(name.startsWith('.'))continue;const p=path?path+'/'+name:name;
  if(h.kind==='directory'){if(depth<6)try{yield*walk(h,p,depth+1)}catch(e){}}
  else if(TYPES.has(name.split('.').pop().toLowerCase()))yield[p,path,name,h]}}
function*plain(files){for(const f of files){const a=f.webkitRelativePath.split('/').slice(1),name=a.pop();
 if(!name.startsWith('.')&&TYPES.has(name.split('.').pop().toLowerCase()))yield[[...a,name].join('/'),a.join('/'),name,{getFile:async()=>f}]}}
async function scan(thenPlay){
 if(!root){chooseSource();return}const turn=++scanTurn,old=new Map(tracks.map(t=>[t.i,t]));scanning=true;publish();
 try{
  const found=[];for await(const[i,d,f,h]of Array.isArray(root)?plain(root):walk(root)){if(turn!==scanTurn)return;found.push({i,d,f,h})}
  handles.clear();for(const x of found)handles.set(x.i,x.h);
  const list=found.map(({i,d,f})=>{const o=old.get(i);return o?{...o}:{i,d,f,t:'',a:'',l:0}});
  let changed=list.length!==tracks.length||list.some((t,n)=>t.i!==tracks[n].i);
  if(!list.length)scanning=false;lost=false;
  if(changed){tracks=list;show()}else{chooseSource();publish()}
  if(thenPlay===true)play();
  let done=0,news=0;const check=async t=>{try{const f=await handles.get(t.i).getFile();
    if(t.r&&t.s===f.size&&t.m===f.lastModified)return;
    let x={title:'',artist:'',ms:0};if(/\.mp3$/i.test(t.f))x=await mp3Head(f);
    if(!x.ms)x.ms=await probe(f);
    Object.assign(t,{t:x.title,a:x.artist,l:Math.round(x.ms),s:f.size,m:f.lastModified,r:1});news++;changed=true}catch(e){}};
  const jobs=[...tracks];
  await Promise.all(Array.from({length:4},async()=>{while(jobs.length&&turn===scanTurn){await check(jobs.shift());if(++done%80===0&&news){news=0;show()}}}));
  if(turn!==scanTurn)return;
  scanning=false;scannedAt=Date.now();if(changed){show();store.set('lib',tracks)}else publish();
 }catch(e){if(turn===scanTurn){scanning=false;if(e.name==='NotAllowedError')ask=true;else lost=true;chooseSource();if(thenPlay===true)play();publish()}}}
const probe=f=>new Promise(ok=>{const a=new Audio(),u=URL.createObjectURL(f),end=v=>{clearTimeout(w);a.removeAttribute('src');URL.revokeObjectURL(u);ok(v)},w=setTimeout(()=>end(0),4000);
 a.preload='metadata';a.onloadedmetadata=()=>end(Number.isFinite(a.duration)?a.duration*1000:0);a.onerror=()=>end(0);a.src=u});

// ---------- sound
let ctx=null,N={},want=false,errors=0;
const mk=()=>{const a=new Audio();a.preload='auto';return{a,id:null,url:null}};
let cur=mk(),nxt=mk();
const G=v=>{const g=ctx.createGain();g.gain.value=v;return g},B=(t,f)=>{const b=ctx.createBiquadFilter();b.type=t;b.frequency.value=f;b.Q.value=0;return b};
const to=(p,v,tau=.04)=>p.setTargetAtTime(v,ctx.currentTime,tau);
function graph(){
 if(ctx)return;ctx=new AudioContext({latencyHint:'playback'});
 N.in=G(1);N.duck=G(1);N.master=G(0);N.noise=G(0);N.an=ctx.createAnalyser();N.an.fftSize=32768;
 // The song passes unchanged; the modulation takes a little away from its middle band.
 N.mid=G(0);N.full=G(0);const hp=B('highpass',200),lp=B('lowpass',1000);
 N.in.connect(N.duck);N.in.connect(hp).connect(lp).connect(N.mid).connect(N.duck);N.in.connect(N.full).connect(N.duck);
 N.osc=ctx.createOscillator();N.midA=G(0);N.fullA=G(0);N.osc.connect(N.midA).connect(N.mid.gain);N.osc.connect(N.fullA).connect(N.full.gain);N.osc.start();
 N.duck.connect(N.master);N.noise.connect(N.master);N.master.connect(N.an);N.master.connect(ctx.destination);
 for(const p of[cur,nxt])ctx.createMediaElementSource(p.a).connect(N.in);
 applySound();applyVolume()}
const TEX={pink:[5200,1],brown:[900,1.15],vinyl:[9000,.8],rain:[7000,1],ocean:[750,1.5]},texBufs={};
function texture(name){
 if(texBufs[name])return texBufs[name];
 const sr=ctx.sampleRate,len=sr*8,seam=sr>>1,buf=ctx.createBuffer(2,len,sr),R=Math.random;
 for(let c=0;c<2;c++){
  const b=new Float32Array(len+seam);let b0=0,b1=0,b2=0,b3=0,b4=0,b5=0,b6=0,last=0,soft=0;
  for(let i=0;i<b.length;i++){const x=R()*2-1;let y;
   if(name==='brown'||name==='ocean'){last=(last+.02*x)/1.02;y=last*3.5}
   else{b0=.99886*b0+x*.0555179;b1=.99332*b1+x*.0750759;b2=.969*b2+x*.153852;b3=.8665*b3+x*.3104856;b4=.55*b4+x*.5329522;b5=-.7616*b5-x*.016898;y=(b0+b1+b2+b3+b4+b5+b6+x*.5362)*.11;b6=x*.115926}
   if(name==='vinyl'){soft+=.2*(x-soft);y=soft*.05}if(name==='rain')y*=.55;b[i]=y}
  if(name==='vinyl')for(let i=0;i<b.length;i++)if(R()<.0004){const a=(.15+R()**3*.8)*(R()<.5?-1:1),L=8+Math.floor(R()*30);for(let k=0;k<L&&i+k<b.length;k++)b[i+k]+=a*Math.exp(-k/(L/4))}
  if(name==='rain')for(let i=0;i<b.length;i++)if(R()<.0022){const f=1500+R()*4500,a=.08+R()*.3,L=200+Math.floor(R()*700);for(let k=0;k<L&&i+k<b.length;k++)b[i+k]+=a*Math.sin(2*Math.PI*f*k/sr*(1+k/L*.3))*Math.exp(-k/(L/5))}
  const d=buf.getChannelData(c);let pk=1e-6;
  for(let i=0;i<len;i++){d[i]=b[i];if(i<seam){const w=i/seam*Math.PI/2;d[i]=b[i]*Math.sin(w)+b[len+i]*Math.cos(w)}pk=Math.max(pk,Math.abs(d[i]))}
  for(let i=0;i<len;i++)d[i]/=pk}
 return texBufs[name]=buf}
function applySound(){
 if(!ctx)return;const m=MODES[set.mode],d=set.mod.folder&&!timer.onBreak?DEPTH[set.nel.folder]*m.s:0,mid=set.band==='full'?0:d,full=d-mid;
 to(N.osc.frequency,m.rate);to(N.mid.gain,-mid/2);to(N.midA.gain,mid/2);to(N.full.gain,-full/2);to(N.fullA.gain,full/2);
 const t=source==='folder'&&TEX[set.tex]?set.tex:'none';
 if(N.tex!==t){const old=N.texStop;N.tex=t;N.texStop=null;if(old)old();
  if(t!=='none'){const s=ctx.createBufferSource(),g=G(0),f=B('lowpass',TEX[t][0]);s.buffer=texture(t);s.loop=true;s.connect(f).connect(g).connect(N.noise);s.start();to(g.gain,t==='ocean'?.55:1,.2);
   let l;if(t==='ocean'){l=ctx.createOscillator();l.frequency.value=.075;const a=G(.45);l.connect(a).connect(g.gain);l.start()}
   N.texStop=()=>{to(g.gain,0,.1);setTimeout(()=>{s.stop();if(l)l.stop();g.disconnect()},800)}}}
 to(N.noise.gain,t==='none'?0:set.noise*.3*TEX[t][1],.1)}
let duck=1;
const applyVolume=(tau=.05)=>{if(ctx){to(N.master.gain,set.vol*timer.fade(),tau)}};
const setDuck=(v,tau)=>{duck=v;if(ctx)to(N.duck.gain,v,tau)};

let cue=null;
async function announce(k,after){
 if(!ctx)return;stopCue();setDuck(.2,.12);const me=cue={after};
 try{const b=await ctx.decodeAudioData(Uint8Array.from(atob(CUES[k]),c=>c.charCodeAt(0)).buffer);if(cue!==me)return;
  const s=me.s=ctx.createBufferSource(),g=G(1.3);s.buffer=b;s.connect(g).connect(N.master);s.start(ctx.currentTime+.35);s.onended=()=>{if(cue===me){cue=null;setDuck(after,.6)}}}
 catch(e){if(cue===me){cue=null;setDuck(after,.6)}}}
function stopCue(){const c=cue;if(!c)return;cue=null;try{c.s&&c.s.stop()}catch(e){}setDuck(c.after,.1)}

const drop=p=>{if(p.url){p.a.pause();p.a.removeAttribute('src');p.a.load();URL.revokeObjectURL(p.url)}p.id=p.url=null;p.turn=(p.turn||0)+1};
async function put(p,id){
 drop(p);p.id=id;const turn=p.turn,h=handles.get(id);if(!h)throw new Error('missing');
 const f=await h.getFile();if(p.turn!==turn)return false;
 p.url=URL.createObjectURL(f);p.a.src=p.url;return true}
let loadTurn=0;
async function load(id,at,start){
 const turn=++loadTurn;want=start;
 if(nxt.id===id&&nxt.url){[cur,nxt]=[nxt,cur];drop(nxt)}
 else{try{if(!await put(cur,id))return}catch(e){if(turn===loadTurn)failed();return}}
 if(turn!==loadTurn)return;
 cur.a.currentTime=at/1000;savePlace(at);
 if(start)start_();lineUp();publish()}
function start_(){
 graph();ctx.resume();const p=cur;
 p.a.play().then(()=>publish()).catch(e=>{if(p!==cur||e.name==='AbortError')return;if(e.name==='NotAllowedError'){want=false;publish()}})}
// The next song is opened ahead, so one song follows the other at once.
let lineT=0;
function lineUp(){clearTimeout(lineT);lineT=setTimeout(async()=>{const id=queue.peekNext();
 if(!cur.id||!id||id===cur.id){if(nxt.id)drop(nxt);return}
 if(nxt.id===id)return;try{await put(nxt,id)}catch(e){drop(nxt)}},600)}
function failed(){
 const name=song()?.name||'';errors++;
 if(errors>5||errors>=queue.size){errors=0;want=false;drop(cur);notice='Không mở được nhạc trong thư mục. Bấm Quét lại hoặc chọn lại thư mục.';publish();scan();return}
 notice='Bỏ qua bài lỗi: '+name;const id=queue.advance();if(id)load(id,0,want)}
for(const p of[cur,nxt]){
 p.a.addEventListener('ended',()=>{if(p!==cur||source!=='folder')return;if(set.one){p.a.currentTime=0;p.a.play();return}notice='';const id=queue.advance();if(id)load(id,0,true)});
 p.a.addEventListener('error',()=>{if(p===cur&&p.url)failed();else if(p.url)drop(p)});
 // The browser or a headphone button can pause by itself.
 p.a.addEventListener('pause',()=>{if(p===cur&&source==='folder'&&want&&!p.a.ended&&p.url){want=false;stopCue();rest();savePlace();publish()}});
 p.a.addEventListener('play',()=>{if(p===cur&&source==='folder'&&!want){want=true;ctx&&ctx.resume();beat();publish()}});
 p.a.addEventListener('durationchange',()=>{if(p===cur)publish()})}
const wanted=()=>source==='gen'?genOn:want,playing=()=>source==='gen'?genOn:want&&!!cur.id;
// Windows shows its media card, and passes on the media keys, only for a playing media element.
// The built-in music has none, so a silent one runs beside it.
let hush=null;
function silent(on){
 if(!on){if(hush)hush.pause();return}
 if(!hush){const n=80000,b=new ArrayBuffer(44+n),v=new DataView(b),w=(o,t)=>[...t].forEach((c,i)=>v.setUint8(o+i,c.charCodeAt(0)));
  w(0,'RIFF');v.setUint32(4,36+n,true);w(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,8000,true);v.setUint32(28,8000,true);v.setUint16(32,1,true);v.setUint16(34,8,true);w(36,'data');v.setUint32(40,n,true);new Uint8Array(b,44).fill(128);
  hush=new Audio(URL.createObjectURL(new Blob([b],{type:'audio/wav'})));hush.loop=true}
 hush.play().catch(()=>{})}
const pos=()=>source==='gen'?0:cur.url?cur.a.currentTime*1000:set.last===queue.current?set.lastPos:0;
const dur=()=>source==='gen'?0:cur.url&&Number.isFinite(cur.a.duration)&&cur.a.duration>0?cur.a.duration*1000:song()?.ms||0;
function savePlace(at){if(!queue.current||source!=='folder')return;set.last=queue.current;set.lastPos=Math.round(at??pos());keep()}
let restT=0;const rest=()=>{clearTimeout(restT);restT=setTimeout(()=>{if(!wanted()&&ctx)ctx.suspend()},400)};

function play(){
 if(problem()==='ask'&&set.preferred==='folder'&&!asked)return reopen(true);
 notice='';if(timer.done)resetTimer();
 if(source==='gen'){genOn=true;graph();ctx.resume();silent(true);beat();return publish()}
 if(!cur.url){const id=songs.has(queue.current)?queue.current:queue.first();if(!id)return publish();
  const at=id===queue.current?pos():0;if(id!==queue.current)queue.jump(id);load(id,at,true)}
 else{want=true;start_()}
 beat();publish()}
function pause(){
 if(source==='gen'){genOn=false;silent(false);stopCue();rest();return publish()}
 want=false;cur.a.pause();stopCue();rest();savePlace();publish()}
const step=id=>{if(id){notice='';load(id,0,want)}};
const next=()=>{if(source==='gen'){genTurn++;publish()}else step(queue.advance())},prev=()=>source==='gen'?0:pos()>4000?seek(0):step(queue.back());
function choose(id){if(!songs.has(id)||source!=='folder')return;queue.jump(id);notice='';if(timer.done)resetTimer();load(id,0,true);beat()}
function seek(ms){if(source==='gen')return;const top=dur();ms=clamp(ms,0,top?Math.max(0,top-500):ms);if(cur.url)cur.a.currentTime=ms/1000;savePlace(ms);publish()}

// ---------- timer
let lastBeat=0,beats=0,beatT=0;
function beat(){
 clearTimeout(beatT);const now=performance.now(),dt=lastBeat?now-lastBeat:0;
 if(!wanted()){lastBeat=0;return}
 lastBeat=now;beatT=setTimeout(beat,250);
 if(source==='gen'||!cur.a.paused){
  if(cur.a.currentTime>5)errors=0;
  const e=timer.tick(dt);
  if(e==='work'){applySound();announce('work',.45)}else if(e==='break'){applySound();announce('brk',1)}else if(e==='done')return pause();
  if(timer.phase==='count')applyVolume(.2)}
 if(++beats%2===0&&!document.hidden&&window.__dtTick)window.__dtTick(tick());
 if(beats%4===0&&document.hidden&&window.__dtTick)window.__dtTick(tick());
 if(beats%40===0){savePlace();session()}}
function resetTimer(){const p=plan();timer.reset(p.tm,p.work,p.brk,p.count);stopCue();setDuck(1,.1);applySound();applyVolume()}

// ---------- media keys and the Windows media card
const COLORS={focus:['#ff7a50','#ffbd4a'],relax:['#3fd0bc','#62a8ff'],med:['#bea1ff','#ff8fcf'],sleep:['#8c9eff','#a678ff']},covers={};
function cover(g){
 if(covers[g])return covers[g];const c=document.createElement('canvas');c.width=c.height=512;const x=c.getContext('2d'),[a,b]=COLORS[g];
 x.fillStyle='#06080f';x.fillRect(0,0,512,512);const r=x.createRadialGradient(256,256,20,256,256,330);r.addColorStop(0,a+'66');r.addColorStop(1,'#06080f00');x.fillStyle=r;x.fillRect(0,0,512,512);
 const l=x.createLinearGradient(0,80,0,432);l.addColorStop(0,b);l.addColorStop(.5,a);l.addColorStop(1,b);x.strokeStyle=l;x.lineWidth=26;x.lineCap='round';x.beginPath();
 for(const[p,h]of[[96,40],[176,110],[256,170],[336,120],[416,46]]){x.moveTo(p,256-h);x.lineTo(p,256+h)}x.stroke();return covers[g]=c.toDataURL('image/png')}
let card='';
function session(){
 const ms=navigator.mediaSession,s=source==='gen'?{id:'',name:genInfo.name,artist:genInfo.kind}:song();if(!ms||!s)return;const m=MODES[set.mode],k=s.id+s.name+m.n;
 if(k!==card){card=k;ms.metadata=new MediaMetadata({title:s.name,artist:[s.artist,m.n].filter(Boolean).join(' · '),album:'Deep Tune',artwork:[{src:cover(m.g),sizes:'512x512',type:'image/png'}]})}
 ms.playbackState=playing()?'playing':'paused';
 const d=dur()/1000;if(!d)try{ms.setPositionState()}catch(e){}else try{ms.setPositionState({duration:d,position:clamp(pos()/1000,0,d),playbackRate:1})}catch(e){}}
if(navigator.mediaSession)for(const[a,f]of[['play',play],['pause',pause],['stop',pause],['nexttrack',next],['previoustrack',prev],['seekto',e=>seek(e.seekTime*1000)]])try{navigator.mediaSession.setActionHandler(a,f)}catch(e){}

// ---------- what the page asks for
const DO={toggle:()=>playing()?pause():play(),play,pause,next,prev,choose,pick,reopen,
 seek:a=>seek(num(a,0)),rescan(){notice='';scan()},
 shuffle(){set.shuffle=!set.shuffle;queue.changeShuffle(set.shuffle);lineUp()},one(){set.one=!set.one},
 filter(a){own().filter=a;applyFilter()},
 source(a){notice='';set.preferred=a==='folder'?'folder':'gen';if(a==='folder'&&ask)return reopen();if(a==='folder'&&problem())scan();chooseSource()},
 gen(a){genInfo=JSON.parse(a)},
 fav(a){const id=a||queue.current;if(!id)return;fav.delete(id)||fav.add(id);store.set('fav',[...fav]);if(filter==='fav')applyFilter();tellLibrary()},
 rename(a){const o=JSON.parse(a),s=songs.get(o.id);if(!s)return;const n=o.name.trim().slice(0,120);if(!n||n===s.original)delete names[o.id];else names[o.id]=n;store.set('names',names);show()},
 mode(a){if(!MODES[a])return;set.mode=a;resetTimer();applyFilter();
  // The new mode has its own songs: go straight to them.
  if(source==='folder'&&!queue.set.has(queue.current)){const id=queue.first();if(id){queue.jump(id);if(cur.url)load(id,0,want)}}},
 timer(a){own().tm=a;resetTimer()},
 minutes(a){const o=JSON.parse(a),m=own(),L={work:[5,180],brk:[1,60],count:[5,600]};for(const k in L)if(Number.isFinite(o[k]))m[k]=clamp(o[k],...L[k]);resetTimer()},
 mod(){set.mod[source]=!set.mod[source];applySound()},nel(a){set.nel[source]=clamp(num(a,0),0,2);applySound()},band(a){set.band=a;applySound()},tex(a){set.tex=a;applySound()},
 noise(a){set.noise=clamp(num(a,.25),0,1);applySound()},vol(a){set.vol=clamp(num(a,.8),0,1);applyVolume();keep();return true}};
const tick=()=>({pos:pos(),dur:dur(),phase:timer.phase,left:timer.left,el:timer.elapsed,done:timer.done,lvl:duck*timer.fade()});
function state(){const s=song(),m=MODES[set.mode];return{...set,...plan(),mod:set.mod[source],nel:set.nel[source],filter,source,problem:problem(),onBreak:timer.onBreak,genTurn,hasFolder:!!set.folder,scanning,notice,id:s?.id||'',name:s?.name||'',artist:s?.artist||'',fav:!!s&&fav.has(s.id),
 playing:playing(),total:tracks.length,queue:queue.size,g:m.g,rate:m.rate,imported:true,t:tick()}}
let pending=false;
function publish(){if(pending)return;pending=true;queueMicrotask(()=>{pending=false;session();window.__dtState&&window.__dtState()})}
const tellLibrary=()=>window.__dtLibrary&&window.__dtLibrary();
const wave=new Float32Array(32768);
window.DeepTunePC=true;
window.Android={state:()=>JSON.stringify(state()),
 library:()=>JSON.stringify({songs:sorted.map(s=>[s.id,s.name,s.artist,Math.round(s.ms/1000),s.dir,fav.has(s.id)?1:0,s.name!==s.original?s.original:'']),dirs:[...dirs].sort(order.compare)}),
 levels(n){if(!ctx)return'0'.repeat(n*2);N.an.getFloatTimeDomainData(wave);const k=wave.length/n;let o='';
  for(let i=0;i<n;i++){let p=0;for(let j=Math.floor(i*k),e=j+k;j<e;j+=4){const v=Math.abs(wave[j]);if(v>p)p=v}o+=String(Math.min(99,Math.floor(p*99))).padStart(2,'0')}return o},
 cmd(n,a){const f=DO[n];if(!f)return;if(f(a)!==true){keep();publish()}}};

// ---------- start
{const p=plan();timer.reset(p.tm,p.work,p.brk,p.count)}
queue.current=tracks.some(t=>t.i===set.last)?set.last:null;arrange();dirs=[...new Set(sorted.map(s=>s.dir))];applyFilter();if(set.shuffle)queue.changeShuffle(true);
ask=!!set.folder;chooseSource();
if(set.folder)(async()=>{
 try{root=await db('readonly',s=>s.get('folder'))}catch(e){}
 if(!root){ask=false;lost=true;chooseSource();return publish()}
 let p='prompt';try{p=await root.queryPermission({mode:'read'})}catch(e){}
 if(p==='granted'){ask=false;scanning=!tracks.length;chooseSource();scan()}publish()})();
addEventListener('visibilitychange',()=>{if(!document.hidden&&root&&!Array.isArray(root)&&!ask&&!scanning&&Date.now()-scannedAt>15e3)scan()});
addEventListener('pagehide',()=>savePlace());
