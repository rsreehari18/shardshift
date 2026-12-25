// Deterministic 32-bit mixing for simulated routing. Inputs are stable string IDs.
export function hash(text) {
  let h = 2166136261;
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 16777619);
  h = Math.imul(h ^ (h >>> 16), 0x85ebca6b);
  h = Math.imul(h ^ (h >>> 13), 0xc2b2ae35);
  return (h ^ (h >>> 16)) >>> 0;
}

export function owners(ids, replicas) {
  if (!ids.length || new Set(ids).size !== ids.length ||
      !Number.isInteger(replicas) || replicas < 1 || replicas > 512) throw Error('Invalid topology');
  const nodes = [...ids].sort((a,b) => a-b);
  const ring = nodes.flatMap(id => Array.from({length:replicas}, (_, i) =>
    ({id, point:hash('node/' + id + '/' + i)})));
  ring.sort((a,b) => a.point - b.point || a.id - b.id);
  return {
    modulo: key => nodes[hash(key) % nodes.length],
    ring(key) {
      const point = hash(key);
      let lo = 0, hi = ring.length;
      while (lo < hi) {
        const mid = (lo + hi) >>> 1;
        if (ring[mid].point < point) lo = mid + 1;
        else hi = mid;
      }
      return ring[lo % ring.length].id;
    },
    rendezvous(key) {
      let best = -1, winner;
      for (const id of nodes) {
        const score = hash(key + ':' + id);
        if (score > best) { winner = id; best = score; }
      }
      return winner;
    }
  };
}

export const strategies = ['modulo','ring','rendezvous'];
export function experiment(size, change, replicas, count = 10000) {
  if (!Number.isInteger(size) || size < 2 || size > 32 || !['add','lose'].includes(change)
      || !Number.isInteger(count) || count < 1 || count > 100000) throw Error('Invalid experiment');
  const before = Array.from({length:size}, (_, i) => i + 1);
  const after = change === 'add' ? [...before, size+1] : before.filter(id => id !== 2);
  const a = owners(before, replicas), b = owners(after, replicas);
  return strategies.map(method => {
    const loads = new Map(after.map(id => [id,0]));
    const moves = new Uint8Array(count);
    let moved = 0;
    const route = key => [a[method](key), b[method](key)];
    for (let i = 0; i < count; i++) {
      const [from,to] = route('order/' + i);
      loads.set(to, loads.get(to)+1);
      if (from !== to) { moves[i] = 1; moved++; }
    }
    return {method, moved, moves, loads, route,
      peak: Math.max(...loads.values()) * after.length / count};
  });
}
