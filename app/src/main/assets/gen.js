// The built-in music of Deep Tune: composed as it plays, never twice the same, no audio files.
// The page starts and stops it through window.DeepTuneGen; the player decides when (see sync).
window.DeepTuneGen=(()=>{
const SC={aeo:[0,2,3,5,7,8,10],dor:[0,2,3,5,7,9,10],ion:[0,2,4,5,7,9,11],lyd:[0,2,4,6,7,9,11],mix:[0,2,4,5,7,9,10]};
const SCN={aeo:'minor',dor:'dorian',ion:'major',lyd:'lydian',mix:'mixolydian'};
const PR={aeo:[[0,5,2,6],[0,3,5,4],[0,5,3,6],[0,6,5,6],[5,6,0,0],[0,2,5,6]],dor:[[0,3,0,3],[0,6,3,0],[0,3,6,4],[0,1,3,0]],ion:[[0,5,3,4],[3,4,2,5],[0,3,5,4],[0,2,3,4],[3,0,4,5],[0,4,5,3]],lyd:[[0,1,0,1],[0,1,5,1],[0,6,1,0],[5,1,0,0]],mix:[[0,6,3,0],[0,3,6,3]]};
const NN=['C','C♯','D','E♭','E','F','F♯','G','A♭','A','B♭','B'];
const ADJ=['Quiet','Amber','Silver','Distant','Slow','Northern','Velvet','Hollow','Bright','Paper','Glass','Morning','Midnight','Inner','Low','Soft','Golden','Still'];
const NOUN=['Harbor','Circuit','Orbit','Field','River','Lantern','Signal','Garden','Tide','Canopy','Atlas','Ember','Window','Current','Meridian','Drift','Valley','Summit'];
const ST={
 electro:{lvl:1.23,n:'Electronic',d:'Năng lượng, beat đều, synth sáng',bpm:[112,128],ks:[8,12,16,4],sc:['aeo','dor'],keys:[45,47,48,50,52],ext:1,bars:2,pad:'saw5',padLvl:.85,arp:{i:'pluck',div:16,len:8,dens:.7},bass:{i:'sawBass',p:'off'},drums:'four',side:.18,color:9000,tex:'none',hum:.003},
 lofi:{lvl:0.7,n:'Lo-fi',d:'Ấm, thư thái, swing và tiếng đĩa than',bpm:[70,90],ks:[12,8],sc:['dor','aeo','ion'],keys:[45,48,50,52,53],ext:2,bars:2,pad:'ep',padLvl:1,bass:{i:'upright',p:'lofi'},drums:'boombap',swing:.3,wow:1,color:3800,motif:{i:'ep',p:.22,oct:12},tex:'none',hum:.01},
 piano:{lvl:0.68,n:'Piano',d:'Trong trẻo, không trống, như piano mộc',bpm:[60,110],ks:[8,12,16,4,6,1],sc:['ion','lyd','aeo'],keys:[48,50,52,53,55],ext:1,bars:2,pad:'warm',padLvl:.55,arp:{i:'piano',div:8,len:8,dens:1,style:'broken'},bass:{i:'piano',p:'root'},motif:{i:'piano',p:.15,oct:24},tex:'none',hum:.008},
 cine:{lvl:0.65,n:'Cinematic',d:'Cảm hứng, dây đàn dâng dần',bpm:[96,124],ks:[8,12],sc:['aeo','ion'],keys:[45,47,48,50,52],ext:0,bars:2,pad:'strings',padLvl:1,arp:{i:'ost',div:8,len:8,dens:1,style:'pedal'},bass:{i:'sub',p:'whole'},drums:'toms',motif:{i:'bell',p:.2,oct:24},tex:'none',hum:.004},
 minimal:{lvl:0.8,n:'Minimal',d:'Tối giản, marimba lệch nhịp, hợp đọc sâu',bpm:[112,128],ks:[8,12],sc:['dor','aeo'],keys:[45,47,50,52],ext:1,bars:4,pad:'glass',padLvl:.8,arp:{i:'mallet',div:16,len:12,dens:.5},bass:{i:'sub',p:'pulse'},drums:'shaker',tex:'none',hum:.003},
 ambient:{lvl:0.54,n:'Ambient',d:'Rộng, lơ lửng, chuông xa',bpm:[60,90],ks:[8,4,6,12,1],sc:['lyd','ion'],keys:[48,50,52,53,55],ext:2,bars:4,pad:'glass',padLvl:1,arp:{i:'bell',div:4,len:8,dens:.35},bass:{i:'sub',p:'whole'},tex:'none',hum:.01},
 drone:{lvl:0.78,n:'Drone',d:'Trầm, gần như đứng yên',bpm:[50,70],ks:[1,6,4,8],sc:['lyd','ion'],keys:[43,45,48],ext:0,bars:8,pad:'sine',padLvl:1,bass:{i:'sub',p:'whole'},tex:'none'},
 ocean:{lvl:0.64,n:'Sóng biển',d:'Pad mềm trên tiếng sóng',bpm:[50,80],ks:[1,8,4,6],sc:['ion','lyd'],keys:[48,50,53],ext:1,bars:8,pad:'glass',padLvl:.8,bass:{i:'sub',p:'whole'},tex:'ocean'},
 rain:{lvl:1.75,n:'Mưa',d:'Hợp âm ấm, piano thưa, tiếng mưa',bpm:[50,80],ks:[1,6,4,8],sc:['aeo','dor','ion'],keys:[45,48,50],ext:1,bars:4,pad:'warm',padLvl:.8,arp:{i:'piano',div:4,len:8,dens:.3,style:'broken'},tex:'rain',hum:.01}};
const MO={
 deep:{lvl:1,n:'Deep Work',g:'focus',tg:16,en:1,moods:['electro','lofi','piano','cine','minimal'],timer:'interval',work:35,brk:5,count:60,dep:1},
 learn:{lvl:1,n:'Learning',g:'focus',tg:15,en:.75,moods:['piano','lofi','minimal','ambient'],timer:'interval',work:25,brk:5,count:50,dep:1},
 light:{lvl:1,n:'Light Work',g:'focus',tg:14,en:.85,moods:['lofi','electro','cine'],timer:'interval',work:45,brk:10,count:60,dep:.9},
 relax:{lvl:0.85,n:'Relax',g:'relax',tg:10,en:.5,moods:['ambient','piano','lofi','ocean'],timer:'none',work:30,brk:5,count:30,dep:.8},
 med:{lvl:0.75,n:'Meditate',g:'med',tg:6,en:.3,moods:['ambient','drone','rain'],timer:'count',work:30,brk:5,count:15,dep:.7},
 sleep:{lvl:0.7,n:'Deep Sleep',g:'sleep',tg:1,en:.15,moods:['drone','ocean','rain','piano'],timer:'count',work:30,brk:5,count:45,dep:.6}};
const DEP=[.12,.22,.36];
const KEY='deeptune',def={moodBy:{},k:'auto',drums:true,tl:12,saved:[]};
let kept={...def};try{const o=JSON.parse(localStorage.getItem(KEY)||'{}');for(const k in def)if(o[k]!==undefined)kept[k]=o[k];if(o.v!==3)kept.k='auto'}catch(e){}
if(!Array.isArray(kept.saved))kept.saved=[];if(typeof kept.moodBy!=='object'||!kept.moodBy)kept.moodBy={};
const save=()=>{try{const o=JSON.parse(localStorage.getItem(KEY)||'{}');localStorage.setItem(KEY,JSON.stringify({...o,...kept,v:3}))}catch(e){}};
// "st" is what the player asks for (mode, volume, modulation, noise) together with what is kept here.
const st={mode:'deep',nel:1,mod:true,band:'mid',vol:.7,noise:.25,tex:'auto',get moodBy(){return kept.moodBy},get k(){return kept.k},get drums(){return kept.drums}};
const mood=()=>{const m=st.moodBy[st.mode];return MO[st.mode].moods.includes(m)?m:MO[st.mode].moods[0]};
const newSeed=()=>1+Math.floor(Math.random()*2147483000);
const mkRng=seed=>{let s=seed%2147483646+1;return()=>(s=s*16807%2147483647)/2147483647};
const mtof=m=>440*2**((m-69)/12);
let ctx=null,A={},S=null,playing=false,onBreak=false,lvl=1,cur={seed:newSeed()};

function tempo(mk,sk){const md=MO[mk],sy=ST[sk],mid=(sy.bpm[0]+sy.bpm[1])/2;let best=null;
 sy.ks.forEach((k,ki)=>{for(let b=sy.bpm[0];b<=sy.bpm[1];b++){const r=b/60*k,e=Math.abs(r-md.tg)/md.tg+Math.abs(b-mid)/600+ki*.01;if(!best||e<best.e)best={b,k,r,e}}});return best}
function makeTrack(seed){const r=mkRng(seed),sk=mood(),sy=ST[sk],tp=tempo(st.mode,sk),pick=a=>a[Math.floor(r()*a.length)];
 const sc=pick(sy.sc),key=pick(sy.keys),progs=[pick(PR[sc]),pick(PR[sc])];
 return{seed,sk,sc,key,bpm:tp.b,k:tp.k,progs,name:pick(ADJ)+' '+pick(NOUN),rnd:r}}
const kNow=tr=>st.k==='auto'?tr.k:+st.k;
function chord(sc,deg,ext){const s=SC[sc],o=[];for(let i=0;i<3+ext;i++){const x=deg+2*i;o.push(s[x%7]+12*Math.floor(x/7))}return o}
function voice(ch,key,center){const v=[...new Set(ch.map(x=>{let m=key+x;while(m<center-6)m+=12;while(m>=center+6)m-=12;return m}))];return v.sort((a,b)=>a-b)}

// ---------- audio graph
let X=null;
const G=(v=0)=>{const n=X.createGain();n.gain.value=v;return n};
const F=(t,f,q=.7071)=>{const n=X.createBiquadFilter();n.type=t;n.frequency.value=f;n.Q.value=q;return n};
const ch_=(...a)=>{for(let i=0;i<a.length-1;i++)a[i].connect(a[i+1]);return a[a.length-1]};
function build(){
 if(!ctx){try{ctx=new (window.AudioContext||window.webkitAudioContext)({latencyHint:'playback'})}catch(e){ctx=new (window.AudioContext||window.webkitAudioContext)()}}
 X=ctx;A={nb:{}};
 A.master=G(st.vol*lvl);A.comp=ctx.createDynamicsCompressor();A.comp.threshold.value=-18;A.comp.knee.value=10;A.comp.ratio.value=4;A.comp.attack.value=.005;A.comp.release.value=.2;
 A.out=ctx.createAnalyser();A.out.fftSize=32768;
 A.lim=ctx.createDynamicsCompressor();A.lim.threshold.value=-4;A.lim.knee.value=0;A.lim.ratio.value=20;A.lim.attack.value=.002;A.lim.release.value=.1;
 ch_(A.master,F('highpass',28),A.comp,A.lim,ctx.destination);A.lim.connect(A.out);
 A.music=G(1);A.music.connect(A.master);
 A.mIn=G(1.15);A.splitIn=G(1);A.fullIn=G(0);A.sum=G(1);
 A.mIn.connect(A.splitIn);A.mIn.connect(A.fullIn);
 A.modMid=G(1);A.modFull=G(1);
 ch_(A.splitIn,F('lowpass',200),F('lowpass',200),A.sum);
 ch_(A.splitIn,F('highpass',200),F('highpass',200),F('lowpass',1000),F('lowpass',1000),A.modMid,A.sum);
 ch_(A.splitIn,F('highpass',1000),F('highpass',1000),A.sum);
 ch_(A.fullIn,A.modFull,A.sum);
 A.lfoAmt=G(0);A.lfoAmt.connect(A.modMid.gain);A.lfoAmt.connect(A.modFull.gain);
 A.color=F('lowpass',11000,.5);A.hishelf=F('highshelf',6000);A.hishelf.gain.value=-3.5;
 A.lowcut=F('highpass',matchMedia('(pointer:coarse)').matches?90:45);A.lowshelf=F('lowshelf',120);A.lowshelf.gain.value=-4;
 ch_(A.sum,A.color,A.lowcut,A.lowshelf,A.hishelf,A.music);
 A.texF=F('lowpass',5000);A.texAmp=G(1);A.noiseG=G(0);ch_(A.texF,A.texAmp,A.noiseG,A.master);
 const sr=ctx.sampleRate,RR=mkRng(777),w=ctx.createBuffer(1,sr,sr),wd=w.getChannelData(0);for(let i=0;i<sr;i++)wd[i]=RR()*2-1;A.white=w;
}
// The voices of one chunk: buses, tape wobble, echo and reverb, built inside an offline render.
const IRS={};
function irFor(sr){if(IRS[sr])return IRS[sr];const len=Math.floor(sr*2.2),ir=X.createBuffer(2,len,sr),RR=mkRng(4242);
 for(let c=0;c<2;c++){const d=ir.getChannelData(c);for(let i=0;i<len;i++)d[i]=(RR()*2-1)*Math.exp(-i/sr*2.6)*(1-Math.exp(-i/sr*60))}return IRS[sr]=ir}
function buildVoices(out,s){
 const V={},sy=s.sy;V.mIn=G(1);
 if(sy.wow){const wow=X.createDelay(.05);wow.delayTime.value=.006;const wa=G(.0011),wl=X.createOscillator(),ph=2*Math.PI*.55*s.base;wl.frequency.value=.55;wl.setPeriodicWave(X.createPeriodicWave(new Float32Array([0,Math.sin(ph)]),new Float32Array([0,Math.cos(ph)]),{disableNormalization:true}));wl.connect(wa);wa.connect(wow.delayTime);wl.start(0);V.mIn.connect(wow);wow.connect(out)}else V.mIn.connect(out);
 const rev=X.createConvolver();rev.buffer=irFor(X.sampleRate);const send=G(1);send.channelCount=1;send.channelCountMode='explicit';ch_(send,F('highpass',250),rev,G(.4),V.mIn);
 V.pad=G(1);V.pad.connect(V.mIn);ch_(V.pad,G(.55),send);
 V.arp=G(1);V.arp.connect(V.mIn);ch_(V.arp,G(.45),send);
 const dl=X.createDelay(2);dl.delayTime.value=60/s.tr.bpm*.75;const fb=G(.3);ch_(V.arp,dl,fb,dl);ch_(dl,F('lowpass',2600),G(.2),V.mIn);
 return V;
}
const NB={};
function texBuf(type){
 if(NB[type])return NB[type];const RR=mkRng(type.length*991+17);
 const sr=ctx.sampleRate,len=sr*8,b=ctx.createBuffer(2,len,sr);
 for(let c=0;c<2;c++){const d=b.getChannelData(c);let b0=0,b1=0,b2=0,b3=0,b4=0,b5=0,b6=0,last=0,lp=0,pk=1e-6;
  for(let i=0;i<len;i++){const x=RR()*2-1;let y;
   if(type==='brown'||type==='ocean'){last=(last+.02*x)/1.02;y=last*3.5}
   else{b0=.99886*b0+x*.0555179;b1=.99332*b1+x*.0750759;b2=.969*b2+x*.153852;b3=.8665*b3+x*.3104856;b4=.55*b4+x*.5329522;b5=-.7616*b5-x*.016898;y=(b0+b1+b2+b3+b4+b5+b6+x*.5362)*.11;b6=x*.115926}
   if(type==='vinyl'){lp+=.2*(x-lp);y=lp*.05}
   if(type==='rain')y*=.55;
   d[i]=y}
  if(type==='vinyl'){for(let i=0;i<len;i++){if(RR()<.0004){const a=(.15+RR()**3*.8)*(RR()<.5?-1:1),L=8+Math.floor(RR()*30);for(let k=0;k<L&&i+k<len;k++)d[i+k]+=a*Math.exp(-k/(L/4))}}}
  if(type==='rain'){for(let i=0;i<len;i++){if(RR()<.0022){const f=1500+RR()*4500,a=.08+RR()*.3,L=200+Math.floor(RR()*700);for(let k=0;k<L&&i+k<len;k++)d[i+k]+=a*Math.sin(2*Math.PI*f*k/sr*(1+k/L*.3))*Math.exp(-k/(L/5))}}}
  for(let i=0;i<len;i++)pk=Math.max(pk,Math.abs(d[i]));for(let i=0;i<len;i++)d[i]/=pk;
  const f=Math.floor(sr*.08);for(let i=0;i<f;i++){d[i]*=i/f;d[len-1-i]*=i/f}}
 return NB[type]=b;
}
const TEXF={pink:5200,brown:900,vinyl:9000,rain:7000,ocean:750},TEXL={pink:1,brown:1.15,vinyl:.8,rain:1,ocean:1.5};
const texType=()=>st.tex==='auto'?ST[mood()].tex:st.tex;
function startTex(){
 const ty=texType();if(A.texType===ty&&A.texSrc)return applyTexLvl();
 stopTex();A.texType=ty;if(ty==='none')return;
 const s=ctx.createBufferSource();s.buffer=texBuf(ty);s.loop=true;s.connect(A.texF);s.start();A.texSrc=s;
 A.texF.frequency.setValueAtTime(TEXF[ty],ctx.currentTime);A.texAmp.gain.setValueAtTime(1,ctx.currentTime);
 if(ty==='ocean'){const l=ctx.createOscillator();l.frequency.value=.075;const a=G(.45),b=G(380);l.connect(a);a.connect(A.texAmp.gain);l.connect(b);b.connect(A.texF.frequency);A.texAmp.gain.setValueAtTime(.55,ctx.currentTime);l.start();A.texLfo=l}
 applyTexLvl();
}
function stopTex(){if(A.texSrc){try{A.texSrc.stop()}catch(e){}A.texSrc.disconnect();A.texSrc=null}if(A.texLfo){A.texLfo.stop();A.texLfo.disconnect();A.texLfo=null}A.texType=null}
function applyTexLvl(){if(!ctx||!A.noiseG)return;const ty=texType();A.noiseG.gain.setTargetAtTime(ty==='none'?0:st.noise*.2*(TEXL[ty]||1),ctx.currentTime,.1)}
const depthNow=()=>st.mod&&!onBreak?DEP[st.nel]*MO[st.mode].dep:0;
function applyDepth(){if(!ctx||!A.modMid)return;const d=depthNow(),t=ctx.currentTime;
 A.modMid.gain.setTargetAtTime(1-d/2,t,.05);A.modFull.gain.setTargetAtTime(1-d/2,t,.05);A.lfoAmt.gain.setTargetAtTime(d/2,t,.05)}
function applyBand(){if(!ctx||!A.splitIn)return;const t=ctx.currentTime,m=st.band==='mid';
 A.splitIn.gain.setTargetAtTime(m?1:0,t,.05);A.fullIn.gain.setTargetAtTime(m?0:1,t,.05)}

// ---------- instruments (rendered once into sample buffers, then played back cheaply)
function O(type,f,t,end,dest,det=0){const o=X.createOscillator();o.type=type;o.frequency.value=f;if(det)o.detune.value=det;o.connect(dest);o.start(t);o.stop(end);return o}
function pan(dest,p){if(!X.createStereoPanner||!p)return dest;const n=X.createStereoPanner();n.pan.value=Math.max(-1,Math.min(1,p));n.connect(dest);return n}
function envX(g,t,att,v,tau,dur,rel){g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v,t+att);g.gain.setTargetAtTime(0,t+att,tau);const r=t+Math.max(att,dur);g.gain.setValueAtTime(v*Math.exp(-(r-t-att)/tau),r);g.gain.setTargetAtTime(0,r,rel);return r+rel*6+.05}
function envP(g,t,att,v,dur,rel){const h=t+Math.max(att,dur);g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v,t+att);g.gain.setValueAtTime(v,h);g.gain.linearRampToValueAtTime(0,h+rel);return h+rel+.05}
function fm(t,f,dur,v,dest,o){const e=G(),c=X.createOscillator(),m=X.createOscillator(),mg=G();
 c.frequency.value=f;m.frequency.value=f*o.ratio;mg.gain.setValueAtTime(f*o.i0,t);mg.gain.exponentialRampToValueAtTime(Math.max(.5,f*o.i1),t+o.it);
 m.connect(mg);mg.connect(c.frequency);c.connect(e);e.connect(dest);const end=envX(e,t,o.att||.004,v,o.tau,dur,o.rel||.12);c.start(t);m.start(t);c.stop(end);m.stop(end);return end}
