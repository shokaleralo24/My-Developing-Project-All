(function(){try{if(window.chrome&&window.chrome.webview&&!window.CaptureLinkFrames){window.CaptureLinkFrames={postMessage:function(m){try{window.chrome.webview.postMessage(m);}catch(e){}}};}}catch(e){}})();
(function(){
 if(window.__clHook) return; window.__clHook=1;
 try{ if(/(^|\.)challenges\.cloudflare\.com$/i.test(location.hostname)||/__cf_chl|\/cdn-cgi\/challenge-platform/i.test(location.pathname+location.search)) return; }catch(e){}
 if(!true){ var hush=function(t){ try{ if(t&&(t.tagName==='VIDEO'||t.tagName==='AUDIO')){ t.muted=true; } }catch(e){} };
   ['play','playing','volumechange','loadedmetadata'].forEach(function(ev){ document.addEventListener(ev,function(e){ if(e.target&&!e.target.muted) hush(e.target); },true); });
   setInterval(function(){ try{ var ms=document.querySelectorAll('video,audio'); for(var i=0;i<ms.length;i++) if(!ms[i].muted) hush(ms[i]); }catch(e){} },1000); }
 var sent={};
 function post(u,k){ try{ if(!u) return; u=String(u); if(u.indexOf('blob:')===0||u.indexOf('data:')===0) return;
   try{ u=new URL(u, location.href).href; }catch(e){}
   if(sent[u]) return; sent[u]=1;
   var m=JSON.stringify({u:u,r:String(location.href),k:k||'',t:String(document.title||''),top:(window===window.top)});
   if(window.CaptureLinkFrames&&window.CaptureLinkFrames.postMessage) window.CaptureLinkFrames.postMessage(m);
   else if(window.CaptureBridge&&window.CaptureBridge.frame) window.CaptureBridge.frame(m);
 }catch(e){} }
 var RX=/\.(m3u8|mpd|mp4|m4v|mkv|webm|mov|flv|mp3|m4a)(\?|#|$)/i;
 function kindOf(ct){ ct=String(ct||'').toLowerCase();
   if(ct.indexOf('mpegurl')>=0) return 'm3u8'; if(ct.indexOf('dash+xml')>=0) return 'mpd';
   if(ct.indexOf('video/')===0&&ct.indexOf('mp2t')<0) return 'video'; return ''; }
 function check(u,ct,body){ var k=kindOf(ct);
   if(!k&&body){ body=String(body).slice(0,200).replace(/^\s+/,''); if(body.indexOf('#EXTM3U')===0) k='m3u8'; else if(body.indexOf('<MPD')>=0) k='mpd'; }
   if(k) post(u,k); else if(RX.test(String(u))) post(u,''); }
 try{ var of=window.fetch; if(of) window.fetch=function(){ var a=arguments,req=a[0],u=(req&&req.url)?req.url:req;
   var pr=of.apply(this,a); try{ pr.then(function(res){ try{ var ct=res.headers.get('content-type')||'', ru=res.url||u;
     if(kindOf(ct)) post(ru,kindOf(ct)); else if(RX.test(String(ru))) post(ru,'');
     else if((/^text\/plain|^$/.test(ct))&&!/\.(ts|m4s|aac|jpg|png|webp|gif|js|css|woff2?)(\?|$)/i.test(String(ru))){ res.clone().text().then(function(b){check(ru,'',b);}).catch(function(){}); }
   }catch(e){} }).catch(function(){}); }catch(e){} return pr; }; }catch(e){}
 try{ var X=XMLHttpRequest.prototype,oo=X.open,os=X.send;
   X.open=function(m,u){ this.__clu=u; return oo.apply(this,arguments); };
   X.send=function(){ var x=this; try{ x.addEventListener('load',function(){ try{ var ct=x.getResponseHeader('content-type')||'', ru=x.responseURL||x.__clu, b='';
     if(x.responseType===''||x.responseType==='text') b=x.responseText; check(ru,ct,b); }catch(e){} }); }catch(e){} return os.apply(this,arguments); };
 }catch(e){}
 try{ var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
   if(d&&d.set) Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,enumerable:d.enumerable,get:d.get,set:function(v){ post(v,'video'); return d.set.call(this,v);} });
 }catch(e){}
 function scan(){ try{ var m=document.querySelectorAll('video,source,audio'); for(var i=0;i<m.length;i++){ var v=m[i].currentSrc||m[i].src||m[i].getAttribute('src'); if(v) post(v,'video'); }
   var h=document.documentElement?document.documentElement.innerHTML:''; if(h.length>1500000) h=h.slice(0,1500000);
   var re=/https?:\\?\/\\?\/[^"'\s<>()]+?\.(m3u8|mpd|mp4)(\?[^"'\s<>()]*)?/gi, r, c=0;
   while((r=re.exec(h))&&c<60){ c++; post(r[0].replace(/\\\//g,'/'),''); }
 }catch(e){} }
 var clicked=[];
 function autoplay(){ try{
   var vs=document.querySelectorAll('video'); for(var i=0;i<vs.length;i++){ var v=vs[i]; if(v.paused){ try{ v.muted=true; var p=v.play(); if(p&&p.catch) p.catch(function(){}); }catch(e){} } }
   var sel='.vjs-big-play-button,.jw-icon-display,.jw-display-icon-container,.plyr__control--overlaid,.fp-play,.fp-ui,.ytp-large-play-button,.play-button,.btn-play,.playbtn,[class*="play-btn"],[class*="big-play"],[aria-label="Play"],[title="Play"]';
   var bs=document.querySelectorAll(sel); for(var j=0;j<bs.length&&j<4;j++){ var b=bs[j]; if(clicked.indexOf(b)>=0) continue; var r=b.getBoundingClientRect(); if(r.width<8||r.height<8) continue; clicked.push(b); try{ b.click(); }catch(e){} }
 }catch(e){} }
 document.addEventListener('DOMContentLoaded',scan); window.addEventListener('load',function(){ scan(); setTimeout(autoplay,1500); });
 document.addEventListener('play',function(e){ try{ var v=e.target; post(v.currentSrc||v.src,'video'); }catch(x){} },true);
 var n=0, iv=setInterval(function(){ scan(); if(n<8) autoplay(); if(++n>20) clearInterval(iv); },3000);
})();