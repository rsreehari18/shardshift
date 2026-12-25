import {experiment} from './engine.mjs';
const get = id => document.getElementById(id);
const names = ['Modulo', 'Consistent ring', 'Rendezvous'];
const colors = ['#ffa589','#80efd1','#bbaaff'];
let results;

function inspect() {
  const key = get('query').value;
  get('routes').replaceChildren();
  for (const [i, result] of results.entries()) {
    const [from,to] = result.route(key);
    const row = document.createElement('div');
    row.textContent = names[i];
    const path = document.createElement('b');
    path.textContent = from === to ? 'S'+from+' stays' : 'S'+from+' → S'+to;
    path.style.color = colors[i];
    row.append(path);
    get('routes').append(row);
  }
}

function render() {
  const n = Number(get('size').value);
  const change = get('change').value;
  const end = change === 'add' ? n+1 : n-1;
  results = experiment(n, change, Number(get('replicas').value));
  get('num').value = n;
  get('verb').textContent = change === 'add' ? 'joins?' : 'fails?';
  get('scenario').textContent = n+' → '+end+' servers';
  const cards = get('cards');
  cards.replaceChildren();
  const max = Math.max(...results.flatMap(r=>[...r.loads.values()]));
  for (const [i,r] of results.entries()) {
    const card = document.createElement('article');
    card.style.setProperty('--accent',colors[i]);
    card.innerHTML = '<h2>'+names[i]+'</h2><strong>'+(r.moved/100).toFixed(2)+'%</strong>'+
      '<aside>'+r.moved.toLocaleString('en-US')+' keys moved</aside>'+
      '<canvas width="800" height="200" aria-hidden="true"></canvas>'+
      '<div class="load">LOAD BY SERVER <b>'+r.peak.toFixed(2)+'× peak</b></div><div class="bars"></div>';
    const ctx = card.querySelector('canvas').getContext('2d');
    ctx.fillStyle = colors[i];
    for (let k=0; k<400; k++) {
      const moved = r.moves.subarray(25*k,25*k+25).reduce((a,b)=>a+b,0);
      ctx.globalAlpha = 0.08 + 0.92*moved/25;
      ctx.fillRect(k%40*20, Math.floor(k/40)*20, 16,16);
    }
    for (const [node,count] of r.loads) {
      const bar = document.createElement('span');
      bar.style.height = 100*count/max+'%';
      bar.title = 'Server '+node+' · '+count+' keys';
      bar.setAttribute('role','img');
      bar.setAttribute('aria-label',bar.title);
      card.querySelector('.bars').append(bar);
    }
    cards.append(card);
  }
  inspect();
  cards.dataset.rendered = cards.children.length;
}

for (const id of ['size','change','replicas']) get(id).oninput = render;
get('query').oninput = inspect;
get('reset').onclick = () => {
  for (const [id,v] of Object.entries({size:6,change:'add',replicas:64,query:'order/42'})) get(id).value=v;
  render();
};
render();
