/* Tool-only namespace. No account token access or network transmission. */
window.lifeToolSafety = Object.freeze({
  escape(value) { return String(value).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); },
  dark(value) {
    const n=(v,a,b)=>Number.isFinite(v)&&v>=a&&v<=b;
    return Array.isArray(value)?value.slice(-300).filter(r=>r&&n(r.t,0,8640000000000000)&&n(r.sec,0,480)&&[180,300,480].includes(r.planned)&&n(r.veil,30,85)&&n(r.pre,0,10)&&n(r.post,0,10)&&typeof r.out==='boolean').map(r=>({t:r.t,sec:r.sec,planned:r.planned,veil:r.veil,pre:r.pre,post:r.post,out:r.out,mid:Array.isArray(r.mid)?r.mid.slice(0,10).filter(x=>x&&typeof x==='object'&&Object.values(x).every(v=>typeof v==='number'&&Number.isFinite(v))):[]})):[];
  },
  urge(value) {
    const n=(v,a,b)=>Number.isFinite(v)&&v>=a&&v<=b;
    const triggers=['深夜','无聊','压力大','一个人待着','喝了酒','情绪低落','刷到相关内容','房间太安静'];
    const records=value&&Array.isArray(value.records)?value.records.slice(-300).filter(r=>r&&n(r.t,0,8640000000000000)&&['sos','delay'].includes(r.kind)&&['passed','failed','unsure'].includes(r.outcome)&&(r.before===null||n(r.before,0,10))&&n(r.after,0,10)).map(r=>({t:r.t,kind:r.kind,outcome:r.outcome,before:r.before,after:r.after,text:typeof r.text==='string'?r.text.slice(0,500):'',triggers:Array.isArray(r.triggers)?r.triggers.filter(t=>triggers.includes(t)).slice(0,8):[]})):[];
    const checks=Object.create(null);
    if(value&&value.checks&&typeof value.checks==='object'&&!Array.isArray(value.checks))for(const key of Object.keys(value.checks).sort().slice(-60))if(/^\d{4}-\d{2}-\d{2}$/.test(key)&&Array.isArray(value.checks[key]))checks[key]=[...new Set(value.checks[key].filter(v=>['phone','apps','tomorrow','open','sleep'].includes(v)))];
    return {records,checks};
  }
});
