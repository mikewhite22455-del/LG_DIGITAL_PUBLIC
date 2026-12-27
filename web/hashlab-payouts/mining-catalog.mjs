// Public reference catalog; a setup listing is NOT a verified payout integration.
// NiceHash enabled marketplace algorithms read from official public API on 2026-12-25.
// 2Miners coin coverage from https://github.com/2miners/apidoc plus its Pearl pool guide.
export const algorithms=Object.freeze([
 ["SCRYPT","Scrypt"],["SHA256","SHA-256"],["X11","X11"],["NEOSCRYPT","NeoScrypt"],["DAGGERHASHIMOTO","DaggerHashimoto / Ethash"],["EQUIHASH","Equihash (200,9)"],["SHA256ASICBOOST","SHA-256 AsicBoost"],["ZHASH","ZHash"],["RANDOMXMONERO","RandomX / Monero"],["EAGLESONG","Eaglesong"],["KAWPOW","KawPoW"],["BEAMV3","BeamV3"],["OCTOPUS","Octopus"],["AUTOLYKOS","Autolykos / Autolykos2"],["ETCHASH","Etchash"],["KHEAVYHASH","kHeavyHash"],["NEXAPOW","NexaPow"],["ALEPHIUM","Alephium"],["SHA256ASICBOOST_USDT","SHA-256 AsicBoost (NiceHash USDT)"],["ZELHASH","ZelHash"],["PEARLHASH","PearlHash"],["BLAKE3","Blake3"],["CUCKOO","Cuckoo family"],["CUSTOM","Other / custom algorithm"]
]);
export const poolProviders=Object.freeze([
 {id:"2miners",name:"2Miners",url:"https://2miners.com/",cap:"ZEC team payout ledger verified; other coins setup only"},
 {id:"nicehash",name:"NiceHash",url:"https://www.nicehash.com/",cap:"Official marketplace; account payout adapter pending read-only authorization"},
 {id:"viabtc",name:"ViaBTC",url:"https://www.viabtc.com/",cap:"Official setup; account payout adapter pending"},
 {id:"f2pool",name:"F2Pool",url:"https://www.f2pool.com/",cap:"Official setup; account payout adapter pending"},
 {id:"antpool",name:"AntPool",url:"https://www.antpool.com/",cap:"Official setup; account payout adapter pending"},
 {id:"foundry",name:"Foundry USA",url:"https://foundrydigital.com/",cap:"Official setup; access availability may vary"},
 {id:"braiins",name:"Braiins Pool",url:"https://braiins.com/pool",cap:"Official setup; account payout adapter pending"},
 {id:"luxor",name:"Luxor",url:"https://luxor.tech/",cap:"Official setup; account payout adapter pending"},
 {id:"spiderpool",name:"SpiderPool",url:"https://www.spiderpool.com/",cap:"Official setup; account payout adapter pending"},
 {id:"kryptex",name:"Kryptex Pool",url:"https://pool.kryptex.com/en",cap:"PPS+ and other pool modes; account monitoring pending"},
 {id:"litecoinpool",name:"LitecoinPool.org",url:"https://www.litecoinpool.org/",cap:"Scrypt LTC and DOGE team mining; account monitoring pending"},
 {id:"miningdutch",name:"Mining-Dutch",url:"https://www.mining-dutch.nl/",cap:"Multi-coin team pool modes; account monitoring pending"},
 {id:"ocean",name:"OCEAN",url:"https://ocean.xyz/",cap:"Bitcoin team pool setup; account monitoring pending"},
 {id:"mrr",name:"MiningRigRentals",url:"https://www.miningrigrentals.com/",cap:"Hashpower marketplace, not a team pool; account monitoring pending"},
 {id:"nanopool",name:"Nanopool",url:"https://nanopool.org/",cap:"Multi-coin team pool setup; account monitoring pending",directory:false},
 {id:"moneroocean",name:"MoneroOcean",url:"https://moneroocean.stream/",cap:"XMR team pool setup; account monitoring pending",directory:false},
 {id:"lgpool",name:"LG Pool (future)",url:null,cap:"Not available yet; separate development and testing"},
 {id:"custom",name:"Other / custom pool",url:null,cap:"Manual setup only; no remote scan or arbitrary URL fetch"}
]);
const coinIcons=Object.freeze({"BTC":"/assets/coins/coin_btc.png","BCH":"/assets/coins/coin_bch.png","ZEC":"/assets/coins/coin_zec.png","XMR":"/assets/coins/coin-xmr.png","LTC":"/assets/coins/coin_ltc.png","DOGE":"/assets/coins/coin_doge.png","KAS":"/assets/coins/coin_kas.svg"});
const providerIcons=Object.freeze({"2miners":"/assets/mining-partners/2miners.svg","nicehash":"/assets/nicehash-favicon.png","viabtc":"/assets/mining-partners/viabtc.png","f2pool":"/assets/mining-partners/f2pool.png","antpool":"/assets/mining-partners/antpool.png","foundry":"/assets/mining-partners/foundry.png","braiins":"/assets/mining-partners/braiins.svg","luxor":"/assets/mining-partners/luxor.svg","spiderpool":"/assets/mining-partners/spiderpool.ico","kryptex":"/assets/mining-partners/kryptex.png","litecoinpool":"/assets/mining-partners/litecoinpool.ico","miningdutch":"/assets/mining-partners/mining-dutch.png","ocean":"/assets/mining-partners/ocean.svg","mrr":"/assets/mining-partners/mrr.png","ckpool":"/assets/mining-partners/ckpool.svg","publicpool":"/assets/mining-partners/publicpool.png","lgpool":"/assets/android/lg_digital_emblem.png"});
// Monero symbol: Official Monero Project media kit, CC BY-SA 4.0 (unchanged).
export const poolCoins=Object.freeze(["ZEC","BTC","BCH","LTC","DOGE","XMR","KAS","ETC","ETHW","RVN","ERG","FLUX","CKB","DASH","NEXA","BTG","ZEPH","NEOX","XNA","GRIN","MWC","CTXC","AE","BEAM","QUAI","PRL","CUSTOM"]);
export function resolveSetup({provider,algorithm,coin}){
 const p=poolProviders.find(x=>x.id===provider);
 if(!p||!algorithms.some(a=>a[0]===algorithm)||!poolCoins.includes(coin))return {supported:false,url:null,status:"Select a listed provider, algorithm and coin"};
 if(provider==="2miners"&&algorithm==="EQUIHASH"&&coin==="ZEC")return {supported:true,url:"https://zec.2miners.com/help",status:"Read-only ZEC team payout monitoring available. Enter public transparent ZEC payout address below."};
 return {supported:false,url:p.url,status:p.cap+". Verify the exact algorithm, coin, stratum protocol and regional availability on the provider site. No actual payout balance is assumed."};
}
// Never infer a different algorithm from the chosen provider. Custom values are local labels only.
export function mountSetupCatalog(host,onSelection){
 const div=document.createElement("div");div.className="hlp-setup-catalog";host.append(div);
 const title=document.createElement("h3");title.textContent="Universal mining setup";div.append(title);
 const fields=document.createElement("div");fields.className="hlp-setup-grid";div.append(fields);
 const add=(label,list,initial,icons=null)=>{const l=document.createElement("label");l.textContent=label;const s=document.createElement("select");const prompt=document.createElement("option");prompt.value="";prompt.textContent=label==="Pool mode / marketplace"?"Choose pool / market":"Choose "+label.toLowerCase();s.append(prompt);for(const [value,name] of list){const o=document.createElement("option");o.value=value;o.textContent=name;s.append(o)}s.value=initial;if(icons){const wrap=document.createElement("span");wrap.className="hlp-select-icon-wrap";const mark=document.createElement("img");mark.className="hlp-select-mark";mark.alt="";const updateIcon=()=>{const src=icons[s.value];mark.hidden=!src;wrap.classList.toggle("has-mark",!!src);if(src)mark.src=src;else mark.removeAttribute("src")};s.addEventListener("change",updateIcon);wrap.append(mark,s);l.append(wrap);updateIcon()}else l.append(s);fields.append(l);return s;};
 const device=add("Hardware", [["ASIC","ASIC"],["GPU","GPU"],["CPU","CPU"],["CUSTOM","Other / custom"]],"");
 const algo=add("Algorithm",algorithms,"");
 const coin=add("Mined coin",poolCoins.map(c=>[c,c==="CUSTOM"?"Other / custom":c]),"",coinIcons);
 const provider=add("Pool mode / marketplace",poolProviders.map(p=>[p.id,p.name]),"",providerIcons);
 const note=document.createElement("p");note.className="hlp-sub";note.textContent="Desktop: use Find Local Miners for opt-in detection on your local network. Browser cannot discover LAN devices. Setup links are read-only; no settings, orders or referrals are applied automatically.";div.append(note);
 const status=document.createElement("p");status.className="hlp-status";status.setAttribute("role","status");div.append(status);
 const link=document.createElement("a");link.target="_blank";link.rel="noopener noreferrer";link.textContent="Open official provider setup";link.className="hlp-official-provider";div.append(link);
 const custom=document.createElement("input");custom.type="text";custom.placeholder="Optional custom hardware / algorithm / pool label";custom.autocomplete="off";custom.hidden=true;div.append(custom);

 const directory=document.createElement("section");directory.className="hlp-pool-directory";const heading=document.createElement("h3");heading.textContent="Mining pool & marketplace directory";directory.append(heading);const info=document.createElement("p");info.className="hlp-sub";info.textContent="Official provider links. Listing is not a partnership or verified account connection.";directory.append(info);const grid=document.createElement("div");grid.className="hlp-pool-grid";directory.append(grid);
 const logos={"2miners":"2miners.svg",nicehash:"nicehash.svg",viabtc:"viabtc.png",f2pool:"f2pool.png",braiins:"braiins.svg",luxor:"luxor.svg",foundry:"foundry.png",antpool:"antpool.png",spiderpool:"spiderpool.ico",kryptex:"kryptex.png",litecoinpool:"litecoinpool.ico",miningdutch:"mining-dutch.png",ocean:"ocean.svg",mrr:"mrr.png"};
 for(const p of poolProviders.filter(p=>p.url&&p.directory!==false)){const card=document.createElement("a");card.className="hlp-pool-card";card.href=p.url;card.target="_blank";card.rel="noopener noreferrer";if(logos[p.id]){const img=document.createElement("img");img.src="/assets/mining-partners/"+logos[p.id];img.alt=p.name;img.loading="lazy";const plate=document.createElement("div");plate.className="hlp-logo-plate"+(["2miners","miningdutch","mrr"].includes(p.id)?" light":"");if(p.id==="litecoinpool"){const word=document.createElement("span");word.className="hlp-litecoin-wordmark";const bold=document.createElement("b");bold.textContent="litecoin";word.append(bold,document.createTextNode("pool.org"));plate.append(word)}else plate.append(img);card.append(plate)}const name=document.createElement("strong");name.textContent=p.name;card.append(name);const badge=document.createElement("small");badge.textContent=p.id==="2miners"?"ZEC ledger supported":"Setup link";card.append(badge);grid.append(card)}div.append(directory);
 const update=()=>{const selection={provider:provider.value,algorithm:algo.value,coin:coin.value,hardware:device.value};const complete=[selection.hardware,selection.algorithm,selection.coin,selection.provider].every(Boolean);const r=complete?resolveSetup(selection):{supported:false,url:null,status:"Choose hardware, algorithm, mined coin and pool to see setup and payout availability.",selectionIncomplete:true};status.textContent=r.status;link.hidden=!r.url;if(r.url)link.href=r.url;else link.removeAttribute("href");custom.hidden=![device.value,algo.value,coin.value].includes("CUSTOM")&&provider.value!=="custom";onSelection?.(r,selection);};
 for(const s of [device,algo,coin,provider])s.addEventListener("change",update);update();return ()=>div.remove();
}