const spread=m=>(((m*37)%13)/12-.5);
const INS={
 ep(t,m,d,v,dest){const f=mtof(m),p=pan(dest,(m-62)/36);fm(t,f,d,v*.42,p,{ratio:1,i0:2.2,i1:.25,it:.7,tau:1.2,rel:.22});fm(t,f,Math.min(d,.15),v*.07,p,{ratio:3.5,i0:1.4,i1:.02,it:.12,tau:.16,rel:.05})},
 piano(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',2400);lp.connect(pan(dest,(m-60)/40));const tau=Math.max(.45,2.4-(m-36)*.035);fm(t,f,d,v*.42,lp,{ratio:1,i0:1.3,i1:.1,it:.35,tau,rel:.3});fm(t,f*2,d,v*.07,lp,{ratio:1,i0:.6,i1:.05,it:.2,tau:tau*.5,rel:.2})},
 mallet(t,m,d,v,dest){fm(t,mtof(m),.06,v*.36,pan(dest,spread(m)*.7),{ratio:4,i0:1.7,i1:.05,it:.06,tau:.22,rel:.1})},
 bell(t,m,d,v,dest){fm(t,mtof(m),.1,v*.11,pan(dest,spread(m)*.9),{ratio:3.5,i0:2.1,i1:.35,it:1.4,tau:1.6,rel:.5})},
 pluck(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',2000,1.6),e=G();lp.frequency.setValueAtTime(2000,t);lp.frequency.exponentialRampToValueAtTime(450,t+.22);lp.connect(e);e.connect(pan(dest,spread(m)*.7));const end=envX(e,t,.004,v*.05,.16,.05,.1);O('sawtooth',f,t,end,lp,-6);O('sawtooth',f,t,end,lp,6)},
 ost(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',1500,1),e=G();lp.frequency.setValueAtTime(1500,t);lp.frequency.exponentialRampToValueAtTime(600,t+.15);lp.connect(e);e.connect(dest);const end=envX(e,t,.012,v*.06,.13,.06,.06);O('sawtooth',f,t,end,lp,-7);O('sawtooth',f,t,end,lp,7)},
 sawBass(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',900,2),e=G();lp.frequency.setValueAtTime(900,t);lp.frequency.exponentialRampToValueAtTime(220,t+.18);lp.connect(e);e.connect(dest);const end=envX(e,t,.005,v*.1,.35,d,.05);O('sawtooth',f,t,end,lp);const sg=G(.6);sg.connect(e);O('sine',f,t,end,sg)},
 upright(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',650),e=G();lp.connect(e);e.connect(dest);const end=envX(e,t,.01,v*.16,.45,d,.08);O('sine',f,t,end,lp);O('triangle',f,t,end,lp)},
 sub(t,m,d,v,dest){const f=mtof(m),lp=F('lowpass',220),e=G();lp.connect(e);e.connect(dest);const end=envX(e,t,.02,v*.13,.25,d,.06);O('sine',f,t,end,lp);O('triangle',f,t,end,lp)}};
const TAIL={ep:1.5,piano:2,mallet:.9,bell:3.4,pluck:.8,ost:.5,sawBass:.45,upright:.7,sub:.5};
const PADS={
 saw5:{att:.8,rel:1.6,lp:1500,lo:.55,hp:150,osc:[['sawtooth',-9,-.6],['triangle',-4,-.2],['sawtooth',0,0,.8],['triangle',4,.2],['sawtooth',9,.6]]},
 strings:{att:1.6,rel:2.8,lp:1700,lo:.6,hp:180,vib:4.5,osc:[['sawtooth',-8,-.5],['sawtooth',0,0],['sawtooth',8,.5]]},
 warm:{att:1,rel:2,lp:1300,lo:.6,hp:80,osc:[['triangle',-6,-.4],['triangle',6,.4],['sawtooth',0,0,.35]]},
 glass:{att:2.8,rel:4.8,lp:3400,lo:.75,hp:120,osc:[['sine',-4,-.5],['sine',4,.5],['triangle',0,0,.25,12]]},
 sine:{att:4,rel:6,lp:1500,lo:1,hp:40,osc:[['sine',-3,-.3],['sine',3,.3]]}};
// one sustained, loopable tone per pad note; bright and dark versions are crossfaded live to sweep the tone
function padRaw(kind,m,bright,out,len){const p=PADS[kind],hp=F('highpass',p.hp),lp=F('lowpass',bright?p.lp:p.lp*p.lo,.6),g=G(.16/Math.sqrt(p.osc.length));
 hp.connect(lp);lp.connect(g);g.connect(out);let vg=null;
 if(p.vib){const vb=X.createOscillator();vb.frequency.value=p.vib;vg=G(7);vb.connect(vg);vb.start(0);vb.stop(len)}
 const pans={};for(const[ty,det,pn,gm=1,oc=0]of p.osc){const gg=G(gm),o=O(ty,mtof(m+oc),0,len,gg,det);gg.connect(pans[pn]||(pans[pn]=pan(hp,pn)));if(vg)vg.connect(o.detune)}}
function nz(t,v,type,f,tau,q,out){const s=X.createBufferSource(),fl=F(type,f,q||.7),e=G();s.buffer=A.white;s.connect(fl);fl.connect(e);e.connect(out);e.gain.setValueAtTime(v,t);e.gain.setTargetAtTime(0,t+.001,tau);s.start(t,Math.random()*.4);s.stop(t+tau*8+.02)}
function tone(t,f,v,tau,out){const e=G(),o=X.createOscillator();o.frequency.value=f;o.connect(e);e.connect(out);e.gain.setValueAtTime(v,t);e.gain.setTargetAtTime(0,t+.001,tau);o.start(t);o.stop(t+tau*8+.02)}
function kickSyn(soft,out){const e=G(),o=X.createOscillator();o.frequency.setValueAtTime(soft?110:150,0);o.frequency.exponentialRampToValueAtTime(soft?48:44,soft?.09:.11);o.connect(e);
 if(soft){const lp=F('lowpass',2500);e.connect(lp);lp.connect(out)}else{e.connect(out);nz(0,.1,'highpass',3000,.004,.7,out)}
 e.gain.setValueAtTime(.36,0);e.gain.exponentialRampToValueAtTime(.0001,soft?.3:.38);o.start(0);o.stop(.45)}
const DRS={
 kick:[.5,o=>kickSyn(false,o)],kickS:[.4,o=>kickSyn(true,o)],
 clap:[.4,o=>{for(let i=0;i<3;i++)nz(i*.011,i===2?.5:.3,'bandpass',1300,i===2?.06:.008,.9,o)}],
 snare:[.6,o=>{nz(0,.32,'bandpass',2400,.07,.6,o);tone(0,190,.18,.05,o)}],
 hat:[.15,o=>nz(0,.22,'highpass',8000,.015,.7,o)],hatO:[.6,o=>nz(0,.22,'highpass',8000,.07,.7,o)],
 shaker:[.3,o=>nz(0,.28,'bandpass',5800,.035,1.4,o)],
 rim:[.12,o=>{tone(0,1700,.1,.012,o);nz(0,.12,'bandpass',3000,.01,2,o)}],
 tom:[1.4,o=>{const e=G(),os=X.createOscillator();os.frequency.setValueAtTime(100,0);os.frequency.exponentialRampToValueAtTime(68,.3);os.connect(e);e.connect(o);e.gain.setValueAtTime(.42,0);e.gain.setTargetAtTime(0,.005,.22);os.start(0);os.stop(1.4);nz(0,.1,'lowpass',500,.04,.7,o)}]};

// ---------- sample cache
const cache=new Map(),PADSR=32000,LOOP=3,XF=.4;
let COLLECT=null;
async function offline(sec,rate,draw){const oc=new OfflineAudioContext(2,Math.max(1,Math.ceil(sec*rate)),rate),prev=X;X=oc;try{draw(oc.destination)}finally{X=prev}return oc.startRendering()}
function loopify(b){const r=b.sampleRate,L=Math.floor(LOOP*r),F_=Math.floor(XF*r),out=new AudioBuffer({length:L,numberOfChannels:2,sampleRate:r});
 for(let c=0;c<2;c++){const a=b.getChannelData(c),y=out.getChannelData(c);for(let i=0;i<L;i++)y[i]=a[i];for(let i=0;i<F_;i++){const w=i/F_;y[i]=a[i]*Math.sqrt(w)+a[L+i]*Math.sqrt(1-w)}}return out}
const RATE={piano:32000,ep:32000,upright:32000,sub:32000,sawBass:32000,ost:32000,pluck:32000,mallet:32000,bell:32000};
function trim(b){let last=0;for(let c=0;c<b.numberOfChannels;c++){const d=b.getChannelData(c);for(let i=d.length-1;i>last;i--)if(Math.abs(d[i])>1e-4){last=i;break}}
 const L=Math.min(b.length,last+64);if(L>b.length*.9)return b;const o=new AudioBuffer({length:L,numberOfChannels:b.numberOfChannels,sampleRate:b.sampleRate});for(let c=0;c<b.numberOfChannels;c++)o.getChannelData(c).set(b.getChannelData(c).subarray(0,L));return o}
function renderKey(key){const p=key.split('|');
 if(p[0]==='i'){const d=+p[3];return offline(d+TAIL[p[1]],RATE[p[1]]||ctx.sampleRate,o=>INS[p[1]](0,+p[2],d,1,o)).then(trim)}
 if(p[0]==='b')return renderBar(p);
 if(p[0]==='p')return offline(LOOP+XF,PADSR,o=>padRaw(p[1],+p[2],p[3]==='1',o,LOOP+XF)).then(loopify);
 if(p[0]==='d'){const D=DRS[p[1]];return offline(D[0],ctx.sampleRate,D[1])}}
function ensure(key){let v=cache.get(key);if(!v){v=renderKey(key).then(b=>{cache.set(key,b);return b});cache.set(key,v);v.catch(()=>cache.delete(key))}return v}
const ready=key=>{const b=cache.get(key);return b instanceof AudioBuffer?b:null};
function src(b,t,dest,v,off=0,stop=0,loop=false){if(t<0){if(t<-.06)return null;t=0}const s=X.createBufferSource();s.buffer=b;s.loop=loop;let o=s;if(v!==1){const g=G(v);s.connect(g);o=g}o.connect(dest);s.start(t,off);if(stop)s.stop(stop);return s}
function note(kind,t,m,d,v,dest){const key=`i|${kind}|${m}|${d.toFixed(2)}`;if(COLLECT){COLLECT.add(key);return}
 S.keys.add(key);const b=ready(key);if(!b){ensure(key);return}src(b,t,dest,v)}
function drum(kind,t,v){const key=`d|${kind}|${Math.floor(S.rnd()*3)}`;if(COLLECT){for(let i=0;i<3;i++)COLLECT.add(`d|${kind}|${i}`);return}
 S.keys.add(key);const b=ready(key);if(!b){ensure(key);return}src(b,t,S.L.drums,v);if(kind==='kick'&&S.sy.side)duck(t)}
function duck(t){if(t<0)return;const g=S.duck.gain,d=S.sy.side;g.setTargetAtTime(1-d,t,.006);g.setTargetAtTime(1,t+.04,.1)}
function padChord(kind,t,notes,dur,v,dest){
 if(kind==='ep'){const hit=(tt,vv)=>notes.forEach((m,i)=>note('ep',tt+i*.014,m,dur*.45,vv*(.8+.2*((m*7)%5)/5),dest));hit(t,v);hit(t+dur*.5,v*.7);return}
 if(COLLECT){for(const m of notes)for(const b of[0,1])COLLECT.add(`p|${kind}|${m}|${b}`);return}
 const offs=notes.map(()=>S.rnd()*LOOP*.9);if(t<0){notes.forEach(m=>{S.keys.add(`p|${kind}|${m}|0`);S.keys.add(`p|${kind}|${m}|1`)});return}
 const p=PADS[kind],e=G(0),gB=G(0),gD=G(1),end=envP(e,t,p.att,v*S.sy.padLvl/Math.sqrt(notes.length),dur,p.rel);
 e.connect(dest);gB.connect(e);gD.connect(e);
 gB.gain.setValueAtTime(0,t);gB.gain.linearRampToValueAtTime(1,t+dur*.5);gB.gain.linearRampToValueAtTime(0,t+dur);
 gD.gain.setValueAtTime(1,t);gD.gain.linearRampToValueAtTime(0,t+dur*.5);gD.gain.linearRampToValueAtTime(1,t+dur);
 notes.forEach((m,ni)=>{const kd=`p|${kind}|${m}|0`,kb=`p|${kind}|${m}|1`;S.keys.add(kd);S.keys.add(kb);const bd=ready(kd),bb=ready(kb);if(!bd||!bb){ensure(kd);ensure(kb);return}
  src(bd,t,gD,1,offs[ni],end,true);src(bb,t,gB,1,offs[ni],end,true)})}
function subWhole(t,m,d,v,dest){if(COLLECT||t<0)return;const f=mtof(m),lp=F('lowpass',220),e=G();lp.connect(e);e.connect(dest);const end=envP(e,t,1,v*.1,d,1.5);O('sine',f,t,end,lp);O('triangle',f,t,end,lp)}

// a whole bar of drums is rendered as one sample, so a bar costs one playback event
const DRUMSET={four:['kick','clap','hat','hatO'],boombap:['kickS','snare','hat'],toms:['tom','shaker'],shaker:['shaker','rim','kickS']};
function barEvents(style,r,en,sd,swing,hum){const ev=[],v=.6+.4*en,a=swing*2*sd;
 for(let s=0;s<16;s++){const t=s*sd+(s%4===2?a:s%4===3?a*.5:0),j=()=>(r()-.5)*2*hum,add=(k,tt,vv)=>ev.push([k,Math.max(0,tt),vv,Math.floor(r()*3)]);
  switch(style){
   case'four':if(s%4===0)add('kick',t,v);if(s===4||s===12)add('clap',t,v*.38);if(s%4===2)add(s===14&&r()<.12?'hatO':'hat',t+j(),v*.55);else if((s&1)&&en>=.9)add('hat',t+j(),v*.2);break;
   case'boombap':if(s===0||(s===10&&r()<.75)||(s===7&&r()<.2))add('kickS',t,v*(s?.8:1));if(s===4||s===12)add('snare',t+j(),v*.62);if(s%2===0)add('hat',t+j(),v*(s%4===0?.42:.28));break;
   case'toms':if(s===0)add('tom',t,v);if(s===10&&r()<.6)add('tom',t,v*.55);if(s%2===0)add('shaker',t+j(),v*(s%4===0?.5:.3));break;
   case'shaker':add('shaker',t+j(),v*[.8,.3,.55,.3][s%4]);if((s===6||s===14)&&r()<.5)add('rim',t,v*.6);if(s%4===0&&en>=.9)add('kickS',t,v*.55);break}}
 return ev}
function renderBar(p){const[,style,vi,bpm,en,sw,hum]=p,sd=60/+bpm/4,ev=barEvents(style,mkRng(1000+ +vi*7919),+en,sd,+sw,+hum);
 return offline(sd*16+1.5,ctx.sampleRate,o=>{for(const[k,t,v,i]of ev){const b=ready(`d|${k}|${i}`);if(!b)continue;const s=X.createBufferSource(),g=G(v);s.buffer=b;s.connect(g);g.connect(o);s.start(t)}}).then(trim)}
const barKey=(S_,i)=>`b|${S_.sy.drums}|${i}|${S_.tr.bpm}|${S_.md.en}|${S_.sy.swing||0}|${S_.sy.hum||.004}`;

// ---------- session, arrangement, sequencer
function newS(seed,dry){const sk=mood(),sy=ST[sk],md=MO[st.mode],tr=makeTrack(seed);
 return{sk,sy,md,tr,step:0,rnd:dry?mkRng(seed+7):tr.rnd,pats:{},pi:0,prog:tr.progs[0],L:{},on:{},prev:{},gl:(sy.lvl||1)*(md.lvl||1),keys:new Set(),dry}}
async function prepare(seed){
 const save_=S;S=newS(seed,true);COLLECT=new Set();
 try{const{sy,tr}=S,sd=60/tr.bpm/4;for(let step=0;step<16*sy.bars*16;step++)sched(step,0);
  if(sy.motif){const sc=SC[tr.sc],pent=[0,1,2,4,5].map(i=>sc[i]),base=tr.key+12+sy.motif.oct;for(let dg=0;dg<10;dg++)COLLECT.add(`i|${sy.motif.i}|${base+pent[dg%5]+12*Math.floor(dg/5)}|${(sd*4).toFixed(2)}`)}}
 finally{S=save_}
 const keys=COLLECT;COLLECT=null;await Promise.all([...keys].map(ensure));
 const ps=newS(seed,true);if(ps.sy.drums){const bk=[0,1,2,3].map(i=>barKey(ps,i));bk.forEach(k=>keys.add(k));await Promise.all(bk.map(ensure))}
 return keys;
}
const LAYERS=['pad','bass','arp','drums','motif'],CSR=32000,PRE=.1;
function tailOf(s){const sd=60/s.tr.bpm/4,sy=s.sy;let t=sy.bars*16*sd+((PADS[sy.pad]||{}).rel||1.5)+1.5;if(sy.drums)t=Math.max(t,sd*16+1.5);return t+2.6}
// Render the music for session time [W, W+L) into one buffer (with the tails of its notes), offline.
async function renderChunk(s,W,L){
 const tail=tailOf(s),oc=new OfflineAudioContext(2,Math.ceil((PRE+L+tail)*CSR),CSR),prev=X,prevS=S;X=oc;S=s;
 try{s.base=W-PRE;const V=buildVoices(oc.destination,s);
  for(const l of LAYERS){const ls=s.LS[l];s.L[l]=G(lval(ls,s.base)*s.gl);if(ls.tg!==ls.v||1)s.L[l].gain.setTargetAtTime(ls.tg*s.gl,0,ls.tau)}
  s.duck=G(1);s.L.pad.connect(s.duck);s.duck.connect(V.pad);s.L.arp.connect(V.arp);s.L.motif.connect(V.arp);s.L.bass.connect(V.mIn);ch_(s.L.drums,G(.8),V.mIn);
  const sd=60/s.tr.bpm/4;while(s.next<W+L){sched(s.step,s.next-s.base);s.step++;s.next+=sd}}
 finally{X=prev;S=prevS}
 return oc.startRendering();
}
const lval=(ls,t)=>ls.tg+(ls.v-ls.tg)*Math.exp(-Math.max(0,t-ls.ts)/ls.tau);
async function startSession(seed,keys){
 const s=newS(seed,false),{sy,tr}=s,kk=kNow(tr),r=tr.bpm/60*kk;
 Object.assign(s,{r,next:.25,W:0,began:performance.now(),srcs:[],busy:false,LS:{}});if(keys)s.keys=new Set(keys);
 for(const l of LAYERS)s.LS[l]={v:0,tg:0,ts:0,tau:.2};
 s.out=G(1);s.out.connect(A.mIn);S=s;
 const first=await renderChunk(s,0,6);s.W=6;if(S!==s)return;
 s.T0=ctx.currentTime+.08;play_(s,first,0);
 s.lfo=ctx.createOscillator();s.lfo.frequency.value=r;s.lfo.connect(A.lfoAmt);s.lfo.start(s.T0+.25-1/(4*r));
 A.color.frequency.setTargetAtTime(sy.color||11000,ctx.currentTime,.3);
 applyDepth();applyBand();tell();
 pump();
}
function play_(s,buf,W){const b=ctx.createBufferSource();b.buffer=buf;b.connect(s.out);b.start(Math.max(ctx.currentTime,s.T0+W-PRE),Math.max(0,ctx.currentTime-(s.T0+W-PRE)));s.srcs.push(b);b.onended=()=>{const i=s.srcs.indexOf(b);if(i>=0)s.srcs.splice(i,1);b.disconnect()}}
// Keep rendered music about half a minute ahead of what is playing.
function pump(){const s=S;if(!s||s.busy||s.T0==null)return;const L=Math.max(20,Math.round(tailOf(s)));
 if(ctx.currentTime<s.T0+s.W-(L+8))return;s.busy=true;const W=s.W;s.W=W+L;
 renderChunk(s,W,L).then(buf=>{s.busy=false;if(S===s){play_(s,buf,W);pump()}}).catch(()=>{s.busy=false})}
function stopSession(f=1.2){
 if(!S)return;const s=S;S=null;const t=ctx.currentTime;
 if(s.lfo)try{s.lfo.stop(t)}catch(e){}
 {const n=s.out;n.gain.cancelScheduledValues(t);n.gain.setValueAtTime(n.gain.value,t);n.gain.setTargetAtTime(0,t,f/4)}
 setTimeout(()=>{for(const b of s.srcs)try{b.stop()}catch(e){}for(const n of[s.out,s.lfo].filter(Boolean))n.disconnect()},(f+1.5)*1000);
}
function purge(){if(!S)return;for(const k of[...cache.keys()])if(!S.keys.has(k)&&cache.get(k)instanceof AudioBuffer)cache.delete(k)}
function arrange(sec,t){
 const{sy,md}=S,en=md.en,has={pad:1,bass:sy.bass?1:0,arp:sy.arp?1:0,drums:sy.drums&&en>=.5&&st.drums?1:0,motif:sy.motif&&en>=.25?1:0};
 if(S.dry){S.on=has;return}
 let on;
 if(S.all)on={...has};
 else if(sec===0)on={pad:1,arp:1,bass:sy.arp?0:1};
 else if(sec===1)on={pad:1,bass:1,arp:1};
 else if(sec===2)on={pad:1,bass:1,arp:1,motif:1};
 else if(sec===3)on={pad:1,bass:1,arp:1,drums:1};
 else{on={...S.on};const opts=['bass','arp','drums','motif'].filter(l=>has[l]);
  if(sec%2===0&&opts.length&&S.rnd()<.35){const l=opts[Math.floor(S.rnd()*opts.length)];on[l]=on[l]?0:1}
  if(sec%4===0)on.motif=S.rnd()<.35?1:0;
  if(!on.arp&&!on.motif&&!on.bass)on.arp=1;if(on.drums&&!on.bass)on.bass=1}
 S.prev=S.on;S.on={};const tS=S.base+t,tau=sec===0?.15:60/S.tr.bpm*6;
 for(const l of LAYERS){S.on[l]=on[l]&&has[l]?1:0;const ls=S.LS[l];ls.v=lval(ls,tS);ls.tg=S.on[l];ls.ts=tS;ls.tau=tau;S.L[l].gain.setTargetAtTime(S.on[l]*S.gl,Math.max(0,t),tau)}
}
const live=l=>S.on[l]||S.prev[l];
function arpTones(a){const tr=S.tr;if(a.style==='pedal'){const r=tr.key+12+SC[tr.sc][S.deg];return[r,r+7,r+12,r+15]}
 const v=voice(S.ch,tr.key,tr.key+(a.i==='piano'?19:a.i==='bell'?31:24));return[...v,...v.map(x=>x+12)]}
function mkPat(a,n){const en=S.md.en;
 if(a.style==='broken'){const P=[[0,2,4,2,5,4,2,4],[0,3,5,3,6,5,3,1],[0,2,3,5,4,3,2,1],[0,4,2,5,3,6,4,2]];const p=P[Math.floor(S.rnd()*P.length)];return p.map((x,i)=>i&&S.rnd()>a.dens*(.5+.5*en)?null:x)}
 if(a.style==='pedal'){const P=[[0,1,2,1,0,1,2,1],[0,2,1,2,0,2,1,3],[0,1,0,2,0,1,0,3]];return P[Math.floor(S.rnd()*P.length)]}
 const p=[];let i=Math.floor(S.rnd()*3);for(let k=0;k<a.len;k++){p.push(k&&S.rnd()>a.dens*(.5+.5*en)?null:i);i+=S.rnd()<.5?1:S.rnd()<.5?2:-1;if(i>=n)i=n-3;if(i<0)i=1}return p}
const BDUR={off:[1.5,.8],lofi:[7,3,2],root:[14,6],pulse:[1.2]};
function sched(step,t){
 const{sy,tr,md}=S,sd=60/tr.bpm/4,bar=step>>4,s=step&15,secBars=sy.bars>=4?16:8,en=md.en;
 if(s===0&&bar%secBars===0)arrange(bar/secBars,t);
 if(s===0&&bar%sy.bars===0){const cb=bar/sy.bars,pos=cb%4;
  if(pos===0&&cb>0){if(S.rnd()<.5||COLLECT){S.pi^=1;S.prog=tr.progs[S.pi]}if(S.rnd()<.3)S.pats={}}
  S.deg=S.prog[pos];S.ch=chord(tr.sc,S.deg,sy.ext);const dur=sy.bars*16*sd;
  if(live('pad'))padChord(sy.pad,t,voice(S.ch,tr.key,tr.key+(sy.pad==='ep'?17:19)),dur,1,S.L.pad);
  if(sy.bass&&sy.bass.p==='whole'&&live('bass'))subWhole(t,tr.key-12+SC[tr.sc][S.deg],dur,.9,S.L.bass);
  if(sy.motif&&live('motif')&&!COLLECT&&S.rnd()<sy.motif.p){const sc=SC[tr.sc],pent=[0,1,2,4,5].map(i=>sc[i]),base=tr.key+12+sy.motif.oct;let pos2=0,dg=Math.floor(S.rnd()*5);
   for(let i=0,n=3+Math.floor(S.rnd()*3);i<n;i++){pos2+=(i?1+Math.floor(S.rnd()*3):Math.floor(S.rnd()*2))*2*sd;if(pos2>dur*.75)break;dg=Math.max(0,Math.min(9,dg+(S.rnd()<.5?-1:1)*(1+Math.floor(S.rnd()*2))));
    note(sy.motif.i,t+pos2,base+pent[dg%5]+12*Math.floor(dg/5),sd*4,.36*(.8+.2*S.rnd()),S.L.motif)}}}
 if(S.ch==null)return;
 const a=(sy.swing||0)*2*sd,tt=t+(s%4===2?a:s%4===3?a*.5:0),j=()=>(S.rnd()-.5)*2*(sy.hum||.004);
 if(sy.bass&&sy.bass.p!=='whole'&&live('bass')){const root=tr.key-12+SC[tr.sc][S.deg],B=(x,m,d,v)=>note(sy.bass.i,x,m,d,v*(.7+.3*en),S.L.bass);
  if(COLLECT){if(s===0)for(const m of[root,root+7,root+12,root-1,root+2])for(const d of BDUR[sy.bass.p])B(0,m,sd*d,1)}
  else switch(sy.bass.p){
   case'off':if(s===0)B(tt,root,sd*1.5,1);else if(s%4===2)B(tt,root,sd*1.5,.85);else if(en>.9&&s%4===3&&S.rnd()<.25)B(tt,root+12,sd*.8,.5);break;
   case'lofi':if(s===0)B(tt,root,sd*7,1);else if(s===10)B(tt,S.rnd()<.5?root+7:root,sd*3,.8);else if(s===14&&S.rnd()<.35)B(tt,root+(S.rnd()<.5?-1:2),sd*2,.6);break;
   case'root':if(s===0)B(tt,root,sd*14,.8);else if(s===8&&S.rnd()<.4)B(tt,root+7,sd*6,.5);break;
   case'pulse':if(s%2===0)B(tt,root,sd*1.2,s%4===0?.9:.55);break}}
 if(sy.arp&&live('arp')){const ar=sy.arp,ev=16/ar.div,ad=sd*ev*(ar.i==='piano'||ar.i==='bell'?2.5:1);
  if(COLLECT){if(s===0)arpTones(ar).forEach(m=>note(ar.i,0,m,ad,1,null))}
  else if(s%ev===0){const tones=arpTones(ar),pat=S.pats.arp||(S.pats.arp=mkPat(ar,tones.length)),idx=pat[Math.floor(step/ev)%pat.length];
   if(idx!=null)note(ar.i,tt+j(),tones[Math.min(idx,tones.length-1)],ad,(s%4===0?1:.72)*(.55+.45*en),S.L.arp)}}
 if(sy.drums&&live('drums')){
  if(COLLECT){if(s===0)DRUMSET[sy.drums].forEach(k=>drum(k,0,1));return}
  if(s===0){const key=barKey(S,Math.floor(S.rnd()*4));S.keys.add(key);const b=ready(key);if(b){src(b,t,S.L.drums,1);if(sy.side&&sy.drums==='four')for(let q=0;q<4;q++)duck(t+q*4*sd)}else ensure(key)}}
}
// ---------- playing
let prepId=0,busy=false,msg='',onChange=()=>{},turn=null,idle=0,pend=null;
const status=s=>{msg=s;onChange()};
const tell=()=>onChange();
async function begin(seed,fade){const id=++prepId;busy=true;status('Đang chuẩn bị nhạc…');let keys;
 try{keys=await prepare(seed)}catch(e){if(id===prepId){busy=false;status('Chưa tải được nhạc, bấm phát lại')}return}
 if(id!==prepId)return;busy=false;status('');if(!playing)return;stopSession(fade);await startSession(seed,keys);purge()}
function start(){
 clearTimeout(idle);if(!A.master)build();ctx.resume();playing=true;level(.05);startTex();begin(cur.seed,.3);
 const t=ctx.currentTime;setTimeout(()=>{if(playing&&(ctx.state!=='running'||ctx.currentTime-t<.5))status('Trình duyệt chặn âm thanh, bấm phát lại')},2500)}
function stop(){playing=false;prepId++;busy=false;stopSession(.6);stopTex();status('');clearTimeout(idle);idle=setTimeout(()=>{if(!playing&&ctx)ctx.suspend()},4000)}
function level(tau){if(A.master){A.master.gain.cancelScheduledValues(ctx.currentTime);A.master.gain.setTargetAtTime(st.vol*lvl,ctx.currentTime,tau)}}
function restart(fade){if(playing){startTex();begin(cur.seed,fade)}else tell()}
function next(auto){cur={seed:newSeed()};if(playing)begin(cur.seed,auto?5:2);else tell()}
// Half a minute is always ready ahead, so a slow beat is enough. The worker keeps time in a hidden tab.
const beat=()=>{if(!playing||!S)return;pump();if(!busy&&+kept.tl&&performance.now()-S.began>kept.tl*60000)next(true)};
setInterval(beat,500);
try{const w=new Worker(URL.createObjectURL(new Blob(['setInterval(()=>postMessage(0),500)'],{type:'text/javascript'})));w.onmessage=beat;w.onerror=()=>{}}catch(e){}

const wave=new Float32Array(32768);
return{
 // "s" is the player's state: gen = should the built-in music sound now.
 sync(s){
  const old={...st},wasBreak=onBreak;Object.assign(st,{mode:s.mode,nel:s.nel,mod:s.mod,band:s.band,vol:s.vol,noise:s.noise,tex:s.tex});onBreak=!!s.onBreak;
  if(turn===null)turn=s.genTurn;
  let fresh=false;
  if(st.mode!==old.mode){cur={seed:pend&&pend.mode===st.mode?pend.seed:newSeed()};pend=null;kept.k='auto';fresh=true}
  if(s.genTurn!==turn){turn=s.genTurn;cur={seed:newSeed()};fresh=true}
  this.level(s.t.lvl,true);
  if(s.gen!==playing){if(s.gen)start();else stop()}else if(fresh)restart(2);
  if(!A.master)return;
  if(st.nel!==old.nel||st.mod!==old.mod||onBreak!==wasBreak||fresh)applyDepth();
  if(st.band!==old.band)applyBand();
  if(playing&&st.tex!==old.tex)startTex();
  if(st.noise!==old.noise)applyTexLvl()},
 level(v,force){if(v===undefined)return;if(!force&&Math.abs(v-lvl)<.002)return;lvl=v;level(force?.25:.5)},
 info(){const sk=mood(),tr=S&&S.tr.seed===cur.seed?S.tr:makeTrack(cur.seed),r=tr.bpm/60*kNow(tr);
  return{name:tr.name,kind:ST[sk].n,meta:`${NN[tr.key%12]} ${SCN[tr.sc]} · ${tr.bpm} BPM`,rate:r,note:msg,saved:kept.saved.some(x=>x.seed===cur.seed&&x.mode===st.mode&&x.mood===sk)}},
 moods:()=>MO[st.mode].moods.map(k=>[k,ST[k].n,k===mood()]),
 setMood(k){kept.moodBy[st.mode]=k;cur={seed:newSeed()};save();restart(1.2)},
 heart(){const sk=mood(),i=kept.saved.findIndex(x=>x.seed===cur.seed&&x.mode===st.mode&&x.mood===sk);
  if(i>=0)kept.saved.splice(i,1);else{kept.saved.unshift({seed:cur.seed,mode:st.mode,mood:sk,name:makeTrack(cur.seed).name});kept.saved.length=Math.min(30,kept.saved.length)}save();tell()},
 saved:()=>kept.saved.map(x=>[x.name,ST[x.mood]?ST[x.mood].n:'',x.mode]),
 forget(i){kept.saved.splice(i,1);save();tell()},
 // Returns the mode the piece belongs to; the page asks the player for that mode first.
 open(i){const x=kept.saved[i];if(!x||!MO[x.mode]||!ST[x.mood])return null;kept.moodBy[x.mode]=x.mood;save();if(x.mode===st.mode){cur={seed:x.seed};restart(1.2)}else pend=x;return x},
 get:k=>kept[k],set(k,v){kept[k]=v;save();if(k==='k')restart(1.2);else tell()},
 levels(n){if(!A.out)return null;A.out.getFloatTimeDomainData(wave);const k=wave.length/n,o=new Array(n);for(let i=0;i<n;i++){let p=0;for(let j=Math.floor(i*k),e=j+k;j<e;j+=4){const v=Math.abs(wave[j]);if(v>p)p=v}o[i]=p}return o},
 listen(f){onChange=f}};
})();
