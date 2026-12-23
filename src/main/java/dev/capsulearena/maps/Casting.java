package dev.capsulearena.maps;

import com.google.gson.*;
import java.io.Reader;
import java.util.*;

/** Optional data-pack choice of the registered unit that plays each stock mission role.
 * Without an entry, or when its unit is not registered, the built-in unit plays the role. */
record Casting(Map<MissionPlan.Role,Entry> entries) {
    static final String ROOT="capsulearena_maps/casting";
    static final Casting NONE=new Casting(Map.of());
    private static final int LAST_WEAPON=2;
    /** weapon is the ordinary slot the unit prefers in this role, or -1 for the role's own choice. */
    record Entry(String unit,int weapon,boolean repairs) {}

    Casting {entries=Map.copyOf(entries);}
    Entry of(MissionPlan.Role role){return entries.get(role);}
    /** The entry for this role, only when the deployed unit is the one it names. */
    Entry playing(MissionPlan.Role role,String unit){
        var entry=entries.get(role);
        return entry!=null&&entry.unit().equals(unit)?entry:null;
    }
    /** Files merge in resource-id order. A later file replaces the roles it names. */
    Casting with(Casting later){
        var merged=new EnumMap<MissionPlan.Role,Entry>(MissionPlan.Role.class);
        merged.putAll(entries);merged.putAll(later.entries);
        return new Casting(merged);
    }
    static Casting parse(Reader reader){
        var doc=JsonParser.parseReader(reader).getAsJsonObject();
        fields(doc,Set.of("version","roles"));
        if(!doc.has("version")||doc.get("version").getAsInt()!=1)throw new IllegalArgumentException("unsupported casting format");
        var result=new EnumMap<MissionPlan.Role,Entry>(MissionPlan.Role.class);
        for(var row:doc.getAsJsonObject("roles").entrySet()){
            if(!row.getKey().equals(row.getKey().toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("unknown role "+row.getKey());
            var role=MissionPlan.Role.valueOf(row.getKey().toUpperCase(Locale.ROOT));
            var body=row.getValue().getAsJsonObject();
            fields(body,Set.of("unit","weapon","repairs"));
            var unit=body.has("unit")?body.get("unit").getAsString():"";
            if(!unit.matches("[0-9]{1,9}"))throw new IllegalArgumentException("expected unit registry ID for "+row.getKey());
            int weapon=body.has("weapon")?body.get("weapon").getAsInt():-1;
            if(body.has("weapon")&&(weapon<0||weapon>LAST_WEAPON))throw new IllegalArgumentException("invalid weapon for "+row.getKey());
            result.put(role,new Entry(unit,weapon,body.has("repairs")&&body.get("repairs").getAsBoolean()));
        }
        return new Casting(result);
    }
    private static void fields(JsonObject object,Set<String> allowed){
        for(var key:object.keySet())if(!allowed.contains(key))throw new IllegalArgumentException("unsupported casting property "+key);
    }
}
