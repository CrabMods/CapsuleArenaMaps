import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Original procedural 32-pixel material tiles. This program has no asset inputs. */
public final class BlockArt {
    static final int N=32;
    static final Path BASE=Path.of("src/main/resources/assets/capsulearena_maps");
    static final String NS="capsulearena_maps:block/";
    static int channel(double n){return (int)max(0,min(255,round(n)));}
    static int rgb(int color,double m){
        return 0xff000000|(channel((color>>16&255)*m)<<16)|(channel((color>>8&255)*m)<<8)|channel((color&255)*m);
    }
    static double hash(int x,int y){
        long k=x*374761393L+y*668265263L+5384847L;
        k=(k^(k>>>13))*1274126177L;
        return ((k^(k>>>16))&65535)/65535.-.5;
    }
    static double frac(double n){return n-floor(n);}
    static double joint(double n){return abs(frac(n+.5)-.5);}
    static double grain(int x,int y){return hash(x,y)*.088+hash(x>>1,y>>1)*.063+hash(x>>2,y>>2)*.042;}
    // Periodic in 256 pixels. Warp both axes before cutting the rock into an
    // 8 by 8 atlas, leaving long vertical joints and broken sediment seams.
    static int stone(int x,int y,boolean light){
        double u=x/256.,v=y/256.,a=u*2*PI,b=v*2*PI;
        double grain=grain(x,y);
        double warp=.24*sin(2*a+b)+.12*cos(4*b-a)+.048*sin(7*a+3*b);
        double tier=5*v+.15*sin(2*b)+.032*sin(a*3+b)+.06*cos(2*a-b)+.008*grain;
        double split=7*u+.33*sin(a*2)+.28*cos(a*3)+.33*warp+.035*hash(x>>2,y>>2);
        double f=joint(split),g=joint(tier);
        double rough=.5+.33*cos(3*a-b)+.17*cos(7*a+3*b);
        double base=.99+grain*1.34+.09*sin(6*a+b*2)+.054*cos(7*b-3*a)+.048*cos(23*a+warp*3);
        base*=1-.45*exp(-24*f)-.085*exp(-6*f)-(.22+.24*rough)*exp(-24*g);
        base*=1-.17*exp(-20*joint(tier*3+.07*sin(a*4+b)));
        if(frac(split)<.038)base*=.76;
        if(frac(split)>.86&&frac(split)<.97)base*=1.10;
        if(frac(tier)<.055&&rough>.25)base*=.80;
        if(joint(13*u+.24*sin(2*a+b)+warp)<.04&&sin(a*2+b*3)>.22)base*=.62;
        if(g<.095&&f<.18)base*=.82;
        double warm=max(0,1-base);
        int color=light?0xf5dfa8:0xffe39d;
        return rgb(color,base)&0xffff0000|channel((color>>8&255)*base*(1-.38*warm))<<8|channel((color&255)*base*(1-.45*warm));
    }
    static int image(String id,int x,int y){
        double m=grain(x,y);
        return switch(id){
            case "strata" -> stone(x,y,false);
            case "chalk" -> {
                double line=y+.8*sin(x*.19)+1.3*cos(x*.073)+.6*hash(x/3,y/2);
                double drift=1+.05*sin(.19*x+line)+.12*cos(line*.48)+.035*cos(line*2.6);
                if(joint(line/17)<.062)drift*=.62;
                if(joint(line/7)<.09)drift*=.81;
                if(joint((x+1.3*sin(y*.1))/31)<.045)drift*=.81;
                yield rgb(0xba7751,drift+m*1.8);
            }
            case "dune" -> rgb(0xe5b367,1+m*1.36+.019*sin((x+2*y)*PI/16)+.013*cos(y*PI/4)+(hash(x*3,y)<-.47?-.13:0));
            case "grit" -> rgb(0xd39646,1+m*1.25+(hash(x,y*3)>.45?-.15:0));
            case "clay" -> rgb(0xb98455,1+m*1.48+.021*sin(x*PI/16)+.018*cos(y*PI/8));
            case "ivory" -> rgb(0xffe4ae,1+m*.54+.035*sin(x*PI/16)*cos(y*PI/8));
            case "rock" -> rgb(0xe2ae60,1+m+(12-y)*.006);
            case "street" -> rgb(0x666573,1+m*.92+(x%16==0&&y%4==0?-.04:0));
            case "asphalt" -> rgb(0x484656,1+m*.7);
            case "center_x","center_z" -> {
                int a=id.endsWith("x")?y:x;
                yield rgb(a==14||a==17?0xe2c455:0x666573,1+m*.66);
            }
            case "dash_x","dash_z" -> {
                int a=id.endsWith("x")?y:x;
                yield rgb(a==15||a==16?0xebebdd:0x666573,1+m*.65);
            }
            case "zebra_x","zebra_z" -> {
                int k=id.endsWith("x")?y:x;
                yield rgb(k%8<4?0xf5f6f4:0x666573,1+m*.65);
            }
            case "hatch" -> rgb((x+y)%21<5||x<=1||x>=30?0xd7ad38:0x68686b,1+m*.68);
            case "quay" -> rgb(0xa7a5a4,1+m-(x==0||y==0?.15:0));
            case "pier" -> rgb(0xc2bdbc,1+m*1.5-(y==0?.22:0)-((x==5||x==26)&&(y==6||y==25)?.25:0));
            case "smoke_glass","lit_office","day_glass","silver_glass" -> {
                boolean edge=x%16==0||y%16==0;
                boolean day=id.equals("day_glass")||id.equals("silver_glass");
                boolean lit=id.equals("lit_office")&&x>16&&y>16;
                int color=edge?(day?0x9aabae:0x424252):
                    lit?0xffdf99:day?(id.equals("day_glass")?0x557992:0x84959f):0x202438;
                if(!edge&&y%16<3)color=lit?0xeb9e5a:day?0x3a526a:0x121523;
                yield rgb(color,1+m*.4+(lit&&y%4==0?-.13:0)+.15*cos(y*PI/16)+.06*sin((x-y)*PI/16));
            }
            case "drain" -> {
                int r=max(abs(2*x-31),abs(2*y-31));
                yield rgb(r>27?0x93918d:r>23?0x4c4c4d:y%5<2&&x%12<10?0x232729:0x646665,1+m);
            }
            case "seam" -> {
                int color=x==1||y==1?0x555051:x==2||y==2?0xb5b0a6:0x868384;
                if(x%21==0&&y%20==0)color=0x51565a;
                yield rgb(color,1+m*.9);
            }
            case "fan" -> {
                double r=hypot(x-15.5,y-15.5);
                int color=r>14?0xc1beb5:r>12?0x555e62:r<3?0x9aa6a3:
                    y%4==0||x%4==0?0x6f7978:sin(atan2(y-15.5,x-15.5)*5+r*.23)>0?0x3c4547:0x20272d;
                yield rgb(color,1+m);
            }
            case "frontage" -> {
                boolean edge=x<2||x>29||y<3||y>=28||x==11||x==21;
                int color=edge?0x37454a:0x304853;
                if(!edge){
                    color=y<14?0x456570:0x30414b;
                    if(y>=22)color=0x22353c;
                    if(y<6)color=0x8d9485;
                    if(y==17&&x>20)color=0xb8b4a4;
                    if((x+y/3)%13<2)color+=0x0a1218;
                }
                yield rgb(color,1+m*.4);
            }
            case "shop" -> {
                boolean frame=x%15<=1||y<3||y>28;
                int color=frame?0x303a40:0x4c6973;
                if(!frame&&x<15&&y<13)color=y<6?0xbc8d55:0xe4cc95;
                if(!frame&&x>18&&y>10&&y<17)color=x<24?0xb64432:0xb5a372;
                if(y>23&&!frame)color=0x24343b;
                yield rgb(color,1+m*.7+(.08*cos((x+y)*PI/16)));
            }
            case "road_crack" -> {
                int q=(int)round(12+5*sin(y*.22)+2*hash(y,4));
                int val=abs(x-q)<1&&y<26?0x42434e:abs(x-q)==1&&y<26?0x83818a:0x666573;
                yield rgb(val,1+m);
            }
            case "silt" -> rgb(0xd8a258,1+m*1.65+.06*cos((x+3*y)*PI/16));
            case "scrub" -> rgb(0x997048,1+m*1.6);
            case "tuff" -> rgb(0xc3b9a8,1+m*.46-(y==0?.21:0));
            default -> throw new IllegalArgumentException(id);
        };
    }
    static void json(String file,String value)throws Exception{
        Path target=BASE.resolve(file+".json");Files.createDirectories(target.getParent());Files.writeString(target,value+System.lineSeparator());
    }
    static String block(String name){
        return "{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\""+NS+name+"\"}}";
    }
    static String tinted(String name){
        var faces=new StringJoiner(",");
        for(String f:"up down north south east west".split(" "))
            faces.add("\""+f+"\":{\"texture\":\"#all\",\"cullface\":\""+f+"\",\"tintindex\":0}");
        return "{\"parent\":\"minecraft:block/block\",\"textures\":{\"all\":\""+NS+name+"\",\"particle\":\"#all\"},\"elements\":[{\"from\":[0,0,0],\"to\":[16,16,16],\"faces\":{"+faces+"}}]}";
    }
    public static void main(String[] args)throws Exception{
        var out=BASE.resolve("textures/block");Files.createDirectories(out);
        for(String id:new String[]{"net","net_splice"}){
            BufferedImage net=new BufferedImage(N,N,BufferedImage.TYPE_INT_ARGB);
            for(int x=0;x<N;x++)for(int y=0;y<N;y++){
                boolean wire=floorMod(x-y,16)==0||floorMod(x+y,16)==0;
                boolean tie=x<2||y==0||(id.equals("net_splice")&&x<3);
                net.setRGB(x,y,(wire||tie)?rgb(tie?0x554b42:0x867761,1+grain(x,y)):0);
            }
            ImageIO.write(net,"png",out.resolve(id+".png").toFile());
        }
        var smoke=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<64;x++)for(int y=0;y<64;y++){
            double a=x-31.5,b=y-31.5,r=hypot(a,b)/31.5;
            double radius=1-.078*sin(atan2(a,b)*7)-.10*cos(atan2(b,a)*4);
            double opacity=max(0,1-r/radius);
            int v=channel(238+hash(x/4,y/4)*34);
            smoke.setRGB(x,y,channel(255*pow(opacity,1.28))<<24|v*65793);
        }
        ImageIO.write(smoke,"png",out.resolve("thermal.png").toFile());
        for(boolean night:new boolean[]{false,true}){
            var face=new BufferedImage(128,256,BufferedImage.TYPE_INT_RGB);
            for(int y=0;y<256;y++)for(int x=0;x<128;x++){
                boolean trim=x%12<2||y%9<2||y<4||y>252||x<4||x>123;
                int color=night?(trim?0x303243:0x151a2b):(trim?0xb4bdc6:0x72869d);
                if(!trim&&night&&hash(x/12,y/9)>.441)color=0xc29a63;
                face.setRGB(x,y,rgb(color,1+.16*hash(x/12,y/9)+grain(x,y)*.45));
            }
            ImageIO.write(face,"png",out.resolve(night?"far_night.png":"far_day.png").toFile());
        }
        for(String id:("strata chalk dune grit clay ivory rock street asphalt smoke_glass lit_office day_glass silver_glass tuff center_x center_z dash_x dash_z zebra_x zebra_z hatch quay pier drain seam fan shop frontage road_crack silt scrub").split(" ")){
            boolean wall=id.equals("strata")||id.equals("chalk");
            int count=wall?64:1;
            boolean tint=Set.of("strata","chalk","dune","grit","clay","ivory","rock").contains(id);
            var variants=new StringJoiner(",\n");
            for(int tile=0;tile<count;tile++){
                String name=wall?id+"_"+tile:id;
                BufferedImage im=new BufferedImage(N,N,BufferedImage.TYPE_INT_ARGB);
                for(int i=0;i<N;i++)for(int j=0;j<N;j++)im.setRGB(i,j,image(id,(tile%8)*N+i,(tile/8)*N+j));
                ImageIO.write(im,"png",out.resolve(name+".png").toFile());
                json("models/block/"+name,tint?tinted(name):block(name));
                variants.add("\""+(wall?"tile="+tile:"")+"\":{\"model\":\""+NS+name+"\"}");
            }
            json("blockstates/"+id,"{\"variants\":{"+variants+"}}");
            json("models/item/"+id,"{\"parent\":\""+NS+id+(wall?"_0":"")+"\"}");
        }
    }
}
