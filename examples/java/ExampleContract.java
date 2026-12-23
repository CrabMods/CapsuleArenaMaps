package example;

import dev.capsulearena.maps.api.MissionApi;
import dev.capsulearena.maps.api.MissionSpec;
import dev.capsulearena.maps.api.MissionSpec.*;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

public final class ExampleContract {
    public static void setup(){
        var target=new Spawn("boss",40,new Point(.5,64,-6.5),"siege",
            "90003",18000,true,List.of());
        MissionApi.register(new MissionSpec(1,"shipyard:duel","Dock duel","shipyard:range",
            new Point(.5,64,18.5),1600,80,3,1,List.of(target)));
    }
    public static boolean play(ServerPlayer player){
        return MissionApi.start(player,"shipyard:duel");
    }
}
