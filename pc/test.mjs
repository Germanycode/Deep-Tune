// node pc/test.mjs
import fs from'node:fs';import assert from'node:assert';import{clean,cleanArtist}from'./titles.mjs';import{PlayQueue,SessionTimer,mp3Head,groupFor}from'./core.mjs';
const cases=JSON.parse(fs.readFileSync(new URL('../app/src/test/resources/titles.json',import.meta.url)));
const wrong=cases.map(([w,r,a])=>[w,clean(r,a),r]).filter(x=>x[0]!==x[1]);assert.deepEqual(wrong,[]);
assert.equal(cleanArtist('Hans Zimmer - Topic'),'Hans Zimmer');
for(const s of['Official Video.mp3','[HD].mp3','🎵🎵.mp3','...','( )','|||','-','#lofi.mp3'])assert(clean(s).trim(),s);

const ids=Array.from({length:1000},(_,i)=>'bai-'+i),q=new PlayQueue();q.setList(ids);q.jump('bai-5');q.changeShuffle(true);
const heard=new Set(['bai-5']);for(let i=0;i<999;i++){const p=q.peekNext();assert.equal(q.advance(),p);assert(!heard.has(p));heard.add(p)}
for(let i=0;i<3000;i++){const b=q.current;assert.notEqual(q.advance(),b)}
q.setList(['x']);assert.equal(q.advance(),'x');assert.equal(q.advance(),'x');q.setList([]);assert.equal(q.advance(),null);

const t=new SessionTimer();t.reset('interval',40,5,60);const ev=[];for(let s=1;s<=90*60;s++){const e=t.tick(1000);if(e)ev.push([s/60,e])}
assert.deepEqual(ev,[[40,'work'],[45,'break'],[85,'work'],[90,'break']]);
t.reset('count',1,1,10);assert.equal(t.fade(),1);for(let i=0;i<540;i++)t.tick(1000);assert(Math.abs(t.fade()-.4)<.01);assert.equal(t.tick(6e4),'done');assert.equal(t.fade(),0);

if(process.argv[2]){const b=new Blob([fs.readFileSync(process.argv[2])]);console.log(await mp3Head(b))}
for(const b of[[],[255,251],Array(9000).fill(255),[73,68,51,3,0,0,0,0,0,3,1,2,3]])assert.equal((await mp3Head(new Blob([Uint8Array.from(b)]))).title,'');

const dirs=['Nhac hoc','Ngủ','Deep Work','Thiền buổi tối','Thư giãn','light','Linh tinh'];
assert.deepEqual(['deep','learn','light','relax','med','sleep'].map(m=>groupFor(m,dirs)),['dir:Deep Work','dir:Nhac hoc','dir:light','dir:Thư giãn','dir:Thiền buổi tối','dir:Ngủ']);
assert.equal(groupFor('deep',['Deep Sleep','Highlight']),'all');assert.equal(groupFor('light',['Highlight']),'all');assert.equal(groupFor('sleep',['Deep Sleep','Deep Work']),'dir:Deep Sleep');
console.log('all good');
