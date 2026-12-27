// Upeče animace emotů z webu (rig3d.js + render3d.js) do src/main/resources/emoty.json. Spuštění: node tools/web/emoty.mjs
import fs from 'fs'; import path from 'path'; import os from 'os'; import {pathToFileURL} from 'url';
const J='web/src/js/', d=fs.mkdtempSync(path.join(os.tmpdir(),'em')); let s=fs.readFileSync(J+'render3d.js','utf8');
const mat=s.match(/const (?:I|D)\b[\s\S]*?(?=\n\/\*|\nexport)/); fs.copyFileSync(J+'rig3d.js',d+'/rig3d.mjs');
const a=s.indexOf('/* ---------- postava'), b=s.indexOf('export const EMOTE_LEN');
fs.writeFileSync(d+'/r.mjs',`import {RIG} from './rig3d.mjs'; const D=Math.PI/180;
const mul=(a,b)=>{const o=Array(16).fill(0);for(let r=0;r<4;r++)for(let c=0;c<4;c++)for(let k=0;k<4;k++)o[r*4+c]+=a[r*4+k]*b[k*4+c];return o};
const I=()=>[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1],T=(x,y,z)=>[1,0,0,x,0,1,0,y,0,0,1,z,0,0,0,1];
const RX=a=>{const c=Math.cos(a),s=Math.sin(a);return[1,0,0,0,0,c,-s,0,0,s,c,0,0,0,0,1]},RY=a=>{const c=Math.cos(a),s=Math.sin(a);return[c,0,s,0,0,1,0,0,-s,0,c,0,0,0,0,1]},RZ=a=>{const c=Math.cos(a),s=Math.sin(a);return[c,-s,0,0,s,c,0,0,0,0,1,0,0,0,0,1]};
${s.slice(a,b)}; export {RIG};`);
const {RIG,boneMats}=await import(pathToFileURL(d+'/r.mjs'));
const quat=m=>{const [a,b,c,,d,e,f,,g,h,i]=m,t=a+e+i;let q;if(t>0){const s=Math.sqrt(t+1)*2;q=[(h-f)/s,(c-g)/s,(d-b)/s,s/4]}else if(a>e&&a>i){const s=Math.sqrt(1+a-e-i)*2;q=[s/4,(b+d)/s,(c+g)/s,(h-f)/s]}else if(e>i){const s=Math.sqrt(1+e-a-i)*2;q=[(b+d)/s,s/4,(f+h)/s,(c-g)/s]}else{const s=Math.sqrt(1+i-a-e)*2;q=[(c+g)/s,(f+h)/s,s/4,(d-b)/s]}return q};
const limbs=Object.entries(RIG.bones).filter(([,v])=>v.b.length), name=k=>k.replace(/^[a-z]+_(?=(hip|waist|chest|right|left))|^h_ph_/,''), out={limbs:limbs.map(([k])=>name(k)),anims:{}}, r=(v,n)=>+v.toFixed(n);
for(const id in RIG.anims){const len=RIG.anims[id].len,F=[];for(let t=0;t<=len+1e-6;t+=.1){const m=boneMats(id,t),f=[];for(const [k,v] of limbs){const [p,q]=v.b[0],c=p.map((x,i)=>(x+q[i])/2),M=m[k];f.push(...[0,1,2].map(i=>r(M[i*4]*c[0]+M[i*4+1]*c[1]+M[i*4+2]*c[2]+M[i*4+3],2)),...quat(M).map(x=>r(x,4)))}F.push(f)}out.anims[id]=F}
fs.writeFileSync('src/main/resources/emoty.json',JSON.stringify(out)); console.log(out.limbs.join(' '),Object.keys(out.anims).map(k=>k+':'+out.anims[k].length).join(' '));
