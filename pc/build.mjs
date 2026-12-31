// Puts the page, the fonts, the spoken cues and the computer player into one file that opens in
// Edge or Chrome:  node pc/build.mjs Deep-Tune.html
import fs from'node:fs';import path from'node:path';import{fileURLToPath}from'node:url';
const here=path.dirname(fileURLToPath(import.meta.url)),main=path.join(here,'../app/src/main'),b64=f=>fs.readFileSync(f).toString('base64');
let page=fs.readFileSync(path.join(main,'assets/index.html'),'utf8');
page=page.replace(/url\((fonts\/[^)]+)\)/g,(_,f)=>`url(data:font/woff2;base64,${b64(path.join(main,'assets',f))})`);
const js=f=>fs.readFileSync(path.join(here,f),'utf8').replace(/^import.*$/gm,'').replace(/^export /gm,'');
const cues=`const CUES={work:'${b64(path.join(main,'res/raw/cue_work.mp3'))}',brk:'${b64(path.join(main,'res/raw/cue_brk.mp3'))}'};`;
const engine='{\nconst{clean,basic,cleanArtist}=(()=>{\n'+js('titles.mjs')+'\nreturn{clean,basic,cleanArtist}})();\n'+js('core.mjs')+js('engine.mjs').replace('/*CUES*/',()=>cues)+'\n}';
const icon="data:image/svg+xml,"+encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#ff7a50"/><stop offset="1" stop-color="#ffbd4a"/></linearGradient></defs><rect width="64" height="64" rx="16" fill="url(#g)"/><path d="M14 32h2M23 23v18M32 14v36M41 25v14M50 31v2" stroke="#fff" stroke-width="5" stroke-linecap="round"/></svg>');
if(!page.includes('<!--engine-->'))throw new Error('no place for the player');
const gen=fs.readFileSync(path.join(main,'assets/gen.js'),'utf8');
page=page.replace('<script src="gen.js"></script>',()=>`<script>\n${gen}</script>`).replace('<!--engine-->',()=>`<script>\n${engine}\n</script>`).replace('</title>',()=>`</title>\n<link rel="icon" href="${icon}">`);
fs.writeFileSync(process.argv[2]||'Deep-Tune.html',page);console.log('ok',page.length);
