package dev.capsulearena.maps;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.capsulearena.maps.MissionPlan.Role;

class MissionPlanTest {
    @Test void cityNeedsEachSiegeUnitExactlyOnce(){
        var plan=new MissionPlan(false,Casting.NONE);
        assertEquals(117,plan.orders.size());assertEquals(6,plan.cap);
        int n=0;
        for(int i=0;i<plan.orders.size();i++){
            var o=plan.orders.get(i);
            if(!o.role().boss())continue;
            assertEquals(new int[]{20,80,120}[n]*20,o.at());
            plan.elapsed=o.at()-1;
            assertFalse(plan.destroyed(i));
            plan.elapsed++;assertTrue(plan.destroyed(i));assertFalse(plan.destroyed(i));
            assertEquals(++n,plan.goals());assertEquals(n==3,plan.victory());
        }
        assertEquals(3,n);
    }
    @Test void canyonHasTwoPatrolsButOnlyOneRequiredBoss(){
        var plan=new MissionPlan(true,Casting.NONE);
        assertEquals(23,plan.orders.size());assertEquals(10,plan.cap);
        plan.elapsed=2060;assertFalse(plan.eligible(21));
        for(int i=0;i<19;i++){
            assertEquals(i<10?0:1,plan.gate());assertTrue(plan.destroyed(i));assertFalse(plan.destroyed(i));
        }
        assertEquals(2,plan.gate());
        assertEquals(Role.CARRIER,plan.orders.get(21).role());
        assertEquals(2040,plan.orders.get(21).at());
        assertFalse(plan.victory());assertTrue(plan.destroyed(21));assertTrue(plan.victory());assertEquals(20,plan.kills);
    }
    @Test void lateWaveTravelsAroundTheRidgeInBothDirections(){
        for(int direction:new int[]{-1,1}){
            double x=direction==1?17:-13,z=direction==1?36:-57;
            double tx=direction==1?-13:17,tz=direction==1?-57:36;
            double east=x;
            for(int i=0;i<1400&&Math.hypot(tx-x,tz-z)>2;i++){
                var p=CanyonPursuit.towards(1,x,z,tx,tz);
                double d=Math.hypot(p.x()-x,p.z()-z);
                x+=.215*(p.x()-x)/d;z+=.215*(p.z()-z)/d;
                east=Math.max(east,x);
                assertTrue(Ravine.field(x,z)<-2,"clearance "+x+","+z);
            }
            assertTrue(east>71&&Math.hypot(tx-x,tz-z)<=2);
        }
    }
    @Test void timerAndReplay(){
        for(boolean sky:new boolean[]{true,false}){
            var p=new MissionPlan(sky,Casting.NONE);assertEquals(300,p.secondsLeft());p.elapsed=5999;
            assertEquals(1,p.secondsLeft());p.elapsed++;assertEquals(0,p.secondsLeft());
            assertFalse(p.victory());assertEquals(0,new MissionPlan(sky,Casting.NONE).goals());
        }
    }
}
