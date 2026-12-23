package dev.capsulearena.maps;

import java.util.*;
import dev.capsulearena.maps.api.MissionSpec;


/** Independent local encounters. Times in server ticks. A relative reinforcement
 * time is the earliest dispatch, with a separate limit on simultaneous enemies. */
final class MissionPlan {
    static final int LIMIT=300*20, LIVES=7;
    enum Role {
        // Task HP, built-in unit. A Casting may name another registered unit. All combat
        // properties, control timelines, models and effects come from that unit.
        BLADE(1615,90001), RIFLE(1615,90004), GUN(1140,90002),
        VANGUARD(4275,90001), VETERAN(4275,90004), ARTILLERY(3800,90002),
        SIEGE(38475,90003), SCOUT(5225,90002), SENTINEL(5700,90001),
        DASH(6175,90004), MORTAR(6650,90003), FLANK(6300,90002),
        LANCER(7600,90004), GUARD(26600,90003), SNIPER(26600,90001),
        REPAIR(26600,90004), CARRIER(133000,90002);
        final int hp;
        final String builtin;
        Role(int hp,int builtin){
            this.hp=hp;this.builtin=Integer.toString(builtin);
        }
        boolean boss(){return this==SIEGE||this==CARRIER;}
        boolean elite(){return this==GUARD||this==SNIPER||this==REPAIR;}
        boolean close(){return this==BLADE||this==VANGUARD||this==DASH||this==GUARD;}
        boolean heavy(){return this==GUN||this==ARTILLERY||this==SNIPER||this==MORTAR;}
        String key(){return "enemy."+name().toLowerCase(Locale.ROOT);}
    }
    record Order(int at,Role role,int section,int lane,MissionSpec.Spawn spec,Casting casting){
        Order(int at,Role role,int section,int lane,Casting casting){this(at,role,section,lane,null,casting);}
        boolean required(){return spec!=null?spec.required():role.boss();}
        int hp(){return spec==null?role.hp:spec.hp();}
        String requested(){
            if(spec!=null)return spec.unit();
            var cast=casting.of(role);
            return cast!=null?cast.unit():role.builtin;
        }
        String unit(java.util.function.Predicate<String> registered){
            if(registered.test(requested()))return requested();
            return role.builtin;
        }
    }
    final int limit,lives,goalCount;
    final Map<String,Integer> indices=new HashMap<>();
    final Casting casting;
    MissionPlan(MissionSpec map,Casting casting){
        this.casting=casting;
        sky=false;limit=map.durationTicks();lives=map.lives();cap=map.maxActive();
        var list=new ArrayList<Order>();
        for(var s:map.spawns()){
            indices.put(s.key(),list.size());
            list.add(new Order(s.atTick(),Role.valueOf(s.role().toUpperCase(Locale.ROOT)),0,list.size(),s,casting));
        }
        orders=List.copyOf(list);
        goalCount=(int)orders.stream().filter(Order::required).count();
        left[0]=orders.size();
    }
    final boolean sky;
    final List<Order> orders;
    final int cap;
    final int[] left=new int[3];
    final BitSet down=new BitSet();
    int kills,elapsed;
    MissionPlan(boolean sky,Casting casting){
        this.casting=casting;
        this.sky=sky;cap=sky?10:6;limit=LIMIT;lives=LIVES;goalCount=sky?1:3;
        var wave=new ArrayList<Order>();
        if(sky){
            int[] first={9,10,10,10,10,13,13,13,13,13};
            for(int i=0;i<10;i++)wave.add(new Order(first[i]*20,i<2||i>=5&&i<=7?Role.SCOUT:Role.SENTINEL,0,i,casting));
            int[] second={60,63,65,67,68,69,71,72,73};
            Role[] roles={Role.DASH,Role.FLANK,Role.MORTAR,Role.FLANK,Role.FLANK,Role.FLANK,Role.LANCER,Role.LANCER,Role.LANCER};
            for(int i=0;i<9;i++)wave.add(new Order(second[i]*20,roles[i],1,i,casting));
            wave.add(new Order(2000,Role.GUARD,2,0,casting));
            wave.add(new Order(2020,Role.SNIPER,2,1,casting));
            wave.add(new Order(2040,Role.CARRIER,2,2,casting));
            wave.add(new Order(2060,Role.REPAIR,2,3,casting));
        }else{
            city(wave,casting,5,new int[]{15,34,15,1,1,0});
            city(wave,casting,120,new int[]{18,20,9,0,0,1});
            for(int i=0;i<3;i++)wave.add(new Order(new int[]{20,80,120}[i]*20,Role.SIEGE,2,i,casting));
        }
        wave.sort(Comparator.comparingInt(Order::at));
        orders=List.copyOf(wave);
        for(var o:orders)left[o.section()]++;
    }
    private static void city(List<Order> wave,Casting casting,int at,int[] counts){
        int k=0;
        while(Arrays.stream(counts).sum()!=0)for(int i:new int[]{0,1,1,2,0,1,2,1,3,4,5})
            if(counts[i]>0){
                counts[i]--;
                wave.add(new Order(at*20,Role.values()[i],0,k++,casting));
            }
    }
    boolean eligible(int index){
        var o=orders.get(index);
        return !down.get(index)&&o.at()<=elapsed&&(!sky||o.section()<=gate())
            &&(o.spec()==null||o.spec().after().stream().allMatch(k->down.get(indices.get(k))));
    }
    int gate(){return left[0]>0?0:left[1]>0?1:2;}
    boolean destroyed(int index){
        if(!eligible(index))return false;
        down.set(index);kills++;left[orders.get(index).section()]--;return true;
    }
    int goals(){
        int n=0;
        for(int i=down.nextSetBit(0);i>=0;i=down.nextSetBit(i+1))if(orders.get(i).required())n++;
        return n;
    }
    boolean victory(){return goals()==goalCount;}
    int secondsLeft(){return Math.max(0,(limit-elapsed+19)/20);}
}
