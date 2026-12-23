package dev.capsulearena.maps;

import dev.capsulearena.data.ArenaStatAdapter;
import dev.capsulearena.entity.UnitEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import static dev.capsulearena.maps.MissionPlan.Role;

/** A normal arena unit with no player seat. The mission changes only its HP budget. */
public final class RaidMob extends UnitEntity {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ArenaMaps.ID);
    static final DeferredHolder<EntityType<?>,EntityType<UnitEntity>> TYPE=TYPES.register("raider",()->
        EntityType.Builder.<UnitEntity>of(RaidMob::new,MobCategory.MISC).sized(1.5f,3)
            .clientTrackingRange(10).noSave().build("raider"));
    private static final EntityDataAccessor<Integer> ROLE=SynchedEntityData.defineId(RaidMob.class,EntityDataSerializers.INT);
    static void register(IEventBus bus){TYPES.register(bus);bus.addListener(RaidMob::attributes);}
    private static void attributes(EntityAttributeCreationEvent e){e.put(TYPE.get(),UnitEntity.createAttributes().build());}

    FieldObjective owner;
    int order,nextInput,lastAction;
    Vec3 home;
    private float hpFactor=1;
    private int rawHp;
    RaidMob(EntityType<? extends Mob> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ROLE,0);}
    public String designation(){return role().name();}
    Role role(){return Role.values()[entityData.get(ROLE)];}
    public int missionHp(){return rawHp;}
    void init(FieldObjective room,int index,String id,Vec3 pos,Float health){
        var o=room.plan.orders.get(index);
        owner=room;order=index;home=pos;
        entityData.set(ROLE,o.role().ordinal());
        setUnitId(id);
        rawHp=o.hp();
        if(rawHp>0){
            float budget=rawHp*ArenaStatAdapter.SOURCE_HP_DAMAGE_TO_MC;
            float cap=Math.min(ArenaStatAdapter.MINECRAFT_MAX_HEALTH,budget);
            hpFactor=cap/budget;
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(cap);
            setHealth(cap);
        }
        if(health!=null)setHealth(Math.min(getMaxHealth(),health));
        moveTo(pos.x,pos.y,pos.z,0,0);
        setPersistenceRequired();
        nextInput=room.plan.elapsed+35+(index*31)%70;
    }
    /** NPC decisions submit the normal selection and attack commands. No alternate
     * fire path, damage table, projectile, weapon cooldown or effect implementation. */
    void pilot(UnitEntity target,int preferred,int now){
        var fsm=getAttackFSM();
        if(fsm==null||!target.isAlive())return;
        if(getCombatActionSequence()!=lastAction){
            lastAction=getCombatActionSequence();
            if(lastAction>0&&lastAction<=4)com.mojang.logging.LogUtils.getLogger().info("[Maps actor] unit={} action={} slot={} weapon={} state={}",
                getUnitId(),lastAction,getWeaponSlot(),fsm.getWeaponSlot(getWeaponSlot()).getSourceWeaponId(),fsm.getCurrentState());
        }
        if(dev.capsulearena.combat.AttackFSM.isSpecialState(fsm.getCurrentState()))return;
        Vec3 d=target.getBoundingBox().getCenter().subtract(getEyePosition());
        setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
        yBodyRot=yHeadRot=getYRot();
        if(now<nextInput||!canAiObserveTarget(target))return;
        int choice=-1;
        for(int slot:new int[]{preferred,1,0,2}){
            var w=fsm.getWeaponSlot(slot);
            if(w==null||!w.isEnabled()||w.ammoMax>0&&w.getAmmoCurrent()==0)continue;
            if(distanceTo(target)>getSourceEffectiveWeaponRange(w))continue;
            choice=slot;break;
        }
        if(choice<0)return;
        fsm.trySelectWeapon(choice);
        if(getWeaponSlot()!=choice)return;
        queueOriginalPrimaryAttackPress(choice);
        // This is the pilot's decision interval. The weapon bank still owns
        // every shot, charge, ammo check, reload, cooldown and animation.
        nextInput=now+(role().boss()?55:role().elite()?74:92)+(order*17)%26;
    }
    @Override protected boolean couldAcceptPassenger(){return false;}
    @Override public boolean isAlliedTo(Entity e){return e instanceof RaidMob||super.isAlliedTo(e);}
    @Override public boolean acceptsSourceCombatTarget(Entity e){
        return e instanceof MissionUnit&&super.acceptsSourceCombatTarget(e);
    }
    @Override public boolean hurt(DamageSource source,float amount){
        // MC's MAX_HEALTH stops at 1024. Preserve the original ratio on oversized bosses.
        return super.hurt(source,amount*hpFactor);
    }
    @Override public void heal(float amount){super.heal(amount*hpFactor);}
    public void recordDamage(UnitEntity attacker,float change){
        if(owner!=null&&change>0&&owner.pilot(attacker))owner.contact(attacker,change/hpFactor);
    }
}
