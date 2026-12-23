package dev.capsulearena.maps;

import java.util.*;
import static java.lang.Math.*;

/** Static, directional terrain shadows. Retain the walkable grid and reuse the real
 * cliff footprint. Nine sub-rays soften the edge near a bend. */
final class CanyonLight {
    private static final String NS="capsulearena_maps:";
    static void apply(Blueprint b,boolean gorge){
        int size=420;
        int[] top=new int[size*size];
        Arrays.fill(top,-99);
        for(var c:b.cells.keySet()){
            int k=(c.x()+210)*size+c.z()+210;
            top[k]=max(top[k],c.y());
        }
        for(var e:b.cells.entrySet()){
            var c=e.getKey();int x=c.x(),y=c.y(),z=c.z();
            String id=e.getValue();
            String material;
            if(gorge){
                if(y<0)material="dune";
                else if(Ravine.field(x,z)<0){
                    if(!id.equals("cut_sandstone"))continue;
                    material="rock";
                }else material=y==top[(x+210)*size+z+210]?"ivory":"strata";
            }else{
                if(y<0)material="clay";
                else if(id.equals("sandstone")||id.equals("smooth_sandstone")||id.equals("cut_sandstone"))
                    material=y==top[(x+210)*size+z+210]?"grit":"chalk";
                else if(id.endsWith("terracotta"))material="chalk";
                else continue;
            }
            int tone=7;
            if(y<26){
                int shadow=0;
                for(int d=-4;d<=4;d++){
                    for(int step=1;step<=23;step++){
                        int dx=(int)round(step*.9);
                        int dz=(int)round(step*(.51+d*.031));
                        int other=top[(x-dx+210)*size+z-dz+210];
                        if(other>y+step*(1.65+d*.038)+.2){shadow++;break;}
                    }
                }
                tone=7-(int)round(shadow*7./9.);
                if(!gorge)tone=max(tone,3);
                if(gorge&&y<0&&tone>0&&tone<7){
                    // Break up staircase edges at the fringe of a shadow.
                    tone=max(1,min(6,tone+floorMod(17*x+11*z,3)-1));
                }
                if(y>=0&&material.equals("strata")){
                    // A face can only shade another face across open air. Interior
                    // samples stay coarse so vertical formations read as a mass.
                    int seam=21+(int)round(.8*cos(x*.12+z*.08));
                    if(y==seam)tone=0;
                    else if(y==seam+1)tone=max(0,tone-3);
                    else if(y<3)tone=max(0,tone-2);
                }
                if(y<0&&gorge&&tone>0&&Ravine.field(x,z)>-1.7)tone=max(0,tone-2);
            }
            e.setValue(NS+material);
            if(tone>0&&(material.equals("strata")||material.equals("chalk"))&&sin(x*.77+z*.49)+cos(y*.35+x*.28-z*.1)>.92)tone--;
            if(tone<7)b.light.put(c,tone);
        }
    }
}
