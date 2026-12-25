(function(){try{
 var d=document; if(!d.documentElement) return 'no';
 if(window._cf_chl_opt||d.querySelector('#challenge-form,#challenge-stage,#challenge-running,script[src*="/cdn-cgi/challenge-platform/h/"][src*="orchestrate"]')) return 'page';
 var ins=d.querySelectorAll('input[name="cf-turnstile-response"],input[id^="cf-chl-widget"]');
 var f=d.querySelectorAll('iframe[src*="challenges.cloudflare.com"]');
 if(!ins.length&&!f.length) return 'no';
 for(var i=0;i<ins.length;i++) if(ins[i].value) return 'done';
 var c=[]; for(var i=0;i<ins.length;i++) if(ins[i].parentElement) c.push(ins[i].parentElement); for(var i=0;i<f.length;i++) c.push(f[i]);
 for(var i=0;i<c.length;i++){ var r=c[i].getBoundingClientRect(); var st=getComputedStyle(c[i]);
  if(r.width>=120&&r.height>=40&&r.height<=220&&st.visibility!=='hidden'&&st.display!=='none'&&st.opacity!=='0') return 'box'; }
 return 'no';
}catch(e){return 'no';}})()