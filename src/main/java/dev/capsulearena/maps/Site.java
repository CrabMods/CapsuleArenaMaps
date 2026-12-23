package dev.capsulearena.maps;

public enum Site {
    RING("ring", 0, 0), PORT("port", 0, 0), PASS("pass", 0, 32),
    TOKYO("tokyo",0,0), BURN("burn",62,0), CANYON("canyon",0,0), SKY("sky",Ravine.START_X,Ravine.START_Z);
    public static final int FLOOR = 80;
    public final String id;
    public final int x,z;
    Site(String id,int x,int z) {this.id=id;this.x=x;this.z=z;}
    public String key(){return "arena.maps."+id;}
    public boolean rescaled(){return this==TOKYO||this==BURN||this==CANYON||this==SKY;}
    public String worldId(){return id+"_v4";}
    public static int liftStep(long tick) {
        int phase=Math.floorMod(tick,240);
        return Math.min(15,Math.max(0,Math.min(phase-40,200-phase)/5));
    }
}
