import { test } from 'node:test';
import assert from 'node:assert/strict';
import { experiment, owners, strategies, hash } from './docs/engine.mjs';

test('each key is accounted for once across 96 membership changes', () => {
  for (let n=2; n<=13; n++) for (const op of ['add','lose']) for (const v of [1,8,64,256]) {
    for (const result of experiment(n,op,v,1000)) {
      assert.equal([...result.loads.values()].reduce((a,b)=>a+b),1000);
      assert.equal(result.moves.reduce((a,b)=>a+b),result.moved);
      if (result.method === 'modulo') continue;
      for (let i=0; i<1000; i++) {
        const [from,to] = result.route('order/'+i);
        if (op === 'add' && from !== to) assert.equal(to,n+1);
        if (op === 'lose') assert.equal(from !== to,from === 2);
      }
    }
  }
});
test('binary search matches a clockwise scan, including wraparound', () => {
  const ids = [3,6,8];
  const ring = owners(ids,1);
  const points = ids.map(id => [hash('node/'+id+'/0'),id]).sort((a,b)=>a[0]-b[0]);
  for (let i=0;i<10000;i++) {
    const expected = points.find(([p])=>p>=hash(String(i))) ?? points[0];
    assert.equal(ring.ring(String(i)),expected[1]);
  }
});
test('order of discovery cannot change placement', () => {
  const a=owners([2,1,3],8), b=owners([3,2,1],8);
  for (const m of strategies) for (let i=0;i<100;i++) assert.equal(a[m]('k'+i), b[m]('k'+i));
});
test('rejects empty or ambiguous configurations', () => {
  assert.throws(()=>owners([],16));
  assert.throws(()=>owners([1,1],16));
  assert.throws(()=>experiment(1,'lose',8));
  assert.throws(()=>experiment(4,'add',0));
});
