package dev.capsulearena.maps;

/** Block under the player's feet and initial heading for each entry lane.
 * Keep the combat room's own seat selection independent of these arrivals. */
record Approach(int x,int z,float yaw) {
    static Approach at(Site site,int index){
        int side=(index&1)==0?1:-1;
        int lane=index/2;
        if(site==Site.TOKYO){
            int z=switch(lane){case 0->38;case 1->45;case 2->31;case 3->27;case 4->35;default->49;};
            int offset=lane==3||lane==5?1:-1;
            return new Approach(side*(40+offset),side*z,(side>0?180:0)-offset*3);
        }
        if(site!=Site.CANYON)throw new IllegalArgumentException(site.id);
        // The outer lanes run behind the ridge. Aim along the foot of the
        // shoulder until the gap, then turn the inner lanes towards the valley.
        int x=switch(lane%3){case 1->9;case 2->23;default->16;};
        int turn=switch(lane){case 0->70;case 1->26;case 2->81;case 3->44;case 4->18;default->62;};
        return new Approach(-side*x,side*(lane<3?58:63),(side>0?-180:0)+turn);
    }
}
