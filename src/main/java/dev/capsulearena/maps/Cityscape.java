package dev.capsulearena.maps;

import static dev.capsulearena.maps.Blueprint.*;
import static java.lang.Math.*;

/** Two different pieces of city, laid out on a block grid. No external scene inputs. */
final class Cityscape {
    static final String PANEL="capsulearena_maps:facade";
    private static final String NS="capsulearena_maps:";
    private static final String[] TRIMS={WHITE,"light_gray_concrete","smooth_stone","white_concrete",NS+"tuff",NS+"pier"};
    private static final String[] SIGNS={"night_sign","exit_sign","metro_sign"};
    private final Blueprint b;
    private final boolean fire;
    Cityscape(Blueprint b,boolean fire){this.b=b;this.fire=fire;}
    void build(){
        int hx=fire?73:59,lo=fire?-49:-59,hi=fire?48:59;
        for(int x=-hx;x<=hx;x++)for(int z=lo;z<=hi;z++){
            int a=abs(x),d=abs(z);
            boolean street=fire?d<=5||a<=5||abs(a-40)<=3||abs(d-29)<=3:
                a<=8||d<=4||abs(a-40)<=3||abs(d-38)<=3||abs(a-23)<=2||abs(d-22)<=2;
            String m=street?NS+(fire?"asphalt":"street"):(fire?"gray_concrete":NS+"quay");
            if(a<=5&&d>4){
                if(a==0)m=NS+"center_z";
                if((a==2||a==4)&&floorMod(z,3)<2)m=NS+"dash_z";
                if(d==6||d==7)m=NS+"zebra_z";
            }
            if(d<=4&&a>5){
                if(d==0)m=NS+"center_x";
                if((d==2||d==4)&&floorMod(x,3)<2)m=NS+"dash_x";
                if(a==9||a==10)m=NS+"zebra_x";
            }
            if(!fire&&a>=4&&a<=6&&d>=7&&d<=17)m=NS+"hatch";
            b.put(x,-1,z,m);b.put(x,-2,z,BASE);
            if(a==hx||z==lo||z==hi)b.put(x,0,z,(x+z)%9==0?LIGHT:METAL);
        }
        if(fire)waterfront();else downtown();
        Weathering.city(b,fire);
    }
    private void downtown(){
        // Small rooftop-to-rooftop jumps and low destructible storefronts between offices.
        int[] lanes={-54,-46,-32,-16,16,32,46,54};
        int[] rows={-53,-45,-30,-14,14,30,45,53};
        for(int i=0;i<lanes.length;i++)for(int j=0;j<rows.length;j++){
            int n=i*19+j*11+i*j*7,x=lanes[i],z=rows[j];
            int size=i==0||i==1||i>=6?2:n%2+2;
            int h=switch(n%8){case 0,1->7;case 2->9;case 3->14;case 4->16;case 5->18;case 6->6;default->12;};
            if(i==5&&j==2)h=22;
            if((i+j*3)%7==0)cluster(x,z,n);
            else tower(x,z,size,2,h,n);
        }
        for(int s:new int[]{-1,1})for(int z:new int[]{-50,-33,-24,-9,9,24,33,50}){
            tree(s*10,z);
            b.box(26*s,0,z,28*s,2,z+1,PANEL);
            b.box(34*s,0,z,35*s,1,z+1,PANEL);
        }
        viaduct();
        for(int side:new int[]{-1,1}){
            for(int z:new int[]{-38,-4,4,38}){
                b.box(11*side,0,z,11*side,4,z,EDGE);
                b.box(11*side,4,z,9*side,4,z,EDGE);
                b.put(9*side,3,z,LIGHT);
            }
            for(int z:new int[]{-20,20}){
                int x=side*7;
                b.box(x,14,z,x,18,z,BASE);
                b.box(x,18,z,0,18,z,METAL);
                b.box(x-side,16,z,2*side,17,z,"green_concrete");
                b.face(x-2*side,17,z+side,"exit_sign",side==1?2:0);
            }
        }
    }
    private void viaduct(){
        // 15-block cross section, underside at 10, deck at 14; ramps grade into the end roads.
        for(int z=-59;z<=59;z++){
            int top=14-max(0,abs(z)-18)/3;
            int y=top-1;
            for(int x=-7;x<=7;x++){
                int a=abs(x);
                b.put(x,y,z,NS+(a==0?"center_z":a==6||(a==2||a==4)&&floorMod(z,3)<2?"dash_z":"street"));
                if(y>=2&&a==6)b.face(x,y-1,z,"viaduct_girder",1);
                if(y>=2&&a<6)b.put(x,y-1,z,"smooth_stone");
                if(a==7&&abs(z)<55)b.face(x,top,z,"viaduct_rail",1);
            }
            if(abs(z)==12||abs(z)==28||abs(z)==43){
                for(int s:new int[]{-1,1}){
                    b.box(4*s,0,z-1,6*s,y-2,z+1,NS+"pier");
                    b.box(4*s,0,z-1,6*s,0,z+1,METAL);
                }
                b.box(-7,y-3,z-1,7,y-2,z+1,"smooth_stone");
                b.put(0,y-3,z,LIGHT);
            }
        }
    }
    private void cluster(int x,int z,int n){
        b.box(x-2,0,z-2,x+1,1,z-1,PANEL);
        b.box(x-2,0,z+1,x,2,z+2,PANEL);
        b.box(x+2,0,z,x+2,1,z+2,PANEL);
        b.face(x,1,z-3,SIGNS[n%3],0);
    }
    private void tower(int x,int z,int w,int d,int h,int n){
        String trim=fire?"gray_concrete":TRIMS[n%TRIMS.length];
        String glass=NS+(fire?"smoke_glass":n%3==0?"day_glass":"silver_glass");
        String accent=fire?"polished_blackstone":n%5==0?"cyan_terracotta":METAL;
        int dir=x>0?-1:1;
        for(int u=-w;u<=w;u++)for(int v=-d;v<=d;v++){
            if(abs(u)!=w&&abs(v)!=d){b.put(x+u,h-1,z+v,"smooth_stone");continue;}
            boolean corner=abs(u)==w&&abs(v)==d;
            int k=abs(u)==w?v:u;
            for(int y=0;y<h;y++){
                String mat=corner||y==h-1||!fire&&y%4==3?trim:glass;
                if(y<=2&&!corner)mat=PANEL;
                if(y==3)mat=accent;
                if(fire&&mat.equals(glass)&&floorMod(3*u+7*v+11*y+n,13)==2)mat=NS+"lit_office";
                b.put(x+u,y,z+v,mat);
            }
        }
        b.box(x-1,h,z-1,x,h,z,NS+"seam");
        Weathering.rooftop(b,x,z,w,d,h,n);
        if(h>=14){
            b.box(x-1,h+1,z-1,x-1,h+2,z-1,NS+"lamppost");
            b.face(x-1,h+3,z-1,"mast",n%4);
        }
        int front=x+dir*(w+1);
        for(int k=-1;k<=1;k++){
            b.face(front,3,z+k,"awning",dir>0?1:3);
            if(k==0)b.face(front+dir,3,z+k,SIGNS[n%3],dir>0?1:3);
        }
        int signY=h>10?8:4;
        b.box(front,signY,z-1,front,signY+1,z+1,accent);
        if(fire||n%4==0)b.face(front+dir,signY,z,"night_sign",dir>0?1:3);
    }
    private void tree(int x,int z){
        b.box(x,0,z,x,1,z,NS+"tree_trunk");
        b.box(x,2,z,x,3,z,NS+"canopy");
        b.put(x,-1,z,NS+"drain");
    }
    private void waterfront(){
        int[] lanes={-65,-51,-30,-17,16,29,51,66};
        int[] rows={-40,-19,-11,12,21,39};
        for(int i=0;i<lanes.length;i++)for(int j=0;j<rows.length;j++){
            int x=lanes[i],z=rows[j],n=i*13+j*5;
            if(i==2&&j==1||i==6&&j==3||i==1&&j==1)continue;
            if((n+3)%6==0)cluster(x,z,n);
            else tower(x,z,n%2+2,2,n%3==0?13:n%3==1?8:6,n);
        }
        for(int side:new int[]{-1,1}){
            b.box(-68,-1,side*27,68,-1,side*31,OX);
            b.box(-68,0,side*28,68,0,side*30,"blue_stained_glass");
            for(int x:new int[]{-40,0,40})b.box(x-4,1,side*27,x+4,1,side*31,METAL);
            for(int x:new int[]{-56,-35,-24,24,35,56})tree(x,side*7);
        }
        for(int[] spot:FieldPlan.FIRES){
            int x=spot[0],z=spot[1];
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                int m=floorMod(31*x+17*z+5*dx+7*dz,11);
                if(abs(dx)+abs(dz)>=3&&m<6)continue;
                int xx=x+dx,zz=z+dz;
                b.put(xx,-1,zz,m<5?"cracked_deepslate_tiles":"polished_blackstone");
                if(abs(dx)<=1&&abs(dz)<=1)b.face(xx,0,zz,"wreckage",m%4);
            }
            b.put(x,-1,z,"shroomlight");
        }
        for(int[] p:FieldPlan.STATIONS)FieldPlan.objective(b,p[0],p[1]);
    }
}
