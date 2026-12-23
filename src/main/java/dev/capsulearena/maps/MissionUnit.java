package dev.capsulearena.maps;

import dev.capsulearena.entity.UnitEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/** A session-owned machine. The same target predicate runs on both sides of the wire. */
public final class MissionUnit extends UnitEntity {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ArenaMaps.ID);
    static final DeferredHolder<EntityType<?>,EntityType<UnitEntity>> TYPE=TYPES.register("sortie",()->
        EntityType.Builder.<UnitEntity>of(MissionUnit::new,MobCategory.MISC)
            .sized(1.5f,3).clientTrackingRange(10).noSave().build("sortie"));
    static final EntityDataAccessor<Component> GOAL=SynchedEntityData.defineId(MissionUnit.class,EntityDataSerializers.COMPONENT);
    static final EntityDataAccessor<Component> HINT=SynchedEntityData.defineId(MissionUnit.class,EntityDataSerializers.COMPONENT);
    static final EntityDataAccessor<Integer> BAR=SynchedEntityData.defineId(MissionUnit.class,EntityDataSerializers.INT);
    static void register(IEventBus bus){
        TYPES.register(bus);
        bus.addListener(MissionUnit::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event){event.put(TYPE.get(),UnitEntity.createAttributes().build());}
    MissionUnit(EntityType<? extends Mob> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(GOAL,Component.empty());builder.define(HINT,Component.empty());builder.define(BAR,0);
    }
    @Override public boolean isAlliedTo(Entity e){return e instanceof MissionUnit||super.isAlliedTo(e);}
    @Override public boolean acceptsSourceCombatTarget(Entity e){
        return e instanceof RaidMob&&super.acceptsSourceCombatTarget(e);
    }
    void display(Component goal,Component hint,int amount){
        entityData.set(GOAL,goal);entityData.set(HINT,hint);entityData.set(BAR,amount);
    }
}
