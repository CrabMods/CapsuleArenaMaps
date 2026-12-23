package dev.capsulearena.maps;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import dev.capsulearena.maps.api.MissionSpec;
import dev.capsulearena.maps.api.MissionSpec.*;
class MissionApiTest {
    private static final Casting CAST=Casting.parse(new java.io.StringReader("""
        {"version":1,"roles":{"scout":{"unit":"70002"},"sentinel":{"unit":"70003"},
         "siege":{"unit":"70004","weapon":2},"carrier":{"unit":"70005"},"repair":{"unit":"70006","repairs":true}}}"""));
    private final Point point=new Point(1,60,4);
    private Spawn spawn(String key,int tick,boolean required,List<String> after){
        return new Spawn(key,tick,point,"rifle","70001",5555,required,after);
    }
    private MissionSpec make(Spawn... orders){
        return new MissionSpec(1,"demo:wave","Demo","demo:empty",point,400,20,2,2,List.of(orders));
    }
    @Test void completeUnitsSelectedPerEnemy(){
        var p=new MissionPlan(true,CAST);
        var stock=p.orders.get(0);var other=p.orders.get(2);
        var partial=Set.of("70002","90001","90002","90003","90004");
        assertEquals("70002",stock.unit(partial::contains));assertEquals("90001",other.unit(partial::contains));
        assertEquals("90002",stock.unit(k->false));assertEquals("70003",other.unit(k->true));
        assertEquals(5225,stock.hp());assertEquals(5700,other.hp());
        var entry=new MissionPlan(make(spawn("goal",25,true,List.of())),CAST).orders.getFirst();
        assertEquals("70001",entry.unit(k->true));assertEquals("90004",entry.unit(k->false));assertEquals(5555,entry.hp());
    }
    @Test void onlyCurrentRunsPrerequisitesCount(){
        var m=make(spawn("first",7,false,List.of()),spawn("final",23,true,List.of("first")));
        var p=new MissionPlan(m,Casting.NONE);p.elapsed=7;assertTrue(p.destroyed(0));assertFalse(p.eligible(1));
        p.elapsed=23;assertTrue(p.eligible(1));
        var other=new MissionPlan(m,Casting.NONE);other.elapsed=23;assertFalse(other.eligible(1));
        assertEquals(2,other.lives);assertEquals(2,other.cap);assertEquals(19,other.secondsLeft());
    }
    @Test void countAndContentAreBothMandatory(){
        var a=RosterDigest.compute(List.of("1","2"),"pack",k->"model",Map.of("1",new byte[]{1}));
        assertTrue(a.accepts(2,RosterDigest.compute(List.of("2","1"),"pack",k->"model",Map.of("1",new byte[]{1})).hash()));
        assertFalse(a.accepts(1,a.hash()));
        assertFalse(a.accepts(2,RosterDigest.compute(List.of("1","3"),"pack",k->"model",Map.of("1",new byte[]{1})).hash()));
        assertFalse(a.accepts(2,RosterDigest.compute(List.of("1","2"),"pack",k->"model",Map.of("1",new byte[]{2})).hash()));
        assertFalse(a.accepts(2,RosterDigest.compute(List.of("1","2"),"other",k->"model",Map.of("1",new byte[]{1})).hash()));
        assertFalse(a.accepts(2,RosterDigest.compute(List.of("1","2"),"pack",k->"gun",Map.of("1",new byte[]{1})).hash()));
        assertFalse(new RosterDigest(0,"").accepts(0,""));
    }
    @Test void invalidEntries(){
        var a=spawn("a",0,false,List.of());
        assertThrows(IllegalArgumentException.class,()->make(a));
        assertThrows(IllegalArgumentException.class,()->make(a,spawn("a",3,true,List.of())));
        assertThrows(IllegalArgumentException.class,()->make(spawn("a",2,true,List.of("b"))));
        assertThrows(IllegalArgumentException.class,()->make(spawn("a",400,true,List.of())));
        assertThrows(IllegalArgumentException.class,()->new Spawn("a",2,point,"blade","model:bad",-1,true,List.of()));
        assertThrows(IllegalArgumentException.class,()->new Point(Double.NaN,68,3));
    }
    @Test void bossHpDoesNotDependOnUnit(){
        for(var o:new MissionPlan(false,CAST).orders)if(o.required()){
            assertEquals(38475,o.hp());assertEquals("70004",o.unit(k->true));assertEquals("90003",o.unit(k->false));
        }
        var carrier=new MissionPlan(true,CAST).orders.get(21);
        assertEquals(133000,carrier.hp());assertEquals("70005",carrier.unit(k->true));assertEquals("90002",carrier.unit(k->false));
    }
    private static Casting cast(String json){return Casting.parse(new java.io.StringReader(json));}
    @Test void builtInUnitsPlayEveryRoleWithoutCasting(){
        for(boolean sky:new boolean[]{true,false})for(var o:new MissionPlan(sky,Casting.NONE).orders){
            assertEquals(o.role().builtin,o.requested());assertEquals(o.role().builtin,o.unit(k->true));
        }
    }
    @Test void castWeaponAndRepairApplyOnlyToTheNamedUnit(){
        assertEquals(2,CAST.playing(MissionPlan.Role.SIEGE,"70004").weapon());
        assertNull(CAST.playing(MissionPlan.Role.SIEGE,"90003"));assertNull(CAST.playing(MissionPlan.Role.GUARD,"70004"));
        assertTrue(CAST.playing(MissionPlan.Role.REPAIR,"70006").repairs());
        assertEquals(-1,CAST.of(MissionPlan.Role.SCOUT).weapon());
    }
    @Test void laterCastingReplacesOnlyItsRoles(){
        var merged=CAST.with(cast("{\"version\":1,\"roles\":{\"scout\":{\"unit\":\"70009\"}}}"));
        assertEquals("70009",merged.of(MissionPlan.Role.SCOUT).unit());assertEquals("70003",merged.of(MissionPlan.Role.SENTINEL).unit());
    }
    @Test void invalidCastingIsRejected(){
        for(var body:List.of("{\"version\":2,\"roles\":{}}","{\"version\":1,\"roles\":{\"pilot\":{\"unit\":\"1\"}}}",
                "{\"version\":1,\"roles\":{\"siege\":{\"unit\":\"a:b\"}}}","{\"version\":1,\"roles\":{\"siege\":{\"unit\":\"1\",\"weapon\":3}}}",
                "{\"version\":1,\"roles\":{\"siege\":{\"unit\":\"1\",\"hp\":3}}}"))
            assertThrows(IllegalArgumentException.class,()->cast(body),body);
    }
}
