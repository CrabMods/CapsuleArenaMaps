package dev.capsulearena.maps;

/** One shared, repeatable challenge in the pass. A pad latches after two seconds. */
public final class Relay {
    public enum Phase { CHARGE, CROSS, SUCCESS, EXPIRED }
    public Phase phase=Phase.CHARGE;
    public int left,right,remaining;
    public void update(boolean west,boolean east,boolean exit){
        switch(phase){
            case CHARGE -> {
                left=charge(left,west);right=charge(right,east);
                if(left==40&&right==40){phase=Phase.CROSS;remaining=900;}
            }
            case CROSS -> {
                if(exit){phase=Phase.SUCCESS;remaining=120;}
                else if(--remaining<=0){phase=Phase.EXPIRED;remaining=120;}
            }
            case SUCCESS,EXPIRED -> {
                if(remaining>0)remaining--;
            }
        }
    }
    private int charge(int v,boolean inside){return v>=40?40:inside?v+1:0;}
    public boolean finished(){return (phase==Phase.SUCCESS||phase==Phase.EXPIRED)&&remaining==0;}
}
