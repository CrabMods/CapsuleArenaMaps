package dev.capsulearena.maps;

/** Authoring coordinates are in local blocks, independent of the movement engine. */
final class FieldPlan {
    static final int[][] STATIONS={{42,15},{2,-4},{-38,-24}};
    static final int[][] FIRES={{48,16},{15,-12},{-37,-18},{38,20},{-6,-9},{-28,-24},{49,-14},{14,13},{-32,19},{36,-19},{-12,14},{-43,10}};
    static final int[][] SWITCHES=Ravine.TRIGGERS;
    static final int TARGET_Z=Ravine.TARGET_Z;
    static final int EXIT_X=-62,EXIT_Z=0;
    static String mesh(int x,int y){
        return (x+y)%6==0?"capsulearena_maps:net_splice":"capsulearena_maps:net";
    }
    // The server and rendering clients share one non-luminous, buried state
    // cell. Do not alter the walking surface or draw a beacon above the goal.
    static final int STATE_Y=-2;
    static void objective(Blueprint b,int x,int z){
        b.put(x,STATE_Y,z,"waxed_cut_copper");
    }
}
