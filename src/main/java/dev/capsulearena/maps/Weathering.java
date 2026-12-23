package dev.capsulearena.maps;

import java.util.*;
import static java.lang.Math.*;
import static dev.capsulearena.maps.Blueprint.*;

/** Every detail is authored on the same grid as the scene. Never fill a route,
 * a trigger volume, a landing footprint or the opening of a breakable shop. */
final class Weathering {
    static final String NS="capsulearena_maps:";
    private static int seed(int x,int z){
        int n=x*377113+z*702367;
        n=(n^(n>>>13))*1274126177;
        return (n^(n>>>16))&0x7fffffff;
    }
    private static boolean vacant(Blueprint b,int x,int y,int z){
        return !b.cells.containsKey(new Cell(x,y,z));
    }
    private static void decor(Blueprint b,int x,int y,int z,String name,int rotation){
        if(vacant(b,x,y,z))b.face(x,y,z,name,rotation);
    }
    private static boolean clearOf(int[][] spots,int x,int z,int r){
        for(int[] p:spots)if(abs(p[0]-x)<=r&&abs(p[1]-z)<=r)return false;
        return true;
    }
    static void ravine(Blueprint b){
        for(int x=-94;x<=94;x++)for(int z=-197;z<=182;z++){
            double d=Ravine.field(x,z);
            if(d>=0||d< -7.2||!clearOf(FieldPlan.SWITCHES,x,z,4)
                    ||abs(x-Ravine.START_X)<=7&&abs(z-Ravine.START_Z)<14)continue;
            int n=seed(x,z);
            double gust=cos(x*.56+z*.37)+sin(z*.32-x*.23);
            if(d>-3.3&&gust>.12&&n%5<3||d>-5.8&&gust>.93&&n%6<2||n%149==0){
                String name=d>-2.1&&n%2==0?"verge":n%12==0?"weeds":"scree";
                decor(b,x,0,z,name,n%4);
            }
        }
        // Taller sandstone fragments on alternating shoulders. Keep the path at
        // mech eye level clear; eroded bases meet the gravel, without a flat plinth.
        for(int[] rock:new int[][]{{-82,98},{-67,88},{-80,74},{-64,55},{-36,60},{11,30},
                {41,39},{63,1},{84,-12},{47,-51},{8,-41},{-39,-59},{-76,-90},{-10,-117},
                {-49,-149},{-4,-155},{-25,-183},{-56,-158},{-69,-141},{2,-172}}){
            int x=rock[0],z=rock[1];
            for(int i=-2;i<=2;i++)for(int k=-2;k<=2;k++){
                int a=x+i,c=z+k;
                double dist=hypot(i,k*.83);
                if(dist>2.3||Ravine.field(a,c)>=0||!vacant(b,a,0,c))continue;
                if(dist>1.55){decor(b,a,0,c,"verge",seed(a,c)%4);continue;}
                int h=dist<.8?2:dist<1.1?1:0;
                int shade=b.light.getOrDefault(new Cell(a,-1,c),7);
                for(int y=0;y<=h;y++){
                    b.put(a,y,c,NS+"rock");b.light.put(new Cell(a,y,c),min(7,shade+y));
                }
                decor(b,a,h+1,c,"verge",seed(a,c)%4);
            }
        }
    }
    static void mesa(Blueprint b){
        for(int x=-48;x<=48;x++)for(int z=-78;z<=78;z++){
            if(!vacant(b,x,0,z)||abs(x)<=28&&abs(z)>=54&&abs(z)<=66)continue;
            int n=seed(x,z);
            int dist=5;
            for(int r=1;r<5;r++){
                if(!vacant(b,x-r,2,z)||!vacant(b,x+r,2,z)||!vacant(b,x,2,z-r)||!vacant(b,x,2,z+r)){
                    dist=r;break;
                }
            }
            if(dist<5&&n%11<6-dist||n%137==0)
                decor(b,x,0,z,n%5==0?"weeds":dist==1?"verge":"scree",n%4);
        }
    }
    static void rooftop(Blueprint b,int x,int z,int w,int d,int h,int n){
        for(int dx=-w;dx<=w;dx++){
            decor(b,x+dx,h,z-d,"roof_lip",0);decor(b,x+dx,h,z+d,"roof_lip",2);
        }
        for(int dz=-d+1;dz<d;dz++){
            decor(b,x+w,h,z+dz,"roof_lip",1);decor(b,x-w,h,z+dz,"roof_lip",3);
        }
        decor(b,x+1,h,z+1,"compressor",n%4);
        if((n&1)==0)decor(b,x+1,h,z,"compressor",n%4);
        if(n%3==0)decor(b,x-1,h+1,z,"compressor",2);
        int side=x>0?1:-1;
        for(int y=1;y<h;y++){
            decor(b,x+side*(w+1),y,z-d+1,"pipe",side>0?1:3);
            if(n%4==0&&y>4&&y%3==2&&y<h-1)
                for(int dx=-w+1;dx<w;dx++)decor(b,x+dx,y,z+d+1,"balcony",2);
        }
        decor(b,x+side*(w+1),1,z+1,"meter",side>0?1:3);
        if(n%3!=1){
            int entry=x-side*(w+1);
            decor(b,entry,0,z+1,"locker",side>0?3:1);
            decor(b,entry,1,z+1,"vending",side>0?3:1);
        }
    }
    static void city(Blueprint b,boolean night){
        int hz=night?48:58,hx=night?72:58;
        for(int x=-hx;x<=hx;x++)for(int z=-hz;z<=hz;z++){
            var pos=new Cell(x,-1,z);String mat=b.cells.get(pos);int n=seed(x,z);
            if((mat.equals(NS+"street")||mat.equals(NS+"asphalt"))&&n%39==0)
                b.put(x,-1,z,n%4==0?NS+"drain":night?"cracked_deepslate_tiles":NS+"road_crack");
            if((mat.equals(NS+"quay")||mat.equals("gray_concrete"))&&n%9==0)b.put(x,-1,z,NS+"seam");
        }
        for(int s:new int[]{-1,1}){
            for(int x=-hx+4;x<hx-2;x+=11){
                if(abs(x)<9)continue;
                if(night&&!clearOf(FieldPlan.STATIONS,x,7*s,4))continue;
                if(!night&&abs(x)==11)continue;
                int z=s*(night&&x>46?9:7);
                if(!vacant(b,x,0,z)||!vacant(b,x,3,z))continue;
                for(int k=0;k<3;k++)decor(b,x,k,z,"lamppost",0);
                decor(b,x,3,z,"lantern",s>0?0:2);
            }
            if(night){
                for(int x=-66;x<=66;x++)if(abs(x)>5&&abs(abs(x)-40)>5){
                    int z=26*s;
                    if(clearOf(FieldPlan.STATIONS,x,z,4))decor(b,x,0,z,"rail",0);
                }
                for(int x:new int[]{-57,-37,-27,20,27,46,57}){
                    int z=(x>46?9:8)*s;
                    decor(b,x,0,z,"planter",0);
                    decor(b,x+1,0,z,"planter",0);
                }
            }else{
                for(int z:new int[]{-28,-12,12,28}){
                    int x=4*s;
                    for(int y=1;y<=5;y++)decor(b,x-s,y,z,"pipe",s>0?3:1);
                    for(int k:new int[]{-4,4})decor(b,x-s,0,z+k,"bollard",0);
                    decor(b,x-s,1,z+1,"meter",s>0?3:1);
                }
                for(int z:new int[]{-46,-32,-14,14,32,46}){
                    decor(b,10*s,0,z,"planter",1);
                    decor(b,10*s,0,z+1,"planter",1);
                }
                for(int z:new int[]{-26,26})for(int x=13;x<=34;x++)
                    if(x%9!=6&&abs(x-23)>2)decor(b,x*s,0,z,"rail",0);
                for(int z:new int[]{-38,38})for(int x=-28;x<=28;x++){
                    if(abs(x)<12||abs(abs(x)-23)<3)continue;
                    b.put(x,-1,z,NS+"center_x");
                    if(x%3!=0)for(int lane:new int[]{-2,2})b.put(x,-1,z+lane,NS+"dash_x");
                }
                for(int z=-56;z<=56;z++){
                    if(abs(z)<6||abs(abs(z)-38)<4)continue;
                    if(z%3!=0)b.put(23*s,-1,z,NS+"dash_z");
                    if(z%5!=0)b.put(40*s,-1,z,NS+"center_z");
                }
                // A service bay provides cover without closing either street exit.
                for(int z:new int[]{-38,38}){
                    int x=34*s;
                    b.box(x-1,0,z-2,x+1,2,z+2,Cityscape.PANEL);
                    b.box(x-1,3,z-2,x+1,3,z+2,NS+"pier");
                    decor(b,x,4,z,"compressor",s==1?1:3);
                    for(int k:new int[]{-1,0,1})decor(b,x+s*2,3,z+k,"awning",s==1?1:3);
                    decor(b,x+s*2,2,z+1,"metro_sign",s==1?1:3);
                }
            }
        }
    }
}
