package dev.capsulearena.maps;

import static java.lang.Math.*;

/** A graded, winding slot canyon. All design values below are in blocks. The
 * flight envelope and width/length targets are independent of the rock skin. */
final class Ravine {
    static final int HALF_X=143, MIN_Z=-203, MAX_Z=202;
    static final int START_X=-73,START_Z=112,ENTRY_HEIGHT=14;
    static final int WALL=27, GATE_HEIGHT=36, TARGET_X=-26, TARGET_Z=-164;
    static final double CEILING=22.46875;
    record Station(int x,int z,int radius){}
    // Hand-drawn bends. A continuous union of variable-width capsules leaves the
    // entry pocket, the dogleg, a long switchback, and a wider terminal bowl.
    private static final Station[] SPINE={
        new Station(-72,168,11),new Station(-73,124,11),new Station(-75,92,11),
        new Station(-70,70,12),new Station(-52,53,12),new Station(-14,42,11),
        new Station(25,36,12),new Station(58,21,12),new Station(76,-6,11),
        new Station(72,-28,11),new Station(49,-45,11),new Station(19,-50,11),
        new Station(-18,-58,11),new Station(-48,-72,11),new Station(-64,-92,12),
        new Station(-49,-114,15),new Station(-27,-140,22)
    };
    static final int[] NET_X={-14,-18}, NET_Z={42,-58};
    static final int[][] TRIGGERS={{-19,43},{-13,-57},{TARGET_X,TARGET_Z}};
    static int gateX(int gate,int z){
        return NET_X[gate]+(int)round((z-NET_Z[gate])*(gate==0?.22:-.30));
    }
    static boolean alongGate(int gate,int z){
        return abs(z-NET_Z[gate])<=19 && field(gateX(gate,z),z)<0;
    }
    static double field(double x,double z){
        double best=1000;
        for(int i=1;i<SPINE.length;i++){
            var a=SPINE[i-1];var b=SPINE[i];
            double dx=b.x-a.x,dz=b.z-a.z;
            double u=max(0,min(1,((x-a.x)*dx+(z-a.z)*dz)/(dx*dx+dz*dz)));
            double rx=x-a.x-u*dx,rz=z-a.z-u*dz;
            best=min(best,sqrt(rx*rx+rz*rz)-a.radius-u*(b.radius-a.radius));
        }
        best=min(best,(hypot((x+28)/47,(z+151)/43)-1)*42);
        best=max(best,(1-hypot((x+28)/7,(z+129)/9))*8);
        return best+1.05*sin(.19*x+.071*z)+.85*cos(.083*x-.137*z)+.4*sin(.63*x+.21*z);
    }
    static void build(Blueprint b){
        for(int x=-HALF_X;x<=HALF_X;x++)for(int z=MIN_Z;z<=MAX_Z;z++){
            double d=field(x,z);
            int noise=floorMod((x*733+z*37)^(z*823+x*x),43);
            if(d<0){
                // Floor is level. Keep the travelled strip clear. Small boulders
                // only occur at the feet of the cliffs, never in gate openings.
                String floor=noise<2?"smooth_sandstone":noise<9?"yellow_terracotta":"sandstone";
                b.put(x,-1,z,floor);
                if(d>-2.4 && sin(x*.36+z*.31)+cos(z*.47-x*.25)>1.04
                   && abs(z-42)>18&&abs(z+58)>18){
                    int top=d>-1.2?1:0;
                    b.box(x,0,z,x,top,z,"cut_sandstone");
                }
                if(d>-1.1&&noise%4==0)b.put(x,0,z,"cut_sandstone");
            }else{
                // The wall skin has a closed roof, not a full solid fill.
                int lip=(int)round(.85*sin(x*.20+z*.065)+.67*cos(z*.31)+.54*sin(x*.52+z*.37));
                int top=WALL-1+lip;
                b.put(x,top,z,noise<6?"sandstone":"smooth_sandstone");
                if(d>3.5)continue;
                for(int y=-1;y<top;y++){
                    if(d>2.25&&y<top-2)continue;
                    b.put(x,y,z,"sandstone");
                }
            }
        }
        CanyonLight.apply(b,true);
        Weathering.ravine(b);
        for(int g=0;g<2;g++){
            int count=0;
            for(int z=NET_Z[g]-19;z<=NET_Z[g]+19;z++){
                if(!alongGate(g,z))continue;
                int x=gateX(g,z);
                for(int y=0;y<GATE_HEIGHT;y++)b.put(x,y,z,FieldPlan.mesh(z,y));
                count++;
            }
            if(count<16)throw new IllegalArgumentException("gate span");
            for(int step:new int[]{-1,1}){
                int z=NET_Z[g];
                while(alongGate(g,z+step))z+=step;
                int x=gateX(g,z);
                for(int y=0;y<GATE_HEIGHT;y++){
                    b.put(x,y,z,FieldPlan.mesh(z,y));
                    if(y<24&&field(x+step,z+step)>=0)b.put(x+step,y,z+step,y%6==0?"polished_blackstone":"gray_concrete");
                }
            }
        }
        for(int[] p:TRIGGERS)FieldPlan.objective(b,p[0],p[1]);
    }
}
