package io.github.krabek515.canopy.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;
import java.util.List;

/**
 * Засадное поведение каймана: затаившись в воде или у её края, зверь неподвижен,
 * пока добыча не подойдёт близко. Момент броска делает сама атака — цель
 * назначает стандартный таргетинг. Пока засада активна, ходьба заблокирована.
 */
public class AmbushGoal extends Goal {
    private final PathfinderMob mob;
    private final double wakeDistance;

    public AmbushGoal(PathfinderMob mob, double wakeDistance) {
        this.mob = mob;
        this.wakeDistance = wakeDistance;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || (!mob.isInWater() && !nearWater())) {
            return false;
        }
        // если добыча уже совсем рядом — засада сорвана, пусть работает атака
        List<LivingEntity> close = mob.level().getEntitiesOfClass(LivingEntity.class,
                mob.getBoundingBox().inflate(wakeDistance),
                e -> e != mob && e.isAlive() && !(e instanceof Caiman));
        return close.isEmpty();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        mob.getNavigation().stop();
        mob.setDeltaMovement(mob.getDeltaMovement().multiply(0, 1, 0));
    }

    private boolean nearWater() {
        AABB box = mob.getBoundingBox().inflate(1.5, 0.5, 1.5);
        return mob.level().getBlockStates(box).anyMatch(s -> !s.getFluidState().isEmpty());
    }
}
