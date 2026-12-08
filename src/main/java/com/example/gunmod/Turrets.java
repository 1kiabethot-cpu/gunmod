package com.example.gunmod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Встановлена велика зброя (ДШК, СГ-43): Shift+ПКМ по блоку - поставити.
 * ПКМ магазином - перезарядка з анімацією, ПКМ іншим - черга, Shift+ПКМ порожньою рукою - забрати.
 * Візуально це item_display (модель із анімацією) + interaction (хітбокс), створені командами.
 */
public final class Turrets {
    private static final int RELOAD_FRAMES = 16;
    private static final int SHOOT_FRAMES = 6;
    private static final double SCALE = 1.3;

    private record Anim(ServerWorld world, UUID display, boolean reload, int total, int[] tick) {}

    private static final Map<String, Anim> ANIMS = new HashMap<>();
    private static final Map<UUID, Long> BUSY = new HashMap<>();

    public static boolean isTurret(String id) {
        return id.equals("dshk") || id.equals("sg43");
    }

    private static void run(ServerWorld w, Vec3d at, String cmd) {
        ServerCommandSource src = w.getServer().getCommandSource().withWorld(w).withPosition(at).withSilent();
        w.getServer().getCommandManager().executeWithPrefix(src, cmd);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static String itemNbt(String id, float frame) {
        return "{id:\"gunmod:" + id + "\",count:1,components:{\"minecraft:custom_model_data\":{floats:[0.0f,"
            + String.format(Locale.ROOT, "%.1f", frame) + "f]}}}";
    }

    // ---------- встановлення ----------
    public static void place(ServerWorld w, PlayerEntity player, ItemStack gun, net.minecraft.util.math.BlockPos cell,
                             GunSpecs.Spec spec, int ammo) {
        String group = "gmg" + Long.toString(w.getRandom().nextLong() & 0xFFFFFFFFL, 36);
        Vec3d base = new Vec3d(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5);
        float yaw = player.getYaw();
        String tags = "\"gunmod_turret\",\"gm_" + spec.id() + "\",\"" + group + "\",\"gmammo" + ammo + "\"";
        run(w, base, "summon item_display " + f(base.x) + " " + f(base.y + 0.5 * SCALE) + " " + f(base.z)
            + " {Tags:[\"gunmod_turret_visual\",\"gm_" + spec.id() + "\",\"" + group + "\"],item:" + itemNbt(spec.id(), 0f)
            + ",item_display:\"none\",Rotation:[" + f(yaw) + "f,0f],transformation:{left_rotation:[0f,0f,0f,1f],"
            + "right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[" + f(SCALE) + "f," + f(SCALE) + "f," + f(SCALE) + "f]}}");
        run(w, base, "summon interaction " + f(base.x) + " " + f(base.y) + " " + f(base.z)
            + " {Tags:[" + tags + "],width:1.7f,height:1.1f,response:true}");
        w.playSound(null, base.x, base.y, base.z, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 1.5f, 0.8f);
        if (!player.isCreative()) gun.decrement(1);
        player.sendMessage(Text.literal("Встановлено. ПКМ магазином - зарядити, ПКМ - стріляти, Shift+ПКМ пустою рукою - забрати")
            .formatted(Formatting.YELLOW), true);
    }

    // ---------- допоміжне ----------
    private static String tagWith(Entity e, String prefix) {
        for (String t : e.getCommandTags()) if (t.startsWith(prefix)) return t;
        return null;
    }

    private static int ammoOf(Entity e) {
        String t = tagWith(e, "gmammo");
        return t == null ? 0 : Integer.parseInt(t.substring(6));
    }

    private static void setAmmo(Entity e, int n) {
        String t = tagWith(e, "gmammo");
        if (t != null) e.removeCommandTag(t);
        e.addCommandTag("gmammo" + n);
    }

    private static DisplayEntity.ItemDisplayEntity visualOf(ServerWorld w, Entity hitbox, String group) {
        List<DisplayEntity.ItemDisplayEntity> l = w.getEntitiesByClass(DisplayEntity.ItemDisplayEntity.class,
            hitbox.getBoundingBox().expand(3.0), e -> e.getCommandTags().contains(group));
        return l.isEmpty() ? null : l.get(0);
    }

    private static void setFrame(ServerWorld w, DisplayEntity.ItemDisplayEntity v, String id, float frame) {
        run(w, v.getPos(), "data modify entity " + v.getUuidAsString() + " item set value " + itemNbt(id, frame));
    }

    // ---------- події ----------
    private static ActionResult onUse(PlayerEntity player, net.minecraft.world.World world, net.minecraft.util.Hand hand, Entity e) {
        if (!e.getCommandTags().contains("gunmod_turret")) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        ServerWorld w = (ServerWorld) world;
        String idTag = tagWith(e, "gm_");
        String group = tagWith(e, "gmg");
        if (idTag == null || group == null) return ActionResult.PASS;
        String id = idTag.substring(3);
        GunSpecs.Spec spec = null;
        for (GunSpecs.Spec s : GunSpecs.ALL) if (s.id().equals(id)) spec = s;
        if (spec == null) return ActionResult.PASS;
        DisplayEntity.ItemDisplayEntity vis = visualOf(w, e, group);
        ItemStack held = player.getStackInHand(hand);
        long now = w.getTime();
        boolean busy = BUSY.getOrDefault(e.getUuid(), 0L) > now;

        // забрати
        if (player.isSneaking() && held.isEmpty()) {
            if (busy) return ActionResult.SUCCESS;
            Item gunItem = ModContent.GUNS.get(id);
            ItemStack back = new ItemStack(gunItem);
            back.setDamage(Math.max(0, spec.capacity() - ammoOf(e)));
            if (!player.giveItemStack(back)) player.dropItem(back, false);
            if (vis != null) vis.discard();
            e.discard();
            ANIMS.remove(group);
            return ActionResult.SUCCESS;
        }
        if (busy || vis == null) return ActionResult.SUCCESS;

        // перезарядка
        if (held.isOf(ModContent.MAGAZINE)) {
            if (ammoOf(e) >= spec.capacity()) return ActionResult.SUCCESS;
            if (!player.isCreative()) held.decrement(1);
            setAmmo(e, spec.capacity());
            int total = spec.reloadTicks();
            BUSY.put(e.getUuid(), now + total);
            ANIMS.put(group, new Anim(w, vis.getUuid(), true, total, new int[] {0}));
            w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.PLAYERS, 1.5f, 1.2f);
            player.sendMessage(Text.literal("● Перезарядка...").formatted(Formatting.YELLOW), true);
            return ActionResult.SUCCESS;
        }
        // стрільба чергою
        int ammo = ammoOf(e);
        if (ammo <= 0) {
            w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.PLAYERS, 1f, 1.5f);
            player.sendMessage(Text.literal("● Розряджено - потрібен магазин (ПКМ магазином)").formatted(Formatting.RED), true);
            return ActionResult.SUCCESS;
        }
        int burst = Math.min(ammo, 6);
        Vec3d dir = player.getRotationVec(1.0f);
        Vec3d muzzle = e.getPos().add(0, 0.5, 0).add(dir.multiply(1.0));
        for (int i = 0; i < burst; i++) GunItem.bullet(w, player, spec, muzzle);
        if (!player.isCreative()) setAmmo(e, ammo - burst);
        BUSY.put(e.getUuid(), now + 8);
        ANIMS.put(group, new Anim(w, vis.getUuid(), false, 8, new int[] {0}));
        player.sendMessage(Text.literal(ammo - burst > 0 ? "● Заряджено: " + (ammo - burst) + " / " + spec.capacity()
            : "● Розряджено").formatted(ammo - burst > 0 ? Formatting.GREEN : Formatting.RED), true);
        return ActionResult.SUCCESS;
    }

    private static void tick(ServerWorld w) {
        if (ANIMS.isEmpty()) return;
        Iterator<Map.Entry<String, Anim>> it = ANIMS.entrySet().iterator();
        while (it.hasNext()) {
            Anim a = it.next().getValue();
            if (a.world() != w) continue;
            Entity ent = w.getEntity(a.display());
            if (!(ent instanceof DisplayEntity.ItemDisplayEntity v)) {
                it.remove();
                continue;
            }
            String gid = null;
            for (String t : v.getCommandTags()) if (t.startsWith("gm_")) gid = t.substring(3);
            if (gid == null) {
                it.remove();
                continue;
            }
            a.tick()[0]++;
            if (a.tick()[0] >= a.total()) {
                setFrame(w, v, gid, 0f);
                it.remove();
                continue;
            }
            float p = (float) a.tick()[0] / a.total();
            int frame = a.reload() ? 1 + (int) (p * RELOAD_FRAMES) : 1 + RELOAD_FRAMES + (int) ((a.tick()[0] % SHOOT_FRAMES));
            setFrame(w, v, gid, frame);
            if (a.reload() && a.tick()[0] == a.total() / 2) {
                w.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.PLAYERS, 1.0f, 1.8f);
            }
            if (a.reload() && a.tick()[0] == a.total() - 6) {
                w.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.PLAYERS, 1.5f, 0.8f);
            }
        }
    }

    public static void init() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> onUse(player, world, hand, entity));
        ServerTickEvents.END_WORLD_TICK.register(Turrets::tick);
    }

    private Turrets() {}
}
