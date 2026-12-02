package com.example.gunmod;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Спільна балістика й візуальні ефекти для всієї зброї. */
public final class Ballistics {
    public record Hit(Vec3d impact, Entity entity, BlockPos block) {}

    public static Hit trace(ServerWorld world, PlayerEntity player, Vec3d dir, double range) {
        Vec3d start = player.getEyePos();
        Vec3d end = start.add(dir.multiply(range));
        BlockHitResult bh = world.raycast(new RaycastContext(start, end,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        boolean blockHit = bh.getType() != HitResult.Type.MISS;
        Vec3d limit = blockHit ? bh.getPos() : end;

        Box box = player.getBoundingBox().stretch(dir.multiply(range)).expand(1.0);
        EntityHitResult eh = ProjectileUtil.raycast(player, start, limit, box,
            e -> !e.isSpectator() && e.canHit(), range * range);
        if (eh != null) {
            return new Hit(eh.getPos(), eh.getEntity(), null);
        }
        return new Hit(limit, null, blockHit ? bh.getBlockPos() : null);
    }

    public static Vec3d muzzle(PlayerEntity player, Vec3d dir) {
        return player.getEyePos().add(dir.multiply(1.1)).subtract(0, 0.12, 0);
    }

    public static void tracer(ServerWorld world, Vec3d from, Vec3d to, ParticleEffect fx, double step) {
        Vec3d dir = to.subtract(from);
        double len = dir.length();
        if (len < 0.01) return;
        Vec3d n = dir.normalize();
        for (double d = 0; d < len; d += step) {
            Vec3d p = from.add(n.multiply(d));
            world.spawnParticles(fx, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    public static void muzzleFlash(ServerWorld world, Vec3d m, Vec3d dir, int power) {
        world.spawnParticles(ParticleTypes.FLAME, m.x + dir.x * 0.2, m.y + dir.y * 0.2, m.z + dir.z * 0.2,
            2 + power, 0.03, 0.03, 0.03, 0.02);
        world.spawnParticles(ParticleTypes.SMOKE, m.x, m.y, m.z, 2 + power, 0.04, 0.04, 0.04, 0.01);
    }

    public static void impact(ServerWorld world, Hit h) {
        Vec3d p = h.impact();
        if (h.block() != null) {
            BlockState st = world.getBlockState(h.block());
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, st),
                p.x, p.y, p.z, 6, 0.08, 0.08, 0.08, 0.05);
        } else if (h.entity() != null) {
            world.spawnParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 4, 0.1, 0.1, 0.1, 0.2);
        }
    }

    private Ballistics() {}
}
