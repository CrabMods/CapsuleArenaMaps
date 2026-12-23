package dev.capsulearena.maps.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.capsulearena.combat.*;
import dev.capsulearena.entity.UnitEntity;
import dev.capsulearena.maps.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/** Observe the committed HP delta at the last point with both actors. The
 * vanilla generic damage source inside AttackFSM carries no attacker. */
@Mixin(value=UnitEntity.class,remap=false)
abstract class MissionDamageLedger {
    @WrapMethod(method="applyCombatHitNow(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/phys/Vec3;FLdev/capsulearena/combat/SourceHitReactionProfile;ZLdev/capsulearena/combat/SourceCombatItemRegistry$UseWeaponProfile;Ldev/capsulearena/combat/WeaponSlot;ZLdev/capsulearena/combat/SourceAttackFeedback;Ldev/capsulearena/combat/SourceIntegerDamagePacket;ZLnet/minecraft/world/phys/Vec3;ZLdev/capsulearena/combat/OrdinaryContactKey;)Z")
    private boolean maps$score(LivingEntity target,float damage,Vec3 knockback,float speed,SourceHitReactionProfile reaction,
            boolean spawn,SourceCombatItemRegistry.UseWeaponProfile item,WeaponSlot slot,boolean sound,
            SourceAttackFeedback feedback,SourceIntegerDamagePacket packet,boolean sender,Vec3 point,boolean cinematic,
            OrdinaryContactKey key,Operation<Boolean> original){
        float before=target instanceof RaidMob?target.getHealth():0;
        boolean hit=original.call(target,damage,knockback,speed,reaction,spawn,item,slot,sound,feedback,packet,sender,point,cinematic,key);
        if(hit&&target instanceof RaidMob enemy&&(Object)this instanceof MissionUnit pilot)
            enemy.recordDamage(pilot,before-target.getHealth());
        return hit;
    }
}
