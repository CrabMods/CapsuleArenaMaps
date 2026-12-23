package dev.capsulearena.maps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
class BlueprintTest {
    @Test void everyApproachLooksIntoAnOpenLane(){
        for(Site site:List.of(Site.TOKYO,Site.CANYON)){
            var b=new Blueprint(site);
            var used=new HashSet<Blueprint.Cell>();
            for(int i=0;i<12;i++){
                var p=Approach.at(site,i);
                assertTrue(used.add(new Blueprint.Cell(p.x(),0,p.z())));
                for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                    assertNotNull(b.cells.get(new Blueprint.Cell(p.x()+dx,-1,p.z()+dz)));
                    for(int y=0;y<6;y++)assertNull(b.cells.get(new Blueprint.Cell(p.x()+dx,y,p.z()+dz)),site+" entry "+p);
                }
                double a=Math.toRadians(p.yaw());
                for(int k=0;k<=32;k++)for(int edge=-1;edge<=1;edge++){
                    int x=p.x()+(int)Math.round(-Math.sin(a)*k*.5+Math.cos(a)*edge);
                    int z=p.z()+(int)Math.round(Math.cos(a)*k*.5+Math.sin(a)*edge);
                    var eye=new Blueprint.Cell(x,1,z);
                    assertNull(b.cells.get(eye),site+" "+p+" looks into "+eye);
                }
            }
        }
    }
    @Test void noPermanentMarkerAboveAnEntryOrMissionZone(){
        for(var s:Site.values()){
            var b=new Blueprint(s);
            assertFalse(b.cells.containsValue("capsulearena_maps:signal"),s.toString());
            assertFalse(b.cells.containsValue("lime_concrete"),s.toString());
            for(var p:b.cells.entrySet())if(p.getValue().equals("waxed_cut_copper")){
                assertEquals(-2,p.getKey().y());
                assertNotNull(b.cells.get(new Blueprint.Cell(p.getKey().x(),-1,p.getKey().z())));
            }
        }
    }
    @Test void fineDetailAtStreetAndCliffScale(){
        var tokyo=new Blueprint(Site.TOKYO);
        for(String k:List.of("awning","compressor","pipe","meter","roof_lip","lantern","balcony","planter","drain","road_crack"))
            assertTrue(tokyo.cells.containsValue("capsulearena_maps:"+k),k);
        var sky=new Blueprint(Site.SKY);
        for(String k:List.of("scree","verge","weeds","net_splice","net"))
            assertTrue(sky.cells.containsValue("capsulearena_maps:"+k),k);
    }
    @Test void canyonShadowReachesTheFloorAndLeavesSunlitAreas(){
        var sky=new Blueprint(Site.SKY);
        var levels=new TreeSet<Integer>();
        for(int x=-83;x<=-63;x++){
            var p=new Blueprint.Cell(x,-1,110);
            assertEquals("capsulearena_maps:dune",sky.cells.get(p));
            levels.add(sky.light.getOrDefault(p,7));
        }
        assertEquals(0,levels.first());assertEquals(7,levels.last());
        assertTrue(levels.size()>=3);
        assertTrue(sky.cells.containsValue("capsulearena_maps:strata"));
        var night=new Blueprint(Site.BURN);
        assertTrue(night.cells.containsValue("capsulearena_maps:lit_office"));
        assertTrue(night.cells.containsValue("capsulearena_maps:smoke_glass"));
    }
    @Test void allSitesAreBoundedAndReproducible(){
        for(var s:Site.values()){
            var b=new Blueprint(s);
            assertEquals(b.cells,new Blueprint(s).cells);
            assertTrue(b.cells.size()>12000);
            int width=switch(s){case TOKYO->119;case BURN->147;case CANYON->102;case SKY->287;default->113;};
            int depth=switch(s){case TOKYO->119;case BURN->98;case CANYON->164;case SKY->406;default->113;};
            int ceiling=s==Site.SKY?35:32;
            for(var c:b.cells.keySet())assertTrue(c.x()>=-width/2&&c.x()<(width+1)/2&&c.z()>=-depth/2&&c.z()<(depth+1)/2
                &&c.y()>=-5&&c.y()<=ceiling,c::toString);
            if(s.rescaled()){
                assertEquals(width,b.cells.keySet().stream().map(Blueprint.Cell::x).distinct().count());
                assertEquals(depth,b.cells.keySet().stream().map(Blueprint.Cell::z).distinct().count());
            }
        }
    }
    @Test void differingCityStreetAndDeck(){
        var b=new Blueprint(Site.TOKYO);
        for(int z=-59;z<=59;z++)assertNotNull(b.cells.get(new Blueprint.Cell(0,13-Math.max(0,Math.abs(z)-18)/3,z)));
        for(int x=-55;x<=55;x++)for(int y=0;y<9;y++)
            assertNull(b.cells.get(new Blueprint.Cell(x,y,0)));
        assertTrue(b.cells.values().stream().filter(Cityscape.PANEL::equals).count()>500);
        for(String id:List.of("night_sign","metro_sign","exit_sign","viaduct_girder","viaduct_rail"))
            assertTrue(b.cells.containsValue("capsulearena_maps:"+id),id);
        for(var entry:b.bearings.entrySet())assertTrue(b.cells.get(entry.getKey()).startsWith("capsulearena_maps:"));
    }
    @Test void missionPadsClearAndWithRealGround(){
        for(var site:List.of(Site.SKY,Site.BURN)){
            var b=new Blueprint(site);
            for(int[] p:site==Site.SKY?FieldPlan.SWITCHES:FieldPlan.STATIONS){
                assertEquals("waxed_cut_copper",b.cells.get(new Blueprint.Cell(p[0],FieldPlan.STATE_Y,p[1])));
                var surface=b.cells.get(new Blueprint.Cell(p[0],-1,p[1]));
                assertNotNull(surface);
                assertFalse(Set.of("sea_lantern","emerald_block","cyan_concrete","lime_concrete","smooth_quartz").contains(surface));
                for(int y=0;y<6;y++)for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)
                    assertNull(b.cells.get(new Blueprint.Cell(p[0]+i,y,p[1]+j)),site+" "+Arrays.toString(p));
            }
        }
    }
    @Test void distinguishOpenCanyonAndGatedMission(){
        var open=new Blueprint(Site.CANYON);
        var nets=new Blueprint(Site.SKY);
        for(int g=0;g<2;g++){
            assertNull(open.cells.get(new Blueprint.Cell(0,1,Ravine.NET_Z[g])));
            for(int z=Ravine.NET_Z[g]-19;z<=Ravine.NET_Z[g]+19;z++)if(Ravine.alongGate(g,z))
                for(int y=0;y<Ravine.GATE_HEIGHT;y++)
                    assertEquals(FieldPlan.mesh(z,y),nets.cells.get(new Blueprint.Cell(Ravine.gateX(g,z),y,z)));
        }
    }
    @Test void roomLandingAndBotSpace(){
        for(var site:Site.values()){
            var b=new Blueprint(site);
            for(int side:new int[]{-1,1}){
                int x=site==Site.PORT?side*7:0,z=site==Site.PORT?0:site==Site.PASS?32+side*3:side*7;
                if(site==Site.TOKYO){x=side*40;z=side*38;}
                if(site==Site.BURN){x=62;z=side*6;}
                if(site==Site.CANYON){x=-side*16;z=side*58;}
                if(site==Site.SKY){x=Ravine.START_X;z=Ravine.START_Z+side*4;}
                for(int i=x-2;i<=x+2;i++)for(int k=z-2;k<=z+2;k++){
                    assertNotNull(b.cells.get(new Blueprint.Cell(i,-1,k)));
                    for(int j=0;j<6;j++)assertNull(b.cells.get(new Blueprint.Cell(i,j,k)));
                }
            }
        }
    }
    @Test void noBlockOccupiesLiftShaft(){
        var b=new Blueprint(Site.PORT);
        for(int x=-3;x<=3;x++)for(int z=7;z<=13;z++){
            assertEquals("waxed_cut_copper_slab",b.cells.get(new Blueprint.Cell(x,0,z)));
            for(int y=1;y<15;y++)assertNull(b.cells.get(new Blueprint.Cell(x,y,z)));
        }
    }
    @Test void liftDocksBothWaysAndRepeats(){
        for(int i=0;i<240;i++){
            assertTrue(Math.abs(Site.liftStep(i+1)-Site.liftStep(i))<=1);
            assertEquals(Site.liftStep(i),Site.liftStep(i+240));
        }
        assertEquals(15,Site.liftStep(120));assertEquals(0,Site.liftStep(220));
    }
    @Test void sequentialRelayAndInterruptedHold(){
        var r=new Relay();
        for(int i=0;i<39;i++)r.update(true,false,false);
        r.update(false,false,true);assertEquals(0,r.left);
        for(int i=0;i<40;i++)r.update(true,false,false);
        for(int i=0;i<40;i++)r.update(false,true,false);
        assertEquals(Relay.Phase.CROSS,r.phase);
        r.update(false,false,true);assertEquals(Relay.Phase.SUCCESS,r.phase);
        for(int i=0;i<120;i++)r.update(false,false,false);
        assertTrue(r.finished());
    }
    @Test void simultaneousAndTimeout(){
        var r=new Relay();for(int i=0;i<40;i++)r.update(true,true,false);
        assertEquals(900,r.remaining);
        for(int i=0;i<900;i++)r.update(false,false,false);
        assertEquals(Relay.Phase.EXPIRED,r.phase);
        r.update(false,false,true);assertEquals(Relay.Phase.EXPIRED,r.phase);
    }
}
