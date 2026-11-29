const fs=require('node:fs'),assert=require('node:assert/strict');
const html=fs.readFileSync('app/src/main/assets/helper.html','utf8'),js=html.split('<script>')[1].split('</script>')[0];
const nodes=new Map();
function element(){return {value:'',textContent:'',className:'',dataset:{},children:[],style:{},hidden:false,checked:false,classList:{toggle(){},add(){},remove(){}},append(...x){this.children.push(...x);},appendChild(x){this.children.push(x);return x;},replaceChildren(...x){this.children=x;},setAttribute(){},addEventListener(n,f){this['on'+n]=f;},dispatchEvent(e){if(this['on'+e.type])this['on'+e.type](e);},scrollIntoView(){},focus(){},click(){},remove(){}};}
for(const m of html.matchAll(/<[^>]+\bid="([^"]+)"[^>]*>/g)){const n=element(),v=m[0].match(/\bvalue="([^"]*)"/);if(v)n.value=v[1];nodes.set(m[1],n);}
const document={getElementById:id=>nodes.get(id)||null,createElement:element,querySelectorAll:()=>[]};
const data=new Map(),localStorage={getItem:k=>data.has(k)?data.get(k):null,setItem:(k,v)=>data.set(k,String(v)),removeItem:k=>data.delete(k)};
const tests=`
 assert.ok(typeof todayRefresh==='function','dashboard startup');
 assert.ok(suggestMatch(['apple','apple'],['apple']).includes('Choose 1'),'matching triple');
 assert.ok(suggestMatch(['a','a','b','b','c','c','d'],['a']).includes('No guaranteed'),'full tray guard');
 const p=chainPlan(new Map([['cheese',6],['milk',2]]),new Map([['milk',3]]),new Map([['cheese',{output:2,inputs:[['milk',1]]}]]));
 assert.equal(p.raw.get('milk'),2,'shared inventory');assert.equal(p.work.get('cheese'),3,'batch count');
 const surplus=chainPlan(new Map([['a',3],['b',1]]),new Map(),new Map([['a',{output:2,inputs:[['raw',1]]}],['b',{output:1,inputs:[['a',1]]}]]));
 assert.equal(surplus.raw.get('raw'),2,'reuse surplus');
 assert.throws(()=>chainPlan(new Map([['a',1]]),new Map(),new Map([['a',{output:1,inputs:[['a',1]]}]])),/cycle/);
 assert.deepEqual(flowerBudget(8,3,2,5),{runs:2,remaining:3,soilNeeded:1});
 assert.deepEqual(flowerBudget(8,3,5,5),{runs:2,remaining:0,soilNeeded:0});
 const t=Date.UTC(2026,10,29,23,59,59);assert.equal(utcRemaining(t),1000);assert.equal(utcDayAt(t+1000),'2026-11-30');
 assert.equal(claimRank({area:'Blueprint daily',day:'2026-11-28',status:'ready'},'2026-11-29'),1);
 assert.equal(claimRank({area:'Cloud main',day:'2026-11-28',status:'ready'},'2026-11-29'),0);
 assert.equal(claimRank({area:'Cloud main',day:'2026-11-28',status:'claimed'},'2026-11-29'),3);
 const cycle=cycleBudget33({stock:30,reserve:6,input:4,goal:20,yield:2,machines:2,minutes:10});
 assert.deepEqual(cycle,{batches:6,needed:10,shortage:16,output:12,minutes:30,firstWave:2,stockAfter:6});
 const low=cycleBudget33({stock:2,reserve:5,input:2,goal:4,yield:1,machines:2,minutes:10});
 assert.equal(low.batches,0);assert.equal(low.shortage,11);assert.equal(low.minutes,0);
 const ms=Date.UTC(2026,10,29,12),base={name:'A',item:'milk',goal:8,done:0,due:ms+1000,mode:'deliver'};
 const mp=missionPlan34([base,{...base,name:'B',due:ms+2000},{...base,name:'C',mode:'produce'},{...base,name:'expired',due:ms-1}],new Map([['milk',10]]),ms);
 assert.equal(mp.deliver.length,2);assert.equal(mp.deliver[0].allocated,8);assert.equal(mp.deliver[1].allocated,2);assert.equal(mp.shortage.get('milk'),6);assert.equal(mp.produce[0].remaining,8);assert.equal(mp.balance.get('milk'),0);
 assert.equal(nextFriday34(ms),Date.UTC(2026,11,4));assert.equal(nextFriday34(Date.UTC(2026,11,4)),Date.UTC(2026,11,11));
 assert.deepEqual(droplets34(150,160),{next:200,reached:2});assert.deepEqual(droplets34(400,0),{next:null,reached:0});
 const surplusCycle=cycleBudget33({stock:100,reserve:10,input:2,goal:5,yield:2,machines:4,minutes:10});
 assert.equal(surplusCycle.batches,3);assert.equal(surplusCycle.output,6);assert.equal(surplusCycle.minutes,10);
 `;
new Function('document','localStorage','window','setInterval','setTimeout','Event','assert',js+'\n'+tests)(document,localStorage,{},()=>0,()=>0,class{constructor(type){this.type=type;}},assert);
console.log('Dashboard startup and 30 regression assertions passed (simulated DOM).');
