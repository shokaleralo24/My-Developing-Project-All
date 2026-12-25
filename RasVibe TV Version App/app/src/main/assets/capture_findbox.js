(function(){try{
 var d=document; if(!d.body) return 'wait';
 var c=[]; function add(e){ if(e&&c.indexOf(e)<0) c.push(e); }
 var f=d.querySelectorAll('iframe[src*="challenges.cloudflare.com"],iframe[src*="turnstile"]'); for(var i=0;i<f.length;i++) add(f[i]);
 var ins=d.querySelectorAll('input[name="cf-turnstile-response"],input[id^="cf-chl-widget"]');
 for(var i=0;i<ins.length;i++){ var p=ins[i].parentElement; if(p&&p!==d.body){ add(p); for(var k=0;k<p.children.length;k++) add(p.children[k]); } }
 var o=d.querySelectorAll('.cf-turnstile,#turnstile-wrapper,[data-sitekey]'); for(var i=0;i<o.length;i++) add(o[i]);
 var best=null,bestEl=null,bs=1e12;
 for(var i=0;i<c.length;i++){ var r=c[i].getBoundingClientRect(); if(r.width<40||r.height<30) continue;
  var sc=(r.height>=50&&r.height<=110&&r.width>=240&&r.width<=460)?0:r.width*r.height; if(sc<bs){bs=sc;best=r;bestEl=c[i];} }
 if(!best||best.height>220) return 'none';
 var vh=window.innerHeight||0; if(vh&&(best.top<0||best.bottom>vh)){ try{ bestEl.scrollIntoView({block:'center'}); }catch(e){} return 'wait'; }
 return 'ok:'+[best.left,best.top,best.width,best.height,window.innerWidth].join(',');
}catch(e){return 'err';}})()