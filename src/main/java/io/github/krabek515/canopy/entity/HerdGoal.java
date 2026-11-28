package io.github.krabek515.canopy.entity;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;
import java.util.List;

/**
 * Стайное следование: зверь держится рядом с себе подобными.
 * Детёныши тянутся к взрослым сильнее и с большей дистанции.
 * Не стадо-организатор как у vanilla — простое локальное следование,
 * которое даёт живые группы без центра.
 */
public class HerdGoal extends Goal {
    private final PathfinderMob mob;
    private final double speed;
    private final int range;
    private PathfinderMob anchor;
    private int repathCooldown;

    public HerdGoal(PathfinderMob mob, double speed, int range) {
        this.mob = mob;
        this.speed = speed;
        this.range = range;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || mob.isInWater()) {
            return false;
        }
        anchor = findAnchor();
        if (anchor == null) {
            return false;
        }
        return mob.distanceToSqr(anchor) > minDistanceSqr();
    }

    @Override
    public boolean canContinueToUse() {
        if (anchor == null || !anchor.isAlive() || mob.getTarget() != null) {
            return false;
        }
        return mob.distanceToSqr(anchor) > minDistanceSqr() * 0.7;
    }

    @Override
    public void start() {
        repathCooldown = 0;
    }

    @Override
    public void stop() {
        anchor = null;
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (--repathCooldown <= 0 && anchor != null) {
            repathCooldown = 15;
            PathNavigation nav = mob.getNavigation();
            nav.moveTo(anchor, mob.isBaby() ? speed * 1.25 : speed);
        }
    }

    private double minDistanceSqr() {
        // взрослые держат дистанцию, малыши жалются плотнее
        double min = mob.isBaby() ? 3.5 : 6.0;
        return min * min;
    }

    private PathfinderMob findAnchor() {
        AABB box = mob.getBoundingBox().inflate(range);
        List<PathfinderMob> near = mob.level().getEntitiesOfClass(mob.getClass().asSubclass(PathfinderMob.class), box,
                e -> e != mob && e.isAlive());
        PathfinderMob best = null;
        double bestScore = Double.MAX_VALUE;
        for (PathfinderMob other : near) {
            // малыш ищет взрослых; взрослый — любого, но не малышей
            if (mob.isBaby() && other.isBaby()) {
                continue;
            }
            if (!mob.isBaby() && other.isBaby()) {
                continue;
            }
            double dist = mob.distanceToSqr(other);
            if (dist < bestScore) {
                bestScore = dist;
                best = other;
            }
        }
        return best;
    }
}
