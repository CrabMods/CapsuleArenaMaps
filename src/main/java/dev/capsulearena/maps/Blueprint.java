package dev.capsulearena.maps;

import java.util.*;
import static java.lang.Math.*;

/** Hand-authored modules. Coordinates are block offsets relative to the deck surface.
 * A sparse, deterministic design is also useful for authoring previews and layout tests. */
public final class Blueprint {
    public record Cell(int x,int y,int z) {}
    public final Map<Cell,String> cells=new LinkedHashMap<>();
    // Only a small subset of blocks has a bearing. Values are quarter turns from north.
    final Map<Cell,Integer> bearings=new HashMap<>();
    final Map<Cell,Integer> light=new HashMap<>();
    static final String BASE="deepslate_tiles", EDGE="polished_blackstone", LIGHT="sea_lantern",
        WHITE="smooth_quartz", AMBER="orange_concrete", AQUA="cyan_concrete", METAL="polished_andesite",
        OX="waxed_oxidized_cut_copper", TRIM="waxed_exposed_cut_copper", SKY="light_blue_stained_glass";
    public Blueprint(Site site) {
        switch(site){
            case RING -> ring();case PORT -> port();case PASS -> pass();
            case TOKYO,BURN -> new Cityscape(this,site==Site.BURN).build();
            case CANYON -> new Mesas(this).build();
            case SKY -> Ravine.build(this);
        }
    }
    void put(int x,int y,int z,String id){var c=new Cell(x,y,z);cells.put(c,id);bearings.remove(c);}
    void face(int x,int y,int z,String id,int bearing){
        put(x,y,z,"capsulearena_maps:"+id);bearings.put(new Cell(x,y,z),bearing);
    }
    void box(int x,int y,int z,int X,int Y,int Z,String id){
        for(int a=min(x,X);a<=max(x,X);a++)for(int b=min(y,Y);b<=max(y,Y);b++)
            for(int c=min(z,Z);c<=max(z,Z);c++)put(a,b,c,id);
    }
    private void band(int x,int z,int r,String id){
        for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)
            if(round(hypot(i,j))==r)put(x+i,-1,z+j,id);
    }
    private void tower(int x,int z,int h,String accent){
        box(x-3,0,z-3,x+3,2,z+3,EDGE);
        box(x-2,3,z-2,x+2,h,z+2,WHITE);
        for(int u:new int[]{-1,1}){
            box(x-1,3,z+2*u,x+1,h-1,z+2*u,accent);
            box(x+2*u,3,z-1,x+2*u,h-1,z+1,accent);
            box(x+2*u,1,z-3,x+2*u,h,z-3,BASE);
            box(x+2*u,1,z+3,x+2*u,h,z+3,BASE);
        }
        box(x-3,h-3,z-3,x+3,h-3,z+3,EDGE);
        box(x-2,h-2,z-2,x+2,h-2,z+2,LIGHT);
        box(x-3,h,z-3,x+3,h+1,z+3,OX);
        box(x-2,h+2,z-2,x+2,h+2,z+2,TRIM);
        box(x,h+3,z,x,h+6,z,"iron_bars");
        put(x,h+7,z,LIGHT);
    }
    private void ring(){
        for(int x=-57;x<=57;x++)for(int z=-57;z<=57;z++){
            int d=(int)round(hypot(x,z));
            if(d>56)continue;
            double a=atan2(z,x);
            String accent=z<0?AQUA:AMBER;
            boolean stripe=abs(sin(a*8))<.15;
            String sand=((x/4+z/4)&1)==0?"smooth_sandstone":"sandstone";
            put(x,-2,z,BASE);
            put(x,-1,z,d<36?sand:d==36?TRIM:METAL);
            if(d>=40){
                int h=(d-40)/2;
                boolean arch=abs(sin(a*8))<.54;
                if(h>0)box(x,0,z,x,h-1,z,"stone_bricks");
                put(x,h,z,stripe?WHITE:(h%3==0?accent:BASE));
                if(d==55||d==56){
                    box(x,9,z,x,arch?10:17,z,WHITE);
                    if(arch)put(x,11,z,LIGHT);
                    box(x,arch?16:17,z,x,18,z,"cut_sandstone");
                    put(x,19,z,stripe?LIGHT:OX);
                }
            }
        }
        band(0,0,10,EDGE);band(0,0,11,TRIM);band(0,0,28,WHITE);
        for(int i=0;i<8;i++){
            double a=(i+.5)*PI/4;
            tower((int)round(cos(a)*49),(int)round(sin(a)*49),22,i<4?AMBER:AQUA);
        }
        for(int s:new int[]{-1,1}){
            String c=s>0?AMBER:AQUA;
            for(int z:new int[]{-16,16}){
                box(12*s,0,z-3,18*s,3,z+3,BASE);
                box(11*s,4,z-4,19*s,4,z+4,WHITE);
                box(12*s,1,z-3,18*s,2,z+3,c);
                for(int k=0;k<5;k++)box((24-k)*s,0,z-3,(24-k)*s,k,z+3,METAL);
            }
            for(int k=-21;k<=21;k+=7)put(k,-1,s*34,TRIM);
        }
    }
    private void crate(int x,int z,int y,String color){
        box(x-3,y,z-2,x+3,y+3,z+2,color);
        for(int k:new int[]{-2,2})for(int i=-3;i<=3;i++)
            if(i%2!=0)box(x+i,y,z+k,x+i,y+3,z+k,i%3==0?EDGE:TRIM);
        for(int i:new int[]{-3,3})box(x+i,y,z,x+i,y+3,z,METAL);
        box(x-3,y+4,z-2,x+3,y+4,z+2,EDGE);
    }
    private void crane(int x,int z,int dir){
        box(x-3,0,z-3,x+3,2,z+3,BASE);
        for(int i:new int[]{-2,2})for(int j:new int[]{-2,2})
            box(x+i,2,z+j,x+i,23,z+j,"yellow_concrete");
        for(int h=3;h<=23;h+=5){
            box(x-2,h,z-2,x+2,h,z+2,EDGE);
            for(int k=0;k<=4;k++)for(int j:new int[]{-2,2})put(x-2+k,h+k,z+j,AMBER);
        }
        box(x-7*dir,23,z-1,x+18*dir,24,z+1,"yellow_concrete");
        box(x-7*dir,20,z-2,x-4*dir,24,z+2,BASE);
        box(x+2*dir,20,z-2,x+6*dir,22,z+2,SKY);
        box(x+2*dir,19,z-2,x+6*dir,19,z+2,WHITE);
        for(int k=0;k<=17;k++)put(x+k*dir,30-k/3,z,EDGE);
        box(x,24,z,x,30,z,AMBER);
        box(x+16*dir,14,z,x+16*dir,23,z,"chain");
        box(x+15*dir,13,z-1,x+17*dir,13,z+1,TRIM);
        put(x+16*dir,12,z,LIGHT);
    }
    private void port(){
        for(int x=-55;x<=55;x++)for(int z=-55;z<=55;z++){
            int a=abs(x),b=abs(z);
            put(x,-5,z,OX);
            if(a>46 || b>46 || (a>32 && b<12)){
                put(x,-4,z,"blue_stained_glass");
                put(x,-3,z,"light_blue_stained_glass");
            }else{
                put(x,-2,z,BASE);
                put(x,-1,z,a%12==0||b%12==0?BASE:(a==5||a==6)&&b%8<5?WHITE:
                    a==46||b==46||a==32&&b<12?AMBER:METAL);
            }
        }
        for(int s:new int[]{-1,1}){
            for(int i=-25;i<=25;i+=5)put(i,-1,s*42,"capsulearena_maps:drain");
            crane(-38*s,29*s,s);
            for(int j:new int[]{-1,1}){
                crate(15*s,j*29,0,j<0?AQUA:AMBER);
                crate(22*s,j*29,0,OX);
                crate(22*s,j*29,5,TRIM);
                crate(11*s,j*16,0,"red_concrete");
                box(26*s,0,j*6,30*s,7,j*9,EDGE);
                box(26*s,2,j*6,30*s,3,j*9,AMBER);
                box(11*s,0,j*4,13*s,6,j*5,BASE);
                box(11*s,4,j*4,13*s,4,j*5,LIGHT);
                for(int i=0;i<8;i++)box(20*s,0,(19-i)*j,25*s,i,(19-i)*j,METAL);
                box(20*s,6,j*5,25*s,7,j*11,EDGE);
            }
            box(30*s,0,s*23,34*s,3,s*19,BASE);
            box(31*s,4,s*22,33*s,10,s*20,TRIM);
            box(31*s,8,s*22,33*s,8,s*20,WHITE);
            box(31*s,11,s*22,33*s,11,s*20,"magma_block");
        }
        box(-30,7,-5,30,7,5,OX);
        for(int z:new int[]{-5,5})box(-30,7,z,30,7,z,AMBER);
        for(int x=-28;x<=28;x+=7)put(x,7,0,LIGHT);
        box(-4,-1,6,4,-1,14,BASE);
        box(-3,0,7,3,0,13,"waxed_cut_copper_slab");
        box(-4,0,7,-4,8,13,EDGE);box(4,0,7,4,8,13,EDGE);
        for(int x:new int[]{-4,4}){
            box(x,0,6,x,11,6,AMBER);put(x,12,6,LIGHT);
            box(x,0,14,x,11,14,AMBER);put(x,12,14,LIGHT);
        }
        box(-3,7,6,3,7,6,OX);
        for(int x:new int[]{-30,30})for(int z:new int[]{-5,5}){
            box(x,8,z,x,9,z,"polished_blackstone_wall");put(x,10,z,"ochre_froglight");
        }
    }
    private void pass(){
        for(int x=-52;x<=52;x++)for(int z=-55;z<=55;z++){
            int a=abs(x),b=abs(z);
            int ridge= (int)round(3*sin(z*.21+x*.3)+2*cos(x*.4-z*.25));
            int h=max(0,max(a-36,b-43)+ridge);
            int margin=(int)round(6+2.5*cos(x*.27)+1.4*sin(x*.9));
            if(b<=margin && a>=6)h=max(h,17+ridge+(margin-b)/2);
            if(a>=12&&b>margin&&b<margin+6)h=max(h,(margin+6-b)*2+ridge);
            if(a<=8&&b>=6||a>=15&&a<=26&&z>=14&&z<=24)h=0;
            put(x,-2,z,"terracotta");
            put(x,-1,z,a<=6?(a==6?WHITE:METAL):"red_sandstone");
            if(h>0) {
                h=min(h,24);
                for(int j=0;j<h;j++){
                    int layer=(int)(j+2*cos(x*.15+z*.09)+26)%12;
                    put(x,j,z,layer==2?"yellow_terracotta":layer==3?"white_terracotta":
                        layer<2?"terracotta":layer<7?"red_sandstone":"orange_terracotta");
                }
            }
        }
        for(int side:new int[]{-1,1}){
            tower(9*side,0,20,OX);
            for(int end:new int[]{-1,1}){
                box(6*side,0,4*end,8*side,14,6*end,BASE);
                box(6*side,1,6*end,8*side,12,6*end,OX);
                box(7*side,3,6*end,7*side,10,6*end,LIGHT);
                box(6*side,14,4*end,8*side,15,6*end,TRIM);
            }
            tower(30*side,27,14,TRIM);
            put(21*side,-1,19,"capsulearena_maps:drain");
            for(int k=0;k<5;k++)put((8+3*k)*side,-1,19,"cut_sandstone");
            crate(12*side,30,0,OX);
            crate(17*side,-18,0,AMBER);
        }
        box(-7,10,-2,7,13,2,EDGE);
        box(-5,11,3,5,11,3,LIGHT);
        box(-5,0,0,5,9,0,"orange_stained_glass");
        for(int x:new int[]{-7,7})box(x,0,-31,x,2,-29,OX);
    }
}
