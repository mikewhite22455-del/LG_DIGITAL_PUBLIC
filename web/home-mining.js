(()=>{
const models=[["Bitmain Antminer Z15 Pro",2780,2890,27.3,"equihash"],["Bitmain Antminer S21 Pro",3510,4290,13.064,"sha256"],["Bitmain Antminer S21 XP",3645,6150,15.088000000000001,"sha256"],["MicroBT WhatsMiner M60S",3440,3190,10.395999999999999,"sha256"],["Bitmain Antminer L9 (16 GH/s)",3360,11400,25.919999999999998,"scrypt"],["IceRiver KS5L (12 TH/s)",3400,2890,9.36,"kheavyhash"],["IceRiver KS0 Ultra",100,349,0.312,"home"],["Canaan Avalon Nano 3S",140,269,0.3312,"home"],["Bitaxe Gamma 601 Solo Miner",18,189,0.06716,"home"]];
const photos=[
['Z15-pro-min.jpg','bitmain-antminer-z15-pro-840k-zec-zcash-miner','/assets/miners/z15-pro.jpg'],
['s21pro-234.webp','bitmain-antminer-s21-pro-234t-btc-bitcoin-miner','/assets/miners/s21-pro.webp'],
['Bitmain-Antminer-S21-XP-270T.webp','bitmain-antminer-s21-xp-270t-3645w-btc-miner','/assets/miners/s21-xp.webp'],
['M60S-min.jpg','microbt-whatsminer-m60s-btc-air-cooling-miner'],
['Antminerl9.webp','bitmain-antminer-l9-16g-17g-ltc-doge-miner','/assets/miners/l9.webp']];
const $=id=>document.getElementById(id),box=$('mining');
const money=v=>v.toLocaleString('en-CA',{style:'currency',currency:'CAD'});
const valid=el=>el.value!==''&&el.checkValidity();
const controls=['model','hydro','other','gross','cost','units'];
models.forEach(([n],i)=>$('model').add(new Option(n,i)));
function select(){
 const i=+$('model').value,[name,w,p,g,cat]=models[i],photo=photos[i];
 $('cost').value=(p*1.38).toFixed(2);$('gross').value=(g*1.38).toFixed(3);
 $('watts').textContent=w.toLocaleString()+' W per miner';
 $('shop').href='/miner-store?cat='+cat;
 $('photo').replaceChildren();
 if(photo){
 const img=new Image();img.alt=name;img.referrerPolicy='no-referrer';
 const link=document.createElement('a');link.href='https://yesmining.io/product/'+photo[1]+'/';link.target='_blank';link.rel='noopener noreferrer';link.textContent=i===1?'YesMining · Pro series ↗':'YesMining photo ↗';
 img.onerror=()=>{if(photo[2]&&!img.dataset.local){img.dataset.local='1';img.src=photo[2];link.textContent='Catalog image · YesMining listing ↗'}else{img.remove();link.textContent='View YesMining photo ↗'}};
 img.src='https://yesmining.io/wp-content/uploads/2025/10/'+photo[0];$('photo').append(img,link)
 }else $('photo').textContent='No verified photo for this model';
 calc()
}
function calc(){
 if(!controls.slice(1).every(id=>valid($(id)))){$('output').textContent='Enter valid values in all fields. Use a positive purchase price and a whole number of machines.';return}
 const qty=+$('units').value,kwh=models[+$('model').value][1]*24/1000*qty,price=+$('cost').value*qty,gross=+$('gross').value*qty;
 $('output').innerHTML='<div class="summary">'+kwh.toFixed(2)+' kWh/day · '+money(price)+' hardware · '+money(gross)+'/day gross</div>'+['hydro','other'].map((id,i)=>{
 const rate=+$(id).value,power=kwh*rate,net=gross-power;
 return '<article><h3>Site '+(i?'B':'A')+' &nbsp; · &nbsp; '+rate.toFixed(3)+' CAD/kWh</h3><b class="'+(net<0?'loss':'gain')+'">'+money(net)+'</b> / day after hydro<br>Power per day <strong>'+money(power)+'</strong><br>30 days after hydro <strong>'+money(net*30)+'</strong><br>Year 1 ROI <strong>'+((365*net-price)/price*100).toFixed(1)+'%</strong><br>Payback <strong>'+(net>0?Math.ceil(price/net)+' days':'No payback')+'</strong></article>'
 }).join('')+'<div class="summary">30-day power cost difference &nbsp; '+money(Math.abs(+$('hydro').value- +$('other').value)*30*kwh)+'</div>'
}
$('model').onchange=select;controls.slice(1).forEach(id=>$(id).oninput=calc);
const open=()=>{box.hidden=false;box.style.setProperty('--lab-offset',((document.querySelector('.mobile-head')?.offsetHeight||0)+12)+'px');box.scrollIntoView({block:'start'});$('model').focus({preventScroll:true})};
document.querySelectorAll('a[href="#mining"]').forEach(a=>a.onclick=e=>{e.preventDefault();open()});
$('hideLab').onclick=()=>{box.hidden=true;document.querySelector('a[aria-label="Open Mining Lab"]')?.offsetWidth?document.querySelector('a[aria-label="Open Mining Lab"]').scrollIntoView({block:'center'}):document.querySelector('.mobile-cards')?.scrollIntoView({block:'center'})};
if(location.hash==='#mining')open();select()
})();
