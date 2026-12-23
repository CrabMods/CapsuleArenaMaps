package dev.capsulearena.maps.api;

import java.util.*;
import java.util.regex.Pattern;

/** A mission only references complete, server-selected units. Time in ticks, HP in source units. */
public record MissionSpec(int version,String id,String title,String dimension,Point entry,int durationTicks,
                          int readyTicks,int lives,int maxActive,List<Spawn> spawns) {
    private static final Pattern KEY=Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> ROLES=Set.of("blade","rifle","gun","vanguard","veteran","artillery",
        "siege","scout","sentinel","dash","mortar","flank","lancer","guard","sniper","repair","carrier");
    static void check(boolean b,String reason){if(!b)throw new IllegalArgumentException(reason);}
    public static String key(String k){
        check(k!=null&&k.length()<=120&&KEY.matcher(k).matches()&&!k.contains("..")&&!k.contains("//")&&!k.contains(":/")&&!k.endsWith("/"),"invalid key "+k);
        return k;
    }
    public record Point(double x,double y,double z) {
        public Point {check(Math.abs(x)<29999980&&Math.abs(z)<29999980&&y>=-2032&&y<2032,"invalid coordinates");}
    }
    public record Spawn(String key,int atTick,Point position,String role,String unit,int hp,boolean required,List<String> after) {
        public Spawn {
            check(key!=null&&key.matches("[a-z0-9_.-]{1,48}")&&atTick>=0&&position!=null,"invalid spawn");
            check(role!=null&&ROLES.contains(role),"unknown behavior for "+key);
            check(unit!=null&&unit.matches("[0-9]{1,9}"),"expected unit registry ID for "+key);
            check(hp>=0&&hp<=10000000,"invalid HP for "+key);
            after=after==null?List.of():List.copyOf(after);
            check(after.size()<=128,"too many dependencies");
        }
    }
    public MissionSpec {
        check(version==1,"unsupported mission format "+version);
        key(id);key(dimension);
        check(title!=null&&!title.isBlank()&&title.length()<=64&&entry!=null,"invalid title or entry");
        check(durationTicks>0&&durationTicks<=72000&&readyTicks>=0&&readyTicks<=1200&&lives>=1&&lives<=99&&maxActive>=1&&maxActive<=64,"invalid duration, lives or active limit");
        check(spawns!=null&&!spawns.isEmpty()&&spawns.size()<=512,"expected 1..512 spawns");
        spawns=List.copyOf(spawns);
        var seen=new HashSet<String>();
        for(var spawn:spawns){
            check(spawn.atTick()<durationTicks,"spawn after deadline: "+spawn.key());
            check(seen.containsAll(spawn.after()),"after must reference earlier entries: "+spawn.key());
            check(seen.add(spawn.key()),"duplicate spawn: "+spawn.key());
        }
        check(spawns.stream().anyMatch(Spawn::required),"missing required target");
    }
}
