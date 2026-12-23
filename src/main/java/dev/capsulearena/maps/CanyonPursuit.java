package dev.capsulearena.maps;

/** Project onto the appropriate stretch of valley. Follow the next bend until
 * the pilot is visible. A direct chase from the other side cuts into the ridge. */
final class CanyonPursuit {
    private static final int[][] FIRST={{-73,120},{-75,92},{-70,70},{-52,53},{-20,43}};
    private static final int[][] SECOND={{-9,41},{25,36},{58,21},{76,-6},{72,-28},{49,-45},{19,-50},{-13,-57}};
    record Point(double x,double z){}
    private static double project(int[][] line,double x,double z){
        double best=Double.POSITIVE_INFINITY,index=0;
        for(int i=1;i<line.length;i++){
            double a=line[i-1][0],b=line[i-1][1],dx=line[i][0]-a,dz=line[i][1]-b;
            double t=Math.clamp(((x-a)*dx+(z-b)*dz)/(dx*dx+dz*dz),0,1);
            double distance=Math.hypot(x-a-t*dx,z-b-t*dz);
            if(distance<best){best=distance;index=i-1+t;}
        }
        return index;
    }
    static Point towards(int section,double x,double z,double tx,double tz){
        var line=section==0?FIRST:SECOND;
        double start=project(line,x,z),end=project(line,tx,tz);
        if(Math.abs(end-start)<.45)return new Point(tx,tz);
        double next=start+Math.copySign(.38,end-start);
        int i=(int)next;double u=next-i;
        return new Point(line[i][0]*(1-u)+line[i+1][0]*u,line[i][1]*(1-u)+line[i+1][1]*u);
    }
}
