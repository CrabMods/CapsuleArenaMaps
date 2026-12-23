package dev.capsulearena.maps;

import static java.lang.Math.*;
import static dev.capsulearena.maps.Blueprint.*;

final class Mesas {
    private final Blueprint b;
    private static final int[][] PILLARS={
        {-27,34,9,18,15},{24,31,10,18,15},{-15,5,6,14,11},{17,-10,7,18,18},
        {-28,-35,8,14,13},{31,-40,9,18,11},{-8,-38,7,10,9},{8,44,5,12,6},{37,3,7,10,20}};
    Mesas(Blueprint b){this.b=b;}
    private int height(int x,int z){
        double variation=sin(.21*z+.14*x)*1.5+cos(x*.43-z*.09)+cos(z*.51)*.7;
        int h=max(0,(int)(max(abs(x)-38,abs(z)-67)*1.75+variation*1.7));
        for(int[] peak:PILLARS){
            double d=hypot((x-peak[0])/(double)peak[2],(z-peak[1])/(double)peak[4])+.035*variation;
            if(d<1.32)h=max(h,d<.75?peak[3]:d<1.02?peak[3]-2:d<1.18?peak[3]/2:2);
        }
        if(abs(x)<6&&abs(z)<26||abs(x)<=27&&abs(z)>=54&&abs(z)<=65)h=0;
        // Keep a shoulder in front of the arrival recess, with an exit on both sides.
        for(int s:new int[]{-1,1}){
            double q=hypot((x+16*s)/6.7,(z-50*s)/3.1)+variation*.045;
            if(q<1.3)h=max(h,q<.62?6:q<.95?4:2);
        }
        if(abs(x)>=36+round(2*cos(z*.12))&&abs(z)<53)h=max(h,min(14,(53-abs(z))/2));
        return min(29,h);
    }
    void build(){
        for(int x=-51;x<=50;x++)for(int z=-82;z<=81;z++){
            int h=height(x,z);
            int k=floorMod(3*x+11*z+x*z,29);
            b.put(x,-2,z,"terracotta");
            b.put(x,-1,z,k<9?"orange_terracotta":"red_sandstone");
            if(h==0)continue;
            int minSide=min(min(height(x-1,z),height(x+1,z)),min(height(x,z-1),height(x,z+1)));
            int start=abs(x)>=50||abs(z)>=81?0:max(0,min(h-3,minSide-2));
            for(int y=start;y<h;y++){
                int layer=floorMod(y+(int)round(1.3*sin(x*.13+z*.08)),10);
                String type=layer<2?"yellow_terracotta":layer==3?"white_terracotta":
                        layer<6?"terracotta":"orange_terracotta";
                if(y>=h-2)type=(k<6||y==h-2)?"sandstone":"smooth_sandstone";
                if(y>=h-5&&y<h-2)type="cut_sandstone";
                b.put(x,y,z,type);
            }
        }
        for(int s:new int[]{-1,1}){
            for(int x=18;x<=33;x++){
                b.box(x*s,12,-13*s,x*s,13,-9*s,"cut_sandstone");
                if(x%4!=0)b.put(x*s,14,-11*s,"capsulearena_maps:verge");
            }
            b.box(31*s,0,-13*s,34*s,12,-9*s,"sandstone");
            b.box(18*s,0,-13*s,20*s,12,-9*s,"sandstone");
        }
        CanyonLight.apply(b,false);
        Weathering.mesa(b);
    }
}
