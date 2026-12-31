// Turns the long names of downloaded videos into short song names. The same rules as Titles.kt in
// the phone app; both are checked against app/src/test/resources/titles.json.
const EXT=/\.(mp3|m4a|aac|ogg|opus|oga|flac|wav|wma|mp4|webm)$/i;
const YT_ID=/[\[(](?=[\w-]*[0-9A-Z_-])[\w-]{11}[\])]\s*$/;
const HASHTAG=/(?<=^|\s)#[\p{L}\p{N}_]+/gu;
const BRACKETS=/\(([^()]*)\)|\[([^\[\]]*)\]|【([^【】]*)】|「([^「」]*)」|\{([^{}]*)\}/g;
const EMPTY=/\(\s*\)|\[\s*\]|【\s*】|\{\s*\}/g;
const SPLIT=/\s*[|｜║┃•·]+\s*|\s+\/{1,2}\s+/;
const DASH=/\s+[-–—]+\s+/g;
const W='official|music|lyrics?|audio|video|clip|visuali[sz]er|mv|m\\/v|hd|hq|uhd|fhd|4k|8k|1080p|720p|2160p|full|version|ver|with|and|karaoke|vietsub|engsub|sub|subtitles?|kara|prod|new|chính|thức|chinh|thuc|nhạc|ca|khúc|bản|high|quality|best|hot|tiktok|trending|no|non|copyright|copyrighted|free|royalty|download|ncs|release|out|now|ost|teaser|premiere|stereo|320kbps|128kbps|kbps|mp3';
const ONLY_NOISE=new RegExp(`^(?:(?:${W})(?:[\\s.,!&+/-]+|$))+$`,'iu');
const STRONG=/(?<![\p{L}\p{N}])(official|m\/v|mv|lyrics?|lyric video|visuali[sz]er|hd|hq|uhd|4k|8k|1080p|720p|vietsub|engsub|copyright|royalty|320kbps|audio|video|chính thức)(?![\p{L}\p{N}])/iu;
const KEEP=/(?<![\p{L}\p{N}])(remix|cover|live|acoustic|piano|guitar|instrumental|slowed|sped|speed|reverb|feat|ft|lofi|lo-fi|beat|part|pt|phần|tập|hours?|giờ|loop)(?![\p{L}\p{N}])/iu;
const TAIL=/[\s,.:_–—-]*(?<![\p{L}\p{N}])(?:official\s+(?:lyrics?\s+|music\s+|audio\s+)?(?:music\s+)?(?:video|audio|mv|m\/v|clip|visuali[sz]er|teaser)|official\s+lyrics?|music\s+video|lyrics?\s+video|video\s+lyrics?|(?:full\s+)?(?:hd|hq|uhd|4k|8k|1080p|720p)|m\/v|mv|official|vietsub|engsub|no\s+copyright(?:\s+music)?)\s*$/iu;
const UPPER=new Set(['ADHD','BGM','EDM','DJ','NCS','ASMR','OST','II','III','IV','MTP','M-TP','TP','TV','UK','US','R&B','BPM']);
const letters=s=>(s.match(/[\p{L}\p{Nd}]/gu)||[]).length;
const squeeze=s=>s.replace(EMPTY,' ').replace(/\s+/g,' ').trim();
const EDGE='-–—|_,.:;~*+=/\\•·\'"“”';
function trimEdges(s){
 const dots=s.endsWith('...'),cut=c=>/\s/.test(c)||(EDGE.includes(c)&&!(c==='.'&&dots));
 let a=0,b=s.length;while(a<b&&cut(s[a]))a++;while(b>a&&cut(s[b-1]))b--;return s.slice(a,b)}
const symbols=s=>s.replace(/[\p{So}\p{Co}\p{Cn}\p{Cs}\p{Cf}\p{Cc}\u{FE00}-\u{FE0F}\u{1F3FB}-\u{1F3FF}\u{20E3}]/gu,' ');
const key=s=>s.toLowerCase().replace(/[^\p{L}\p{Nd}]/gu,'');

export function basic(raw){
 let s=raw.trim().replace(EXT,'').replace(YT_ID,'');
 if(!s.includes(' '))s=s.replace(/_/g,' ');
 const t=trimEdges(squeeze(symbols(s.replace(HASHTAG,' '))));
 return letters(t)?t:squeeze(raw.trim().replace(EXT,''))}
export function cleanArtist(raw){
 const s=squeeze(symbols(raw)).replace(/ - Topic$/,'');
 return trimEdges(s.replace(/[\s-]+(official|channel|music official|vevo)$/i,''))||s}
function dashes(s){
 const seps=s.match(DASH)||[],bits=s.split(/\s+[-–—]+\s+/);if(bits.length<2)return s;
 const kept=bits.map(trimEdges).filter((t,i)=>t&&!(i>0&&ONLY_NOISE.test(t)));if(!kept.length)return s;
 const sep=seps.some(x=>/[–—]/.test(x))?' – ':' - ';
 return(kept.length>2&&kept.join(sep).length>60?kept.slice(0,2):kept).join(sep)}
function dropArtist(s,artist){
 const a=key(cleanArtist(artist));if(a.length<2)return s;
 const m=/\s+[-–—]+\s+/.exec(s);if(!m)return s;
 const rest=s.slice(m.index+m[0].length);return key(s.slice(0,m.index))===a&&letters(rest)>=2?rest:s}
function calm(s){
 const l=s.match(/\p{L}/gu)||[];if(l.length<6||!s.includes(' ')||l.some(c=>/\p{Ll}/u.test(c)))return s;
 return s.split(' ').map(w=>{if(UPPER.has(w.replace(/[^\p{L}\p{Nd}&-]/gu,'')))return w;
  const i=w.search(/\p{L}/u);return i<0?w:w.slice(0,i+1)+w.slice(i+1).toLowerCase()}).join(' ')}
export function clean(raw,artist=''){
 const base=basic(raw);
 let s=squeeze(base.replace(BRACKETS,(m,...g)=>{const x=(g.slice(0,5).find(Boolean)||'').trim();
  return!x||ONLY_NOISE.test(x)||(STRONG.test(x)&&!KEEP.test(x))?' ':m}));
 const parts=s.split(SPLIT).map(trimEdges).filter(x=>x&&!ONLY_NOISE.test(x));
 if(parts.length===1||(parts.length&&letters(parts[0])>=8))s=parts[0];else if(parts.length)s=parts[0]+' - '+parts[1];
 s=dashes(s);
 for(;;){const t=trimEdges(s.replace(TAIL,''));if(t===s||letters(t)<2)break;s=t}
 s=calm(trimEdges(squeeze(dropArtist(s,artist))));
 return letters(s)?s:base||raw.trim()}
