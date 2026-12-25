import java.util.*;

public class PlacementTest {
    static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    static void bad(int[] ids, int points) {
        try {
            new Placement(ids,points);
            throw new AssertionError("Invalid input accepted");
        } catch (IllegalArgumentException expected) { }
    }

    static void membershipChanges() {
        for (int n=2;n<=13;n++) for (int v : ShardShift.POINTS) {
            var before = Placement.cluster(n,false,v);
            for (boolean loss : new boolean[]{false,true}) {
                var after = Placement.cluster(loss ? n : n+1,loss,v);
                for (var strategy : Placement.Strategy.values()) {
                    var keys = ShardShift.SAMPLE.subList(0,1000);
                    var stats = ShardShift.compare(before,after,strategy,keys);
                    check(stats.loads().values().stream().mapToInt(x->x).sum()==keys.size());
                    if (strategy==Placement.Strategy.MODULO) continue;
                    int changed=0;
                    for (String key : keys) {
                        int a = before.owner(strategy,key), b = after.owner(strategy,key);
                        if (a!=b) changed++;
                        if (loss) check((a!=b)==(a==2));
                        else if (a!=b) check(b==n+1);
                    }
                    check(stats.moved()==changed);
                }
            }
        }
    }

    static void referenceScan() {
        int[] members={8,3,6};
        var cluster=new Placement(members,1);
        var ordered=new Placement(new int[]{3,6,8},1);
        boolean wrapped=false;
        for (String key : ShardShift.SAMPLE) {
            long point=Placement.hash(key);
            long best=Long.MAX_VALUE;
            int expected=0;
            for (int id : members) {
                long slot=Placement.hash("node/"+id+"/0");
                long distance=(slot-point) & 0xffffffffL;
                if (distance<best) { best=distance; expected=id; }
            }
            if (point+best>0xffffffffL) wrapped=true;
            check(expected==cluster.owner(Placement.Strategy.RING,key));
            for (var strategy : Placement.Strategy.values())
                check(cluster.owner(strategy,key)==ordered.owner(strategy,key));
        }
        check(wrapped);
    }

    public static void main(String[] args) {
        bad(new int[]{},1);
        bad(new int[]{1,1},4);
        bad(new int[]{1,2},0);
        membershipChanges();
        referenceScan();
        var a=Placement.cluster(6,false,64);
        var b=Placement.cluster(7,false,64);
        var failed=Placement.cluster(6,true,64);
        int[] counts={8637,1371,1388};
        int[] remapped={8397,1430,1673};
        for (var m : Placement.Strategy.values()) {
            check(ShardShift.compare(a,b,m,ShardShift.SAMPLE).moved()==counts[m.ordinal()]);
            var loss=ShardShift.compare(a,failed,m,ShardShift.SAMPLE);
            check(loss.moved()==remapped[m.ordinal()]);
            check(!loss.loads().containsKey(2));
            var hot=ShardShift.compare(a,b,m,Collections.nCopies(1000,"hot"));
            check(hot.peak()==7.0);
        }
        System.out.println("96 topologies, reference scan and published example passed");
    }
}
