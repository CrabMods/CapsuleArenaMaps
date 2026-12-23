package dev.capsulearena.maps.api;

import dev.capsulearena.maps.MissionRuntime;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;

/** Server-side entry points. Register during mod setup. Registration and data-pack ids must be unique. */
public final class MissionApi {
    public static final int VERSION=1;
    private MissionApi(){}
    public static void register(MissionSpec spec){MissionRuntime.register(spec);}
    public static Map<String,MissionSpec> missions(MinecraftServer server){return MissionRuntime.available(server);}
    /** The player must be creative, unmounted and outside any other room. */
    public static boolean start(ServerPlayer player,String mission){return MissionRuntime.start(player,mission);}
    public static boolean leave(ServerPlayer player){return MissionRuntime.leave(player);}
}
