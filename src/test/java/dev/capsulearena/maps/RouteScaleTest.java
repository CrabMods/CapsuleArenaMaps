package dev.capsulearena.maps;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RouteScaleTest {
    static final int W=287,H=406;
    static int index(int x,int z){return x+143+(z+203)*W;}
    static boolean[] traverse(Blueprint b,int y,int opened){
        boolean[] floor=new boolean[W*H];
        for(int x=-143;x<=143;x++)for(int z=-203;z<=202;z++){
            String m=b.cells.get(new Blueprint.Cell(x,y,z));
            if((m!=null&&m.startsWith("capsulearena_maps:net"))&&(z>0?opened>=1:opened>=2))m=null;
            floor[index(x,z)]=m==null&&b.cells.containsKey(new Blueprint.Cell(x,-1,z));
        }
        var safe=floor.clone();
        for(int i=W+1;i<floor.length-W-1;i++)if(floor[i])
            for(int a=-1;a<=1;a++)for(int c=-1;c<=1;c++)safe[i]&=floor[i+a+c*W];
        return safe;
    }
    record Step(int cell,double d){}
    static double length(boolean[] safe,int a,int end){
        double[] d=new double[safe.length];Arrays.fill(d,Double.POSITIVE_INFINITY);
        var q=new PriorityQueue<Step>(Comparator.comparingDouble(Step::d));
        d[a]=0;q.add(new Step(a,0));
        while(!q.isEmpty()){
            var pt=q.remove();int cell=pt.cell;
            if(cell==end)return pt.d;
            if(d[cell]<pt.d)continue;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                int next=cell+x+W*z;
                if(!safe[next])continue;
                double cost=pt.d+Math.hypot(x,z);
                if(cost<d[next]){d[next]=cost;q.add(new Step(next,cost));}
            }
        }
        return Double.POSITIVE_INFINITY;
    }
    @Test void measurePlayableValleyRatherThanMapBounds(){
        var b=new Blueprint(Site.SKY);
        int start=index(Ravine.START_X,Ravine.START_Z),g1=index(Ravine.NET_X[0],Ravine.NET_Z[0]),
            g2=index(Ravine.NET_X[1],Ravine.NET_Z[1]),end=index(Ravine.TARGET_X,Ravine.TARGET_Z);
        for(int y:new int[]{3,9,22}){
            var open=traverse(b,y,2);
            double a=length(open,start,g1),mid=length(open,g1,g2),last=length(open,g2,end);
            System.out.printf(Locale.ROOT,"height %d, paths %.1f + %.1f + %.1f = %.1f blocks%n",y,a,mid,last,a+mid+last);
            assertEquals(103.3,a,3);assertEquals(214.8,mid,4);assertEquals(132.4,last,5);
            assertEquals(450.5,a+mid+last,7);
            assertTrue(Double.isInfinite(length(traverse(b,y,0),start,g2)),"bypassed first barrier");
            assertTrue(Double.isInfinite(length(traverse(b,y,1),start,end)),"bypassed second barrier");
            assertTrue(Double.isFinite(length(open,start,end)),"route unreachable");
        }
    }
}
