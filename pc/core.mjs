// The parts of the computer version that need no browser: song order, session timer, MP3 details.
// They follow PlayQueue.kt, SessionTimer.kt and Mp3Head.kt.

export class PlayQueue{
 constructor(){this.natural=[];this.order=[];this.set=new Set();this.current=null;this.shuffle=false}
 get size(){return this.natural.length}
 first(){return this.order[0]??null}
 setList(ids){
  if(ids.length===this.natural.length&&ids.every((x,i)=>x===this.natural[i]))return;
  this.natural=[...ids];this.set=new Set(ids);
  if(!this.shuffle){this.order=[...ids];return}
  const kept=this.order.filter(x=>this.set.has(x)),known=new Set(kept),from=kept.indexOf(this.current)+1;
  for(const id of ids)if(!known.has(id))kept.splice(from+Math.floor(Math.random()*(kept.length-from+1)),0,id);
  this.order=kept}
 changeShuffle(on){this.shuffle=on;this.order=[...this.natural];if(on)this.mix()}
 mix(){const r=this.natural.filter(x=>x!==this.current);
  for(let i=r.length-1;i>0;i--){const j=Math.floor(Math.random()*(i+1));[r[i],r[j]]=[r[j],r[i]]}
  if(this.set.has(this.current))r.unshift(this.current);this.order=r}
 jump(id){this.current=id;if(this.shuffle)this.mix()}
 peekNext(){const n=this.order.length;return n?this.order[(this.order.indexOf(this.current)+1)%n]:null}
 advance(){const next=this.peekNext();if(next===null)return null;
  const wrapped=this.order.indexOf(next)===0&&this.order.indexOf(this.current)===this.order.length-1;
  this.current=next;if(wrapped&&this.shuffle&&this.order.length>2)this.mix();return next}
 back(){const n=this.order.length;if(!n)return null;const i=this.order.indexOf(this.current);return this.current=this.order[i<=0?n-1:i-1]}
}

export class SessionTimer{
 reset(kind,work,brk,count){Object.assign(this,{kind,work:work*60e3,brk:brk*60e3,count:count*60e3,done:false,elapsed:0});
  this.phase=kind==='interval'?'work':kind==='count'?'count':'none';this.left=kind==='interval'?this.work:kind==='count'?this.count:0}
 get onBreak(){return this.phase==='break'}
 tick(dt){if(this.done||!(dt>0))return null;
  if(this.phase==='none'){this.elapsed+=dt;return null}
  this.left-=dt;if(this.left>0)return null;
  if(this.phase==='work'){this.phase='break';this.left=this.brk;return'work'}
  if(this.phase==='break'){this.phase='work';this.left=this.work;return'break'}
  this.left=0;this.done=true;return'done'}
 fade(){if(this.phase!=='count'||!this.count)return 1;const w=Math.min(3e5,this.count/4);return this.left>=w?1:Math.max(0,this.left/w)}
}

const BR1=[0,32,40,48,56,64,80,96,112,128,160,192,224,256,320,0],BR2=[0,8,16,24,32,40,48,56,64,80,96,112,128,144,160,0],RATE=[44100,48000,32000,0];
const sync=(b,i)=>(b[i]&127)<<21|(b[i+1]&127)<<14|(b[i+2]&127)<<7|b[i+3]&127;
const be=(b,i)=>((b[i]<<24|b[i+1]<<16|b[i+2]<<8|b[i+3])>>>0);
const latin=(b,a,n)=>String.fromCharCode(...b.subarray(a,a+n));
function tagText(b){
 if(b.length<2)return'';const e=b[0],d=b.subarray(1);
 const enc=e===3?'utf-8':e===2?'utf-16be':e===1?(d[0]===0xFE&&d[1]===0xFF?'utf-16be':'utf-16le'):'latin1';
 return new TextDecoder(enc).decode(d).replace(/^\uFEFF/,'').split('\0')[0].trim()}
// "file" is a File or Blob; only a few kilobytes are read, however long the song is.
export async function mp3Head(file){
 const read=async(a,n)=>new Uint8Array(await file.slice(a,a+n).arrayBuffer());
 let b=await read(0,65536),end=0,title='',artist='';
 if(b.length>10&&latin(b,0,3)==='ID3'){
  const v=b[3],flags=b[5],size=sync(b,6);end=10+size+(flags&16?10:0);
  let t=b.subarray(10,Math.min(b.length,10+size));
  if(flags&128&&v<4){const o=[];for(let i=0;i<t.length;i++){o.push(t[i]);if(t[i]===255&&t[i+1]===0)i++}t=Uint8Array.from(o)}
  const il=v===2?3:4,hl=v===2?6:10;let p=0;
  if(flags&64&&v>=3)p=v===4?sync(t,0):be(t,0)+4;
  while(p+hl<=t.length&&t[p]){
   const id=latin(t,p,il),n=v===2?t[p+3]<<16|t[p+4]<<8|t[p+5]:v===4?sync(t,p+4):be(t,p+4),a=p+hl;
   if(n<=0||n>t.length-a)break;
   if(id==='TIT2'||id==='TT2')title=tagText(t.subarray(a,a+n));else if(id==='TPE1'||id==='TP1')artist=tagText(t.subarray(a,a+n));
   p=a+n}
  b=end+8192<=b.length?b.subarray(end,end+8192):await read(end,8192)}
 return{title,artist,ms:length(b,file.size-end)}}
function length(b,bytes){
 for(let i=0;i+4<b.length;i++){
  if(b[i]!==255||(b[i+1]&0xE0)!==0xE0)continue;
  const ver=b[i+1]>>3&3,layer=b[i+1]>>1&3,br=(ver===3?BR1:BR2)[b[i+2]>>4],sr=RATE[b[i+2]>>2&3]/(ver===3?1:ver===2?2:4);
  if(ver===1||layer!==1||!br||!sr)continue;
  const mono=b[i+3]>>6===3,x=i+4+(ver===3?(mono?17:32):(mono?9:17));
  if(x+12<=b.length&&/^(Xing|Info)$/.test(latin(b,x,4))&&b[x+7]&1){const f=be(b,x+8);if(f)return f*(ver===3?1152:576)*1000/sr}
  return Math.max(0,bytes)*8/br}
 return 0}

// Which songs a mode plays until the person chooses: a subfolder named after the mode, otherwise all.
const plainText=s=>s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/đ/g,'d');
const WORDS={sleep:['deep sleep','sleep','ngu'],med:['meditate','meditation','thien'],deep:['deep work','deep','tap trung','focus'],
 light:['light work','light','nhe'],learn:['learning','learn','study','hoc'],relax:['relax','relaxing','thu gian','chill']};
export function groupFor(mode,dirs){
 const has=(d,w)=>(' '+plainText(d).replace(/[^\p{L}\p{N}]+/gu,' ')+' ').includes(' '+w+' ');
 for(const w of WORDS[mode]||[])for(const d of dirs)if(d&&has(d,w)&&!(mode!=='sleep'&&WORDS.sleep.some(x=>has(d,x))))return'dir:'+d;
 return'all'}
