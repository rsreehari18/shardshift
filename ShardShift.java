import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;

/** Command-line simulation and reproducible snapshots for the browser. */
public class ShardShift {
    static final int[] POINTS = {1, 8, 64, 256};
    static final int SAMPLE_SIZE = 10_000;
    static final List<String> SAMPLE = IntStream.range(0,SAMPLE_SIZE)
            .mapToObj(i -> "order/" + i).toList();

    record Result(int moved, double peak, Map<Integer,Integer> loads) {}

    static Result compare(Placement a, Placement b, Placement.Strategy method, List<String> keys) {
        if (keys.isEmpty()) throw new IllegalArgumentException("No keys supplied");
        var loads = new TreeMap<Integer,Integer>();
        for (int id : b.members()) loads.put(id,0);
        int moved = 0;
        for (String key : keys) {
            int target = b.owner(method,key);
            if (a.owner(method,key) != target) moved++;
            loads.merge(target,1,Integer::sum);
        }
        double peak = (double)Collections.max(loads.values()) * loads.size() / keys.size();
        return new Result(moved,peak,Collections.unmodifiableMap(loads));
    }

    // Store one owner byte per key. Adjacent experiments reuse the same topology.
    // Each block holds modulo, rendezvous, then four ring configurations.
    static void export(Path path) throws IOException {
        try (var out = new BufferedOutputStream(Files.newOutputStream(path))) {
            for (int n=3; n<=17; n++) {
                for (boolean lost : new boolean[]{false,true}) {
                    Placement cluster = Placement.cluster(n,lost,1);
                    writeOwners(out,cluster,Placement.Strategy.MODULO);
                    writeOwners(out,cluster,Placement.Strategy.RENDEZVOUS);
                    for (int v : POINTS) writeOwners(out,Placement.cluster(n,lost,v),Placement.Strategy.RING);
                }
            }
        }
    }

    private static void writeOwners(OutputStream out, Placement cluster,
                                    Placement.Strategy strategy) throws IOException {
        for (String key : SAMPLE) out.write(cluster.owner(strategy,key));
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--export")) {
            export(Path.of("docs","owners.bin"));
            return;
        }
        if (args.length != 0 && args.length != 3 && args.length != 4)
            throw new IllegalArgumentException("Use: java ShardShift [servers add|lose points [keys.txt]]");
        int n = args.length == 0 ? 6 : Integer.parseInt(args[0]);
        if (n < 2 || n > 255) throw new IllegalArgumentException("Use 2..255 starting servers");
        String event = args.length == 0 ? "add" : args[1];
        if (!Set.of("add","lose").contains(event)) throw new IllegalArgumentException("Use add or lose");
        int points = args.length == 0 ? 64 : Integer.parseInt(args[2]);
        var keys = args.length == 4 ? Files.readAllLines(Path.of(args[3])) : SAMPLE;
        var before = Placement.cluster(n,false,points);
        var after = Placement.cluster(n + (event.equals("add") ? 1 : 0),event.equals("lose"),points);
        System.out.printf("%d keys, %d -> %d servers%n",keys.size(),n,after.members().length);
        for (var method : Placement.Strategy.values()) {
            var r = compare(before,after,method,keys);
            System.out.printf(Locale.ROOT,"%-12s %6d moved  %6.2f%%  peak/mean %.2f  %s%n",
                    method,r.moved,100.0*r.moved/keys.size(),r.peak,r.loads);
        }
    }
}
