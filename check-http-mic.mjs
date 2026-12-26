// Run with node and playwright-core. The WebView native endpoint is simulated, not the JS audio graph.
import {chromium} from 'playwright-core';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const file = 'shell/src/main/assets/http-mic.js';
const b = await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium',args:['--no-sandbox','--autoplay-policy=user-gesture-required']});
try {
 const p = await b.newPage();
 p.on('pageerror',e=>console.error(e));p.on('console',m=>console.log(m.text()));p.setDefaultTimeout(4000);
 await p.route('**/*',r=>r.fulfill({contentType:'text/html',body:'<button>record</button>',headers:r.request().url().includes('blocked')?{'Permissions-Policy':'microphone=()'}:{}}));
 await p.addInitScript({content:`
 window.sent=[]; let pulse;
 window.wrappliHttpMic={postMessage(m){
   if(m==='ack')return;
   sent.push(m);
   if(m==='stop')clearInterval(pulse);
   if(m!=='start')return;
   if(window.deny){setTimeout(()=>this.onmessage({data:'NotAllowedError'}),5);return;}
   const pcm=new Int16Array(1920);for(let i=0;i<pcm.length;i++)pcm[i]=12000*Math.sin(i*Math.PI/24);
   const frame=':'+btoa(String.fromCharCode(...new Uint8Array(pcm.buffer)));
   pulse=setInterval(()=>this.onmessage({data:frame}),40);
 }};
 ${fs.existsSync(file)?fs.readFileSync(file,'utf8'):''}`});
 for(const url of ['http://voice.example.test:8080/','http://192.168.50.10:8080/','http://[fd00::abc]:3000/']){
  await p.goto(url);
  assert.deepEqual(await p.evaluate(()=>[isSecureContext,typeof navigator.mediaDevices?.getUserMedia]),[false,'function']);
  await p.click('button');
  const data = await p.evaluate(async()=>{
   const gum=audio=>navigator.mediaDevices.getUserMedia({audio});
   const video=await navigator.mediaDevices.getUserMedia({audio:true,video:true}).catch(e=>e.name);
   window.deny=true;const denied=await gum(true).catch(e=>e.name);window.deny=false;
   const pre=await gum(true);pre.getTracks().forEach(t=>t.stop());
   const stream=await gum({echoCancellation:true,noiseSuppression:true});
   const ctx=new AudioContext(); const analyser=ctx.createAnalyser();ctx.createMediaStreamSource(stream).connect(analyser);
   const rec=new MediaRecorder(stream); const blob=await new Promise(resolve=>{rec.ondataavailable=e=>resolve(e.data);rec.start();setTimeout(()=>rec.stop(),550)});
   const wave=new Float32Array(analyser.fftSize);analyser.getFloatTimeDomainData(wave);
   stream.getAudioTracks()[0].stop();await ctx.close();
   return {video,denied,sent,peak:Math.max(...wave),bytes:blob.size,active:stream.active};
  });
  console.log(url,data);assert.equal(data.video,'NotSupportedError');assert.equal(data.denied,'NotAllowedError');
  assert.equal(data.active,false);assert.ok(data.peak>0.2 && data.bytes>1000);assert.deepEqual(data.sent,['start','start','stop','start','stop']);
  await p.evaluate(()=>document.body.appendChild(document.createElement('iframe')).src='/sub');await p.waitForSelector('iframe');
  await p.frames()[1].waitForLoadState();assert.equal(await p.frames()[1].evaluate(()=>typeof navigator.mediaDevices),'undefined');
 }
 await p.goto('http://blocked.test');assert.equal(await p.evaluate(()=>typeof navigator.mediaDevices),'undefined');
 for(const url of ['https://voice.example.test','http://localhost:8090']){
  await p.goto(url);assert.deepEqual(await p.evaluate(()=>[isSecureContext,navigator.mediaDevices instanceof MediaDevices]),[true,true]);
 }
 console.log('HTTP microphone bridge JS passed');
}finally{await b.close()}
