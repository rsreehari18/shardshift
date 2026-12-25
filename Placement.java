import java.util.*;
import java.util.stream.IntStream;

/** Immutable partition maps. IDs survive scaling and are never renumbered. */
public final class Placement {
    public enum Strategy { MODULO, RING, RENDEZVOUS }

    private final int[] members;
    private final NavigableMap<Long,Integer> ring = new TreeMap<>();

    public Placement(int[] servers, int points) {
        if (servers.length == 0 || points < 1 || points > 512)
            throw new IllegalArgumentException("Need members and 1..512 points");
        members = servers.clone();
        Arrays.sort(members);
        for (int i=0; i<members.length; i++) {
            int id = members[i];
            if (id <= 0 || (i > 0 && members[i-1] == id))
                throw new IllegalArgumentException("Use distinct positive server IDs");
            for (int j=0; j<points; j++) {
                // The lower server ID wins any point collision regardless of discovery order.
                ring.putIfAbsent(hash("node/" + id + "/" + j), id);
            }
        }
    }

    public static Placement cluster(int size, boolean omitSecond, int points) {
        if (size < 2 || size > 256) throw new IllegalArgumentException("Use 2..256 servers");
        return new Placement(IntStream.rangeClosed(1,size)
                .filter(id -> !omitSecond || id != 2).toArray(), points);
    }

    public int[] members() {
        return members.clone();
    }

    // 32-bit FNV-1a over UTF-16 code units followed by a final avalanche.
    static long hash(String text) {
        int h = 0x811c9dc5;
        for (int i=0; i<text.length(); i++) h = (h ^ text.charAt(i)) * 16777619;
        h = (h ^ (h >>> 16)) * 0x85ebca6b;
        h = (h ^ (h >>> 13)) * 0xc2b2ae35;
        return Integer.toUnsignedLong(h ^ (h >>> 16));
    }

    public int owner(Strategy method, String key) {
        return switch (method) {
            case MODULO -> members[(int)(hash(key) % members.length)];
            case RING -> {
                var clockwise = ring.ceilingEntry(hash(key));
                yield (clockwise == null ? ring.firstEntry() : clockwise).getValue();
            }
            case RENDEZVOUS -> {
                long best = -1;
                int winner = 0;
                for (int id : members) {
                    long score = hash(key + ":" + id);
                    if (score > best) {
                        best = score;
                        winner = id;
                    }
                }
                yield winner;
            }
        };
    }
}
